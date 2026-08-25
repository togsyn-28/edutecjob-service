package com.togsyn.tech.service;

import com.togsyn.tech.entity.PaymentOrder;
import com.togsyn.tech.repo.PaymentOrderRepository;
import com.togsyn.tech.utility.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentOrderStatusService {

    private static final Logger logger =
            LoggerFactory.getLogger(PaymentOrderStatusService.class);

    @Autowired
    private PaymentOrderRepository paymentOrderRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markCreditFailed(
            Long orderId,
            String reason) {

        logger.info(
                "markCreditFailed called. orderId:{} reason:{}",
                orderId,
                reason
        );

        PaymentOrder order =
                paymentOrderRepository.findById(orderId)
                        .orElseThrow();

        order.setStatus(
                Constants.ORDER_STATUS_CREDIT_FAILED
        );

        order.setFailureReason(reason);

        paymentOrderRepository.save(order);

        logger.info(
                "markCreditFailed completed. orderId:{} status:{}",
                orderId,
                order.getStatus()
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markRefundPending(Long orderId) {

        logger.info(
                "markRefundPending called. orderId:{}",
                orderId
        );

        PaymentOrder order =
                paymentOrderRepository.findById(orderId)
                        .orElseThrow();

        order.setStatus(
                Constants.ORDER_STATUS_REFUND_PENDING
        );

        paymentOrderRepository.save(order);

        logger.info(
                "markRefundPending completed. orderId:{}",
                orderId
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markRefunded(
            Long orderId,
            String refundId) {

        logger.info(
                "markRefunded called. orderId:{} refundId:{}",
                orderId,
                refundId
        );

        PaymentOrder order =
                paymentOrderRepository.findById(orderId)
                        .orElseThrow();

        order.setStatus(
                Constants.ORDER_STATUS_REFUNDED
        );

        order.setRefundId(refundId);

        order.setRefundedAt(
                java.time.LocalDateTime.now()
        );

        paymentOrderRepository.save(order);

        logger.info(
                "markRefunded completed. orderId:{} refundId:{}",
                orderId,
                refundId
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markRefundFailed(
            Long orderId,
            String reason) {

        logger.info(
                "markRefundFailed called. orderId:{} reason:{}",
                orderId,
                reason
        );

        PaymentOrder order =
                paymentOrderRepository.findById(orderId)
                        .orElseThrow();

        order.setStatus(
                Constants.ORDER_STATUS_REFUND_FAILED
        );

        order.setRefundReason(reason);

        paymentOrderRepository.save(order);

        logger.info(
                "markRefundFailed completed. orderId:{}",
                orderId
        );
    }
}