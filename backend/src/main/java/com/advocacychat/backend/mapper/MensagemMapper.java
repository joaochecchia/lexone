package com.advocacychat.backend.mapper;

import com.advocacychat.backend.dto.MensagemDTO;
import com.advocacychat.backend.dto.MensagemAnexoDTO;
import com.advocacychat.backend.model.*;
import org.springframework.stereotype.Component;

@Component
public class MensagemMapper {

    public MensagemDTO modelToDto(MensagemModel model) {
        if (model == null) return null;

        MensagemDTO dto = new MensagemDTO();
        dto.setId(model.getId());
        dto.setChatId(model.getChat() != null ? model.getChat().getId() : null);
        dto.setUsuarioId(model.getUsuario() != null ? model.getUsuario().getId() : null);
        dto.setTipo(model.getTipo());
        dto.setConteudo(model.getConteudo());
        dto.setAnaliseAnexos(model.getAnaliseAnexos());
        if (model.getAnexos() != null) {
            dto.setAnexos(model.getAnexos().stream()
                    .map(this::anexoToDto)
                    .toList());
        }
        dto.setDataCriacao(model.getDataCriacao() != null ? model.getDataCriacao() : null);

        return dto;
    }

    public MensagemModel dtoToModel(MensagemDTO dto) {
        if (dto == null) return null;

        MensagemModel model = new MensagemModel();
        model.setId(dto.getId());

        if (dto.getChatId() != null) {
            ChatModel chat = new ChatModel();
            chat.setId(dto.getChatId());
            model.setChat(chat);
        }

        if (dto.getUsuarioId() != null) {
            UsuarioModel user = new UsuarioModel();
            user.setId(dto.getUsuarioId());
            model.setUsuario(user);
        }

        model.setTipo(dto.getTipo());

        model.setConteudo(dto.getConteudo());
        model.setAnaliseAnexos(dto.getAnaliseAnexos());

        model.setDataCriacao(dto.getDataCriacao() != null ? dto.getDataCriacao() : null);

        return model;
    }

    private MensagemAnexoDTO anexoToDto(MensagemAnexoModel model) {
        MensagemAnexoDTO dto = new MensagemAnexoDTO();
        dto.setId(model.getId());
        dto.setNomeOriginal(model.getNomeOriginal());
        dto.setMimeType(model.getMimeType());
        dto.setTamanho(model.getTamanho());
        dto.setDataEnvio(model.getDataEnvio());
        return dto;
    }
}
