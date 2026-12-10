package com.advocacychat.backend.dto;

import com.advocacychat.backend.enums.TipoMensagem;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class MensagemDTO {
    private Long id;
    private Long chatId;
    private Long usuarioId;
    private TipoMensagem tipo;
    private String conteudo;
    private String analiseAnexos;
    private List<MensagemAnexoDTO> anexos = new ArrayList<>();
    private LocalDateTime dataCriacao;
}
