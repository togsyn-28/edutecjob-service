package com.togsyn.tech.service;

import com.togsyn.tech.dto.ViewCostResponseDTO;
import com.togsyn.tech.entity.ContactUnlock;
import com.togsyn.tech.entity.Currency;
import com.togsyn.tech.entity.TransactionType;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.Wallet;
import com.togsyn.tech.entity.WalletTransaction;
import com.togsyn.tech.exception.InsufficientBalanceException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.exception.WalletNotFoundException;
import com.togsyn.tech.repo.ContactUnlockRepository;
import com.togsyn.tech.repo.CurrencyRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.repo.WalletRepository;
import com.togsyn.tech.repo.WalletTransactionRepository;
import com.togsyn.tech.utility.Constants;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContactUnlockService {

    private final UserDetailsRepository userDetailsRepository;
    private final ContactUnlockRepository contactUnlockRepository;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final CurrencyRepository currencyRepository;
    private final ViewPricingCalculator viewPricingCalculator;

    @Transactional
    public String unlockContact(String recruiterUserId, String candidateUserId) {
        log.info("Unlock contact requested. recruiter:{} candidate:{}", recruiterUserId, candidateUserId);
        UserDetails recruiter = userDetailsRepository.findByUserId(recruiterUserId);
        if (recruiter == null) {
            log.warn("Recruiter not found for userId:{}", recruiterUserId);
            throw new UserNotFoundException("Recruiter not found");
        }
        UserDetails candidate = userDetailsRepository.findByUserId(candidateUserId);
        if (candidate == null) {
            log.warn("Candidate not found for userId:{}", candidateUserId);
            throw new UserNotFoundException("Candidate not found");
        }
        boolean alreadyUnlocked = contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(recruiterUserId, candidateUserId);
        if (alreadyUnlocked) {
            log.info("Contact already unlocked. recruiter:{} candidate:{}", recruiterUserId, candidateUserId);
            return "Already Unlocked";
        }
        // Row-locked read — same pattern as payFromWallet/viewUserProfile, prevents concurrent double-charge
        Wallet recruiterWallet = walletRepository.findByUserDetails_IdForUpdate(recruiter.getId()).orElseThrow(() -> {
            log.warn("Wallet not found for recruiter:{}", recruiterUserId);
            return new WalletNotFoundException("Wallet not found");
        });
        String recruiterCountry = recruiter.getMobileCountry().getCountryCode();
        String candidateCountry = candidate.getMobileCountry().getCountryCode();
        BigDecimal unlockCost = viewPricingCalculator.calculateCost(recruiterCountry, candidateCountry, recruiterWallet.getCurrencyCode());
        if (recruiterWallet.getBalance().compareTo(unlockCost) < 0) {
            log.warn("Insufficient balance for contact unlock. recruiter:{} balance:{} required:{}", recruiterUserId, recruiterWallet.getBalance(), unlockCost);
            throw new InsufficientBalanceException("Need at least " + resolveCurrencySymbol(recruiterWallet.getCurrencyCode()) + unlockCost + " to unlock contact details.");
        }
        recruiterWallet.setBalance(recruiterWallet.getBalance().subtract(unlockCost));
        walletRepository.save(recruiterWallet);
        WalletTransaction transaction = new WalletTransaction();
        transaction.setWalletId(recruiterWallet.getWalletId());
        transaction.setAmount(unlockCost);
        transaction.setCurrencyCode(recruiterWallet.getCurrencyCode());
        transaction.setTxnType(TransactionType.CONTACT_UNLOCK.name());
        transaction.setStatus(Constants.TXN_STATUS_SUCCESS);
        walletTransactionRepository.save(transaction);
        ContactUnlock unlock = new ContactUnlock();
        unlock.setUnlockedBy(recruiter);
        unlock.setTargetUser(candidate);
        unlock.setTargetType(Constants.CONTACT_UNLOCK_TARGET_TYPE);
        unlock.setAmountPaid(unlockCost);
        unlock.setUnlockedAt(LocalDateTime.now());
        try {
            contactUnlockRepository.save(unlock);
        } catch (DataIntegrityViolationException e) {
            log.warn("Concurrent duplicate unlock detected, reverting charge. recruiter:{} candidate:{}", recruiterUserId, candidateUserId);
            recruiterWallet.setBalance(recruiterWallet.getBalance().add(unlockCost));
            walletRepository.save(recruiterWallet);
            return "Already Unlocked";
        }
        log.info("Contact unlocked successfully. recruiter:{} candidate:{} remainingBalance:{}", recruiterUserId, candidateUserId, recruiterWallet.getBalance());
        return "Contact Unlocked Successfully";
    }

    public boolean isContactUnlocked(String recruiterUserId, String candidateUserId) {
        log.debug("Checking contact-unlocked :: recruiter={} candidate={}", recruiterUserId, candidateUserId);
        return contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(recruiterUserId, candidateUserId);
    }

    /**
     * Cost preview shown before the recruiter confirms — mirrors
     * ProfileViewService.getViewCost so the confirm popup can show the real
     * country-pair-aware price instead of a hardcoded flat number.
     */
    public ViewCostResponseDTO getUnlockCost(String recruiterUserId, String candidateUserId) {
        ViewCostResponseDTO result = new ViewCostResponseDTO();
        boolean alreadyUnlocked = contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(recruiterUserId, candidateUserId);
        result.setAlreadyUnlocked(alreadyUnlocked);
        if (alreadyUnlocked) {
            result.setAmount(BigDecimal.ZERO);
            return result;
        }
        UserDetails recruiter = userDetailsRepository.findByUserId(recruiterUserId);
        if (recruiter == null) {
            throw new UserNotFoundException("Recruiter not found");
        }
        UserDetails candidate = userDetailsRepository.findByUserId(candidateUserId);
        if (candidate == null) {
            throw new UserNotFoundException("Candidate not found");
        }
        Wallet recruiterWallet = walletRepository.findByUserDetails_Id(recruiter.getId());
        String recruiterCurrencyCode = recruiterWallet != null ? recruiterWallet.getCurrencyCode() : null;
        String recruiterCountry = recruiter.getMobileCountry().getCountryCode();
        String candidateCountry = candidate.getMobileCountry().getCountryCode();
        result.setAmount(viewPricingCalculator.calculateCost(recruiterCountry, candidateCountry, recruiterCurrencyCode));
        result.setCurrencyCode(recruiterCurrencyCode);
        result.setCurrencySymbol(recruiterCurrencyCode != null ? resolveCurrencySymbol(recruiterCurrencyCode) : null);
        return result;
    }

    /**
     * Falls back to the raw currency code instead of throwing when the currency
     * reference table is missing a row for it — a data-seeding gap shouldn't 500
     * the unlock-contact flow.
     */
    private String resolveCurrencySymbol(String currencyCode) {
        return currencyRepository.findById(currencyCode)
                .map(Currency::getSymbol)
                .orElseGet(() -> {
                    log.warn("No currency reference row found for code:{} — falling back to raw code", currencyCode);
                    return currencyCode;
                });
    }
}
