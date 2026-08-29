package com.togsyn.tech.service;

import com.togsyn.tech.exception.PaymentOrderNotFoundException;
import com.togsyn.tech.repo.PaymentOrderRepository;
import com.togsyn.tech.utility.Constants;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * All methods here use atomic conditional UPDATEs (no SELECT ... FOR UPDATE),
 * so they never contend for a lock with any other transaction, including a
 * caller that may still hold a pessimistic lock elsewhere. This is what makes
 * it safe to call these from compensating/failure-handling code paths.
 *
 * IMPORTANT: these must only be called once the transaction that attempted the
 * original write has already committed or rolled back (i.e. from the calling
 * method, never from inside another open @Transactional method that touches
 * the same PaymentOrder row).
 */
@Service
@RequiredArgsConstructor
public class PaymentOrderStatusService {

    private static final Logger logger = LoggerFactory.getLogger(PaymentOrderStatusService.class);

    private final PaymentOrderRepository paymentOrderRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean markCreditFailed(Long orderId, String reason) {
        int updated = paymentOrderRepository.transitionStatus(
                orderId, Constants.ORDER_STATUS_PAYMENT_SUCCESS, Constants.ORDER_STATUS_CREDIT_FAILED, reason);
        logger.info("markCreditFailed. orderId:{} rowsUpdated:{}", orderId, updated);
        if (updated == 0) {
            logger.warn("markCreditFailed no-op: order not in PAYMENT_SUCCESS. orderId:{}", orderId);
        }
        return updated > 0;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean markRefundPending(Long orderId) {
        int updated = paymentOrderRepository.transitionStatus(
                orderId, Constants.ORDER_STATUS_CREDIT_FAILED, Constants.ORDER_STATUS_REFUND_PENDING, null);
        logger.info("markRefundPending. orderId:{} rowsUpdated:{}", orderId, updated);
        return updated > 0;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean markRefunded(Long orderId, String refundId) {
        int updated = paymentOrderRepository.transitionToRefunded(
                orderId, Constants.ORDER_STATUS_REFUND_PENDING, Constants.ORDER_STATUS_REFUNDED, refundId);
        logger.info("markRefunded. orderId:{} refundId:{} rowsUpdated:{}", orderId, refundId, updated);
        return updated > 0;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean markRefundFailed(Long orderId, String reason) {
        int updated = paymentOrderRepository.transitionRefundFailed(
                orderId, Constants.ORDER_STATUS_REFUND_PENDING, Constants.ORDER_STATUS_REFUND_FAILED, reason);
        logger.info("markRefundFailed. orderId:{} rowsUpdated:{}", orderId, updated);
        return updated > 0;
    }
}