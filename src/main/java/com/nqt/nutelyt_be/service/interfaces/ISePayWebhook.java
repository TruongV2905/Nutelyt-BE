package com.nqt.nutelyt_be.service.interfaces;

public interface ISePayWebhook {
    void handle(byte[] rawBody, String signature, String timestamp);
}
