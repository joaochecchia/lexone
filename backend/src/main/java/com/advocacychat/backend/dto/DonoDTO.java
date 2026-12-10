package com.advocacychat.backend.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class DonoDTO {
    Long id;
    Long usuarioId;
    Long escritorioId;
    String nome;
    String email;

    @Pattern(regexp = "^\\(\\d{2}\\) \\d{5}-\\d{4}$", message = "Telefone deve estar no formato (dd) nnnnn-nnnn")
    String telefone;
}
