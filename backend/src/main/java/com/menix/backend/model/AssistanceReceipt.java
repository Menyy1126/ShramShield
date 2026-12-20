package com.menix.backend.model;

import java.time.LocalDate;

public record AssistanceReceipt(String receiptId, String providerId, String providerReference,
                                long amountPaise, LocalDate receivedOn, boolean verified) {
    public AssistanceReceipt {
        if (receiptId == null || receiptId.isBlank() || providerId == null || providerId.isBlank()
                || providerReference == null || providerReference.isBlank() || amountPaise <= 0
                || receivedOn == null) {
            throw new IllegalArgumentException("Receipt identity, positive amount and received date are required.");
        }
    }
}
