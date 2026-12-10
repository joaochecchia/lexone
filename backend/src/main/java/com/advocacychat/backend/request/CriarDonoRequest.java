package com.advocacychat.backend.request;

public record CriarDonoRequest(
        String nome,
        String email,
        String senha,
        String telefone,
        Long escritorioId
) {}
