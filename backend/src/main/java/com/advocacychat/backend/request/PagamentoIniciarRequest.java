package com.advocacychat.backend.request;

public record PagamentoIniciarRequest(
        String nome,
        String email,
        String telefone,
        String cpf,
        String senha,
        String plano,
        String metodo,
        String ciclo,
        Long escritorioId,
        String cardNumber,
        String cardHolderName,
        String cardExpMonth,
        String cardExpYear,
        String cardCvv,
        String idempotencyKey,
        // Endereço de cobrança do cartão
        String billingLine1,
        String billingZipCode,
        String billingCity,
        String billingState
) {}
