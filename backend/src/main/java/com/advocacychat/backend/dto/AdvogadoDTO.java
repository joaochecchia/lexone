package com.advocacychat.backend.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdvogadoDTO {
    private Long id;
    private Long usuarioId;
    private Long escritorioId;

    private String nome;

    private String email;

    @Size(min = 8, max = 10)
    private String oab;

    @Pattern(regexp = "^\\(\\d{2}\\) \\d{5}-\\d{4}$", message = "Telefone deve estar no formato (dd) nnnnn-nnnn")
    private String telefone;
}
