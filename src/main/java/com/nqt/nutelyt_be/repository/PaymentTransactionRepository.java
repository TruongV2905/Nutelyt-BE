package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.PaymentTransaction;
import com.nqt.nutelyt_be.constant.PaymentTransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {
    boolean existsBySepayTransactionId(Long id);
    Optional<PaymentTransaction> findByOrderIdAndStatus(UUID orderId, PaymentTransactionStatus status);
}
