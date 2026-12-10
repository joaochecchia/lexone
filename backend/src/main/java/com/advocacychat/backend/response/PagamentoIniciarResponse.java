package com.advocacychat.backend.response;

public record PagamentoIniciarResponse(
        String subscriptionId,
        String chargeId,
        String status,
        String pixQrCode,
        String pixQrCodeUrl,
        String message,
        String code
) {
    public PagamentoIniciarResponse(
            String subscriptionId,
            String chargeId,
            String status,
            String pixQrCode,
            String pixQrCodeUrl
    ) {
        this(subscriptionId, chargeId, status, pixQrCode, pixQrCodeUrl, null, null);
    }
}
