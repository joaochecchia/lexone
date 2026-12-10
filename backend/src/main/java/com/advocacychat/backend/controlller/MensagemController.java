package com.advocacychat.backend.controlller;

import com.advocacychat.backend.dto.MensagemDTO;
import com.advocacychat.backend.model.MensagemAnexoModel;
import com.advocacychat.backend.response.JWTUserData;
import com.advocacychat.backend.service.ChatService;
import com.advocacychat.backend.service.MensagemAnexoService;
import com.advocacychat.backend.service.MensagensService;
import com.advocacychat.backend.service.ObjectStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

import java.nio.charset.StandardCharsets;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/mensagem")
@RequiredArgsConstructor
public class MensagemController {

    private final MensagensService mensagensService;
    private final MensagemAnexoService mensagemAnexoService;
    private final ChatService chatService;
    private final ObjectStorageService objectStorageService;

    @PostMapping("/post")
    public ResponseEntity<Map<String, Object>> postMensagem(
            @RequestBody MensagemDTO mensagemDTO,
            @AuthenticationPrincipal JWTUserData usuario
    ){
        chatService.validateChatAccess(usuario, mensagemDTO.getChatId());
        mensagemDTO.setUsuarioId(usuario.id());
        mensagensService.registrarMensagem(mensagemDTO);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Mensagem registrada com sucesso.");
        return ResponseEntity.ok(response);
    }

    @GetMapping("get/{id}")
    public List<MensagemDTO> getAllMensagem(
            @PathVariable Long id,
            @AuthenticationPrincipal JWTUserData usuario
    ){
        chatService.validateChatAccess(usuario, id);
        return mensagensService.buscarMensagensPorChatId(id);
    }

    @GetMapping("/chat/{chatId}/mensagens")
    public ResponseEntity<Map<String, Object>> listarMensagens(
            @PathVariable Long chatId,
            @RequestParam(defaultValue = "0") int page,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        chatService.validateChatAccess(usuario, chatId);
        List<MensagemDTO> mensagens =
                mensagensService.buscarUltimasMensagensPorChat(chatId, page);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Últimas 30 mensagens buscadas com sucesso.");
        response.put("Body", mensagens);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/anexo/{anexoId}/download")
    public ResponseEntity<InputStreamResource> baixarAnexo(
            @PathVariable Long anexoId,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        MensagemAnexoModel anexo = mensagemAnexoService.buscarPorId(anexoId);
        Long chatId = anexo.getMensagem().getChat().getId();
        chatService.validateChatAccess(usuario, chatId);

        ResponseInputStream<GetObjectResponse> arquivo = objectStorageService.download(anexo.getObjectKey());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(anexo.getMimeType()))
                .contentLength(anexo.getTamanho())
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(anexo.getNomeOriginal(), StandardCharsets.UTF_8)
                                .build()
                                .toString()
                )
                .body(new InputStreamResource(arquivo));
    }
}
