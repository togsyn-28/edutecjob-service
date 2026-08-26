package com.togsyn.tech.service;

import com.togsyn.tech.repo.PaymentOrderRepository;
import com.togsyn.tech.utility.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentOrderStatusServiceTest {

    @Mock private PaymentOrderRepository paymentOrderRepository;

    private PaymentOrderStatusService service;

    @BeforeEach
    void setUp() {
        service = new PaymentOrderStatusService();
        ReflectionTestUtils.setField(service, "paymentOrderRepository", paymentOrderRepository);
    }

    @Test
    void markCreditFailed_ShouldReturnTrue_WhenRowUpdated() {
        when(paymentOrderRepository.transitionStatus(1L,
                Constants.ORDER_STATUS_PAYMENT_SUCCESS, Constants.ORDER_STATUS_CREDIT_FAILED, "boom"))
                .thenReturn(1);

        assertThat(service.markCreditFailed(1L, "boom")).isTrue();
    }

    @Test
    void markCreditFailed_ShouldReturnFalse_WhenNoRowMatched() {
        when(paymentOrderRepository.transitionStatus(eq(1L), anyString(), anyString(), anyString()))
                .thenReturn(0);

        assertThat(service.markCreditFailed(1L, "boom")).isFalse();
    }

    @Test
    void markRefundPending_ShouldReturnTrue_WhenRowUpdated() {
        when(paymentOrderRepository.transitionStatus(1L,
                Constants.ORDER_STATUS_CREDIT_FAILED, Constants.ORDER_STATUS_REFUND_PENDING, null))
                .thenReturn(1);

        assertThat(service.markRefundPending(1L)).isTrue();
    }

    @Test
    void markRefundPending_ShouldReturnFalse_WhenNoRowMatched() {
        when(paymentOrderRepository.transitionStatus(eq(1L), anyString(), anyString(), isNull()))
                .thenReturn(0);

        assertThat(service.markRefundPending(1L)).isFalse();
    }

    @Test
    void markRefunded_ShouldReturnTrue_WhenRowUpdated() {
        when(paymentOrderRepository.transitionToRefunded(1L,
                Constants.ORDER_STATUS_REFUND_PENDING, Constants.ORDER_STATUS_REFUNDED, "rfnd_1"))
                .thenReturn(1);

        assertThat(service.markRefunded(1L, "rfnd_1")).isTrue();
    }

    @Test
    void markRefunded_ShouldReturnFalse_WhenNoRowMatched() {
        when(paymentOrderRepository.transitionToRefunded(eq(1L), anyString(), anyString(), anyString()))
                .thenReturn(0);

        assertThat(service.markRefunded(1L, "rfnd_1")).isFalse();
    }

    @Test
    void markRefundFailed_ShouldReturnTrue_WhenRowUpdated() {
        when(paymentOrderRepository.transitionRefundFailed(1L,
                Constants.ORDER_STATUS_REFUND_PENDING, Constants.ORDER_STATUS_REFUND_FAILED, "gateway down"))
                .thenReturn(1);

        assertThat(service.markRefundFailed(1L, "gateway down")).isTrue();
    }

    @Test
    void markRefundFailed_ShouldReturnFalse_WhenNoRowMatched() {
        when(paymentOrderRepository.transitionRefundFailed(eq(1L), anyString(), anyString(), anyString()))
                .thenReturn(0);

        assertThat(service.markRefundFailed(1L, "gateway down")).isFalse();
    }
}