package com.advocacychat.backend.controlller;

import com.advocacychat.backend.dto.AdvogadoDTO;
import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.request.CriarAdvogadoRequest;
import com.advocacychat.backend.request.UsuarioRequest;
import com.advocacychat.backend.response.AdvogadoResponse;
import com.advocacychat.backend.response.JWTUserData;
import com.advocacychat.backend.service.AccessControlService;
import com.advocacychat.backend.service.AdvogadoService;
import com.advocacychat.backend.service.ProfileVerificationService;
import com.advocacychat.backend.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/advogado")
@RequiredArgsConstructor
public class AdvogadoController {

    private final AdvogadoService advogadoService;
    private final UsuarioService usuarioService;
    private final AccessControlService accessControlService;
    private final ProfileVerificationService profileVerificationService;

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getAdvogadoAutenticado(@AuthenticationPrincipal JWTUserData usuario) {
        Optional<AdvogadoResponse> advogado = advogadoService.findAdvogadoByUserId(usuario.id());

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Advogado encontrado com sucesso.");
        response.put("Body", advogado.get());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getAdvogadoByUserId/{id}")
    public ResponseEntity<Map<String, Object>> getAvogadoByUserId(
            @PathVariable Long id,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireAdvogadoUsuarioAccess(usuario, id);
        Optional<AdvogadoResponse> advogado = advogadoService.findAdvogadoByUserId(id);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Advogado encontrado com sucesso.");
        response.put("Body", advogado.get());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getAdvogado/{id}")
    public ResponseEntity<Map<String, Object>> getAdvogadoById(
            @PathVariable Long id,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireAdvogadoAccess(usuario, id);
        Optional<AdvogadoResponse> advogado = advogadoService.findAdvogadoById(id);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Advogado encontrado com sucesso.");
        response.put("Body", advogado.get());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getByEscritorioId/{escritorioId}")
    public ResponseEntity<Map<String, Object>> getByEscritorioId(
            @PathVariable Long escritorioId,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireEscritorioAccess(usuario, escritorioId);
        List<AdvogadoResponse> advogados = advogadoService.findAdvogadosByEscritorioId(escritorioId);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Advogados encontrados com sucesso.");
        response.put("Body", advogados);

        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> criarAdvogado(
            @Valid @RequestBody CriarAdvogadoRequest request,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        Long escritorioId = request.escritorioId();
        if (!accessControlService.hasRole(usuario, Role.ADMIN)) {
            Long escritorioGerenciado = accessControlService.requireManagedEscritorioId(usuario);
            if (escritorioId != null && !escritorioGerenciado.equals(escritorioId)) {
                accessControlService.requireEscritorioAccess(usuario, escritorioId);
            }
            escritorioId = escritorioGerenciado;
        }

        AdvogadoDTO advogadoDTO = new AdvogadoDTO();
        advogadoDTO.setOab(request.oab());
        advogadoDTO.setTelefone(request.telefone());
        advogadoDTO.setEscritorioId(escritorioId);

        UsuarioRequest usuarioRequest = UsuarioRequest.builder()
                .email(request.email())
                .nome(request.nome())
                .senhaHash(request.senha())
                .role(Role.ADVOGADO)
                .ativo(true)
                .advogadoDTO(advogadoDTO)
                .build();

        usuarioService.registerUser(usuarioRequest);

        List<AdvogadoResponse> advogados = advogadoService.findAdvogadosByEscritorioId(escritorioId);
        AdvogadoResponse criado = advogados.stream()
                .filter(a -> a.email().equals(request.email()))
                .findFirst()
                .orElseThrow();

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Advogado criado com sucesso.");
        response.put("Body", criado);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateAdvogado(
            @PathVariable Long id,
            @Valid @RequestBody AdvogadoDTO request,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireAdvogadoAccess(usuario, id);
        boolean alteracaoPropria = accessControlService.hasRole(usuario, Role.ADVOGADO);
        if (alteracaoPropria) {
            profileVerificationService.requireVerifiedProfileChange(usuario);
        }
        if (!accessControlService.hasRole(usuario, Role.ADMIN) && request.getEscritorioId() != null) {
            accessControlService.requireEscritorioAccess(usuario, request.getEscritorioId());
        }
        Optional<AdvogadoResponse> advogado = advogadoService.patchAdvogadoFull(id, request);
        if (alteracaoPropria) {
            profileVerificationService.clearVerifiedProfileChange(usuario);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Advogado atualizado com sucesso.");
        response.put("Body", advogado.get());

        return ResponseEntity.ok(response);
    }

    @PutMapping("/me")
    public ResponseEntity<Map<String, Object>> updateAdvogadoAutenticado(
            @Valid @RequestBody AdvogadoDTO request,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        profileVerificationService.requireVerifiedProfileChange(usuario);
        Optional<AdvogadoResponse> atual = advogadoService.findAdvogadoByUserId(usuario.id());
        request.setEscritorioId(null);
        Optional<AdvogadoResponse> advogado = advogadoService.patchAdvogadoFull(atual.get().advogadoId(), request);
        profileVerificationService.clearVerifiedProfileChange(usuario);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Advogado atualizado com sucesso.");
        response.put("Body", advogado.get());

        return ResponseEntity.ok(response);
    }

    @PatchMapping("/patchAdvogado/{id}")
    public ResponseEntity<Map<String, Object>> patchAdvogadoByUserId(
            @PathVariable Long id,
            @RequestBody AdvogadoDTO request,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireAdvogadoAccess(usuario, id);
        boolean alteracaoPropria = accessControlService.hasRole(usuario, Role.ADVOGADO);
        if (alteracaoPropria) {
            profileVerificationService.requireVerifiedProfileChange(usuario);
        }
        if (!accessControlService.hasRole(usuario, Role.ADMIN) && request.getEscritorioId() != null) {
            accessControlService.requireEscritorioAccess(usuario, request.getEscritorioId());
        }
        Optional<AdvogadoResponse> advogado = advogadoService.patchAdvogadoById(id, request);
        if (alteracaoPropria) {
            profileVerificationService.clearVerifiedProfileChange(usuario);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Advogado editado com sucesso.");
        response.put("Body", advogado.get());

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteAdvogado(
            @PathVariable Long id,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireAdvogadoAccess(usuario, id);
        Long idDeletado = advogadoService.deleteAdvogadoById(id);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Advogado deletado com sucesso.");
        response.put("Body", "Id do advogado deletado: " + idDeletado);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Map<String, Object>> deleteAdvogadoLegacy(
            @PathVariable Long id,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireAdvogadoAccess(usuario, id);
        Long idDeletado = advogadoService.deleteAdvogadoById(id);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Advogado deletado com sucesso.");
        response.put("Body", "Id do advogado deletado: " + idDeletado);

        return ResponseEntity.ok(response);
    }
}
