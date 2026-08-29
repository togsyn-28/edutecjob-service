package com.togsyn.tech.service;

import com.togsyn.tech.dto.ProfileViewResponseDTO;
import com.togsyn.tech.dto.ViewCostResponseDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.entity.Currency;
import com.togsyn.tech.exception.InsufficientBalanceException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.exception.WalletNotFoundException;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.utility.Constants;
import com.togsyn.tech.utility.ProfileViewPricingProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProfileViewService {

    private static final Logger logger = LoggerFactory.getLogger(ProfileViewService.class);
    private final UserDetailsRepository userDetailsRepository;
    private final WalletRepository walletRepository;
    private final WalletService walletService;
    private final ContactUnlockRepository contactUnlockRepository;
    private final CurrencyRepository currencyRepository;
    private final ViewCountRepository viewCountRepository;
    private final NotificationRepository userNotificationRepository;
    private final ProfileViewPricingProperties viewPricingProperties;
    private final UserQueryService userQueryService;

    @Transactional
    public ProfileViewResponseDTO viewUserProfile(String viewerUserId, String targetUserId) {
        logger.info("Viewer:{} requested profile of:{}", viewerUserId, targetUserId);
        if (viewerUserId.equals(targetUserId)) {
            logger.info("Self-view detected, skipping charge. userId:{}", viewerUserId);
            UserDetails self = userDetailsRepository.findByUserId(viewerUserId);
            if (self == null) {
                throw new UserNotFoundException("Viewer not found");
            }
            ProfileViewResponseDTO resp = new ProfileViewResponseDTO();
            resp.setProfile(userQueryService.mapToUserDTO(self));
            userQueryService.enrichAddressNames(List.of(resp.getProfile()));
            resp.setAmountCharged(null);
            resp.setAlreadyUnlocked(false);
            Wallet selfWallet = walletRepository.findByUserDetails_Id(self.getId());
            if (selfWallet != null) {
                resp.setRemainingBalance(selfWallet.getBalance());
                resp.setCurrencyCode(selfWallet.getCurrencyCode());
                resp.setCurrencySymbol(resolveCurrencySymbol(selfWallet.getCurrencyCode()));
            }
            return resp;
        }
        UserDetails viewer = userDetailsRepository.findByUserId(viewerUserId);
        if (viewer == null) {
            throw new UserNotFoundException("Viewer not found");
        }
        UserDetails target = userDetailsRepository.findByUserId(targetUserId);
        if (target == null) {
            throw new UserNotFoundException("Target user not found");
        }
        boolean alreadyUnlocked = contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target);
        if (alreadyUnlocked) {
            logger.info("Profile already unlocked, no new charge or view record. Viewer:{} Target:{}", viewerUserId, targetUserId);
            ProfileViewResponseDTO resp = new ProfileViewResponseDTO();
            resp.setProfile(userQueryService.mapToUserDTO(target));
            userQueryService.enrichAddressNames(List.of(resp.getProfile()));
            resp.setAmountCharged(null);
            resp.setAlreadyUnlocked(true);
            Wallet viewerWalletForBalance = walletRepository.findByUserDetails_Id(viewer.getId());
            if (viewerWalletForBalance != null) {
                resp.setRemainingBalance(viewerWalletForBalance.getBalance());
                resp.setCurrencyCode(viewerWalletForBalance.getCurrencyCode());
                resp.setCurrencySymbol(resolveCurrencySymbol(viewerWalletForBalance.getCurrencyCode()));
            }
            return resp;
        }
        Wallet viewerWallet = walletRepository.findByUserDetails_IdForUpdate(viewer.getId()).orElseThrow(() -> new WalletNotFoundException("Wallet not found for viewer"));
        String viewerCountry = viewer.getMobileCountry().getCountryCode();
        String targetCountry = target.getMobileCountry().getCountryCode();
        BigDecimal amountCharged = calculateViewCost(viewerCountry, targetCountry);
        logger.info("VIEW CHARGE => viewerCountry={} targetCountry={} amount={}", viewerCountry, targetCountry, amountCharged);
        if (viewerWallet.getBalance().compareTo(amountCharged) < 0) {
            throw new InsufficientBalanceException("Insufficient balance. This action requires " + amountCharged);
        }
        viewerWallet.setBalance(viewerWallet.getBalance().subtract(amountCharged));
        walletRepository.save(viewerWallet);
        walletService.createTransaction(viewerWallet.getWalletId(), amountCharged, TransactionType.CONTACT_UNLOCK.name(), Constants.TXN_STATUS_SUCCESS);
        ContactUnlock unlock = new ContactUnlock();
        unlock.setUnlockedBy(viewer);
        unlock.setTargetUser(target);
        unlock.setTargetType(Constants.CONTACT_UNLOCK_TARGET_TYPE);
        unlock.setUnlockedAt(LocalDateTime.now());
        unlock.setAmountPaid(amountCharged);
        try {
            contactUnlockRepository.save(unlock);
        } catch (DataIntegrityViolationException e) {
            logger.warn("Concurrent duplicate unlock detected :: viewer:{} target:{} — refund happens in fresh transaction", viewerUserId, targetUserId);
            refundAfterDuplicateUnlock(viewer.getId(), amountCharged);
            return buildAlreadyUnlockedResponse(viewerUserId, targetUserId);
        }
        logger.info("Wallet deducted successfully. Remaining balance:{} for viewer:{}", viewerWallet.getBalance(), viewerUserId);
        maybeNotifyLowBalance(viewer, viewerWallet.getBalance());
        recordView(viewer, target);
        ProfileViewResponseDTO resp = new ProfileViewResponseDTO();
        resp.setProfile(userQueryService.mapToUserDTO(target));
        userQueryService.enrichAddressNames(List.of(resp.getProfile()));   // ← add
        resp.setAmountCharged(amountCharged);
        resp.setRemainingBalance(viewerWallet.getBalance());
        resp.setAlreadyUnlocked(false);
        resp.setCurrencyCode(viewerWallet.getCurrencyCode());
        resp.setCurrencySymbol(resolveCurrencySymbol(viewerWallet.getCurrencyCode()));
        return resp;
    }

    /**
     * Falls back to the raw currency code instead of throwing when the currency
     * reference table is missing a row for it — a data-seeding gap shouldn't 500
     * an entire profile-view/unlock request.
     */
    private String resolveCurrencySymbol(String currencyCode) {
        return currencyRepository.findById(currencyCode)
                .map(Currency::getSymbol)
                .orElseGet(() -> {
                    logger.warn("No currency reference row found for code:{} — falling back to raw code", currencyCode);
                    return currencyCode;
                });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void refundAfterDuplicateUnlock(Long viewerUserDetailsId, BigDecimal amountCharged) {
        Wallet viewerWallet = walletRepository.findByUserDetails_IdForUpdate(viewerUserDetailsId).orElseThrow(() -> new WalletNotFoundException("Wallet not found for viewer"));
        viewerWallet.setBalance(viewerWallet.getBalance().add(amountCharged));
        walletRepository.save(viewerWallet);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ProfileViewResponseDTO buildAlreadyUnlockedResponse(String viewerUserId, String targetUserId) {
        UserDetails viewer = userDetailsRepository.findByUserId(viewerUserId);
        UserDetails target = userDetailsRepository.findByUserId(targetUserId);
        ProfileViewResponseDTO resp = new ProfileViewResponseDTO();
        resp.setProfile(userQueryService.mapToUserDTO(target));
        resp.setAmountCharged(null);
        resp.setAlreadyUnlocked(true);
        Wallet viewerWallet = walletRepository.findByUserDetails_Id(viewer.getId());
        if (viewerWallet != null) {
            resp.setRemainingBalance(viewerWallet.getBalance());
        }
        return resp;
    }

    private void recordView(UserDetails viewer, UserDetails target) {
        ViewCount viewCount = new ViewCount();
        viewCount.setViewer(viewer);
        viewCount.setViewed(target);
        viewCount.setViewedAt(LocalDateTime.now());
        viewCountRepository.save(viewCount);
        logger.info("Profile view recorded. Viewer:{} Target:{}", viewer.getUserId(), target.getUserId());
    }

    public ViewCostResponseDTO getViewCost(String viewerUserId, String targetUserId) {
        if (viewerUserId.equals(targetUserId)) {
            ViewCostResponseDTO r = new ViewCostResponseDTO();
            r.setAmount(BigDecimal.ZERO);
            r.setAlreadyUnlocked(true);
            return r;
        }
        UserDetails viewer = userDetailsRepository.findByUserId(viewerUserId);
        if (viewer == null) throw new UserNotFoundException("Viewer not found");
        UserDetails target = userDetailsRepository.findByUserId(targetUserId);
        if (target == null) throw new UserNotFoundException("Target user not found");
        boolean alreadyUnlocked = contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target);
        ViewCostResponseDTO r = new ViewCostResponseDTO();
        r.setAlreadyUnlocked(alreadyUnlocked);
        if (alreadyUnlocked) {
            r.setAmount(BigDecimal.ZERO);
            return r;
        }
        String viewerCountry = viewer.getMobileCountry().getCountryCode();
        String targetCountry = target.getMobileCountry().getCountryCode();
        BigDecimal amount = calculateViewCost(viewerCountry, targetCountry);
        logger.info("VIEW COST => viewerCountry={} targetCountry={} amount={}", viewerCountry, targetCountry, amount);
        r.setAmount(amount);
        return r;
    }

    private BigDecimal calculateViewCost(String viewerCountry, String targetCountry) {
        String domesticCountryCode = viewPricingProperties.getDomesticCountryCode();
        boolean viewerIsDomestic = domesticCountryCode.equalsIgnoreCase(viewerCountry);
        boolean targetIsDomestic = domesticCountryCode.equalsIgnoreCase(targetCountry);
        if (!viewerIsDomestic) {
            return viewPricingProperties.getForeignViewerAmount();
        }
        return targetIsDomestic ? viewPricingProperties.getDomesticToDomesticAmount() : viewPricingProperties.getDomesticToForeignAmount();
    }

    private void maybeNotifyLowBalance(UserDetails viewer, BigDecimal balance) {
        BigDecimal threshold = viewPricingProperties.getLowBalanceThreshold();
        if (balance.compareTo(BigDecimal.ZERO) > 0 && balance.compareTo(threshold) <= 0) {
            boolean hasUnreadNotice = userNotificationRepository.existsByReceiverAndFlagAndMessageContaining(viewer, Constants.NOTIFICATION_FLAG_UNREAD, "wallet balance is low");
            if (!hasUnreadNotice) {
                UserNotification notification = new UserNotification();
                notification.setReceiver(viewer);
                notification.setFlag(Constants.NOTIFICATION_FLAG_UNREAD);
                notification.setMessage("⚠️ Your wallet balance is low. Remaining balance: " + balance + ". Please recharge soon.");
                userNotificationRepository.save(notification);
                logger.info("Low balance notification created. viewer:{} balance:{}", viewer.getUserId(), balance);
            }
        }
    }

    public long getViewsMade(String viewerUserId) {
        logger.info("Fetching views made count for viewer:{}", viewerUserId);
        UserDetails viewer = userDetailsRepository.findByUserId(viewerUserId);
        if (viewer == null) {
            logger.warn("Viewer not found for userId:{}", viewerUserId);
            throw new UserNotFoundException("Viewer not found");
        }
        long count = viewCountRepository.countByViewer(viewer);
        logger.info("Views made count:{} for viewer:{}", count, viewerUserId);
        return count;
    }
}
