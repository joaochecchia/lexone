package com.advocacychat.backend.controlller;

import com.advocacychat.backend.dto.ChatDTO;
import com.advocacychat.backend.dto.MensagemDTO;
import com.advocacychat.backend.response.GetAlllChatsResponse;
import com.advocacychat.backend.response.JWTUserData;
import com.advocacychat.backend.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> buscarMeusChats(@AuthenticationPrincipal JWTUserData usuario) {
        List<ChatDTO> chats = chatService.getChatsForAuthenticatedUser(usuario);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Chats encontrados com sucesso.");
        response.put("Body", chats);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getAllChatsByUserId/{id}")
    public ResponseEntity<Map<String, Object>> buscarChatsPorClienteId(
            @PathVariable Long id,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        List<ChatDTO> chats = chatService.getAllChatsByClienteId(usuario, id);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Chats encontrados com sucesso.");
        response.put("Body", chats);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getAll")
    public ResponseEntity<GetAlllChatsResponse> buscarTodosChats(@AuthenticationPrincipal JWTUserData usuario) {
        return ResponseEntity.ok(chatService.getAllChats(usuario));
    }

    @PostMapping(value = "/{chatId}/mensagens", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> enviarMensagemComAnexos(
            @PathVariable Long chatId,
            @AuthenticationPrincipal JWTUserData usuario,
            @RequestParam(value = "message", required = false) String message,
            @RequestParam(value = "files", required = false) List<MultipartFile> files
    ) {
        MensagemDTO mensagem = chatService.processarNovaMensagemComAnexos(chatId, usuario, message, files);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Mensagem enviada com sucesso.");
        response.put("Body", mensagem);

        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{chatId}/toggle-ia")
    public ResponseEntity<Map<String, Object>> toggleIa(
            @PathVariable Long chatId,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        ChatDTO chatAtualizado = chatService.toggleIa(chatId, usuario);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", chatAtualizado.isIaAtiva() ? "IA ativada com sucesso." : "IA desativada com sucesso.");
        response.put("Body", chatAtualizado);

        return ResponseEntity.ok(response);
    }
}
