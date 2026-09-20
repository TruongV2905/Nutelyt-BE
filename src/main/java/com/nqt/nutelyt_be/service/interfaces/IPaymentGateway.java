package com.nqt.nutelyt_be.service.interfaces;

import com.nqt.nutelyt_be.entity.MembershipOrder;
import com.nqt.nutelyt_be.model.response.PaymentInstruction;

public interface IPaymentGateway {
    PaymentInstruction createPaymentInstruction(MembershipOrder order);
}
