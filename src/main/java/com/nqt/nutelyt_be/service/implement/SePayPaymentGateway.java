package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.SePayProperties;
import com.nqt.nutelyt_be.entity.MembershipOrder;
import com.nqt.nutelyt_be.model.response.PaymentInstruction;
import com.nqt.nutelyt_be.service.interfaces.IPaymentGateway;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
@RequiredArgsConstructor
public class SePayPaymentGateway implements IPaymentGateway {
    private final SePayProperties properties;

    public PaymentInstruction createPaymentInstruction(MembershipOrder order) {
        properties.requireConfigured();
        String url = UriComponentsBuilder.fromUriString("https://vietqr.app/img")
                .queryParam("acc", properties.getBankSubAccount().isBlank()
                        ? properties.getBankAccountNumber() : properties.getBankSubAccount())
                .queryParam("bank", properties.getBankCode())
                .queryParam("amount", order.getAmount())
                .queryParam("des", order.getOrderCode()).build().encode().toUriString();
        return new PaymentInstruction(order.getOrderCode(), properties.getBankSubAccount().isBlank()
                ? properties.getBankAccountNumber() : properties.getBankSubAccount(),
                properties.getBankCode(), properties.getBankAccountName(), url);
    }
}
