package com.advocacychat.backend.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.List;

@Data
public class ClienteDTO {
    private Long id;
    private Long usuarioId;
    private Long escritorioId;

    private String nome;

    private String email;

    @Pattern(regexp = "^\\(\\d{2}\\) \\d{5}-\\d{4}$", message = "Telefone deve estar no formato (dd) nnnnn-nnnn")
    private String telefone;

    private List<Long> chatIds;

    @Pattern(regexp = "^\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}$", message = "CPF deve estar no formato nnn.nnn.nnn-nn")
    private String cpf;
}
