package com.advocacychat.backend.request;

import jakarta.validation.constraints.Pattern;

public record CriarClienteRequest(
        String nome,
        String email,
        String senha,
        @Pattern(regexp = "^\\(\\d{2}\\) \\d{5}-\\d{4}$", message = "Telefone deve estar no formato (dd) nnnnn-nnnn")
        String telefone,
        @Pattern(regexp = "^\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}$", message = "CPF deve estar no formato nnn.nnn.nnn-nn")
        String cpf,
        Long escritorioId
) {}
