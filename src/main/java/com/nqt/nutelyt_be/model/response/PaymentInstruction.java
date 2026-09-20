package com.nqt.nutelyt_be.model.response;

public record PaymentInstruction(String paymentContent, String bankAccountNumber,
                                 String bankCode, String bankAccountName, String qrUrl) { }
