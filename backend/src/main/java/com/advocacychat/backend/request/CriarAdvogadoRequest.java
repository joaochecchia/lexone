package com.advocacychat.backend.request;

import jakarta.validation.constraints.Pattern;

public record CriarAdvogadoRequest(
        String nome,
        String email,
        String senha,
        String oab,
        @Pattern(regexp = "^\\(\\d{2}\\) \\d{5}-\\d{4}$", message = "Telefone deve estar no formato (dd) nnnnn-nnnn")
        String telefone,
        Long escritorioId
) {}
