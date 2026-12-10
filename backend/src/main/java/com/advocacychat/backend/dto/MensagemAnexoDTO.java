package com.advocacychat.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MensagemAnexoDTO {
    private Long id;
    private String nomeOriginal;
    private String mimeType;
    private Long tamanho;
    private LocalDateTime dataEnvio;
}
