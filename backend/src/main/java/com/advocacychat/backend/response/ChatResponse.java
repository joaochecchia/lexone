package com.advocacychat.backend.response;

import com.advocacychat.backend.dto.ChatDTO;

public record ChatResponse(

        ChatDTO chat,
        Long clienteId,
        Long clienteUsuarioId,
        String clienteNome,
        String ultimaMensagem,
        boolean iaAtiva

) {
}
