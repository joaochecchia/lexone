package com.advocacychat.backend.request;

public record CriarEscritorioRequest(
        String nome,
        String cnpj,
        String telefone,
        String emailContato
) {}
