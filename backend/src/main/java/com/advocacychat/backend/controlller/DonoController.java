package com.advocacychat.backend.controlller;

import com.advocacychat.backend.dto.DonoDTO;
import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.request.CriarDonoRequest;
import com.advocacychat.backend.request.UsuarioRequest;
import com.advocacychat.backend.response.DonoResponse;
import com.advocacychat.backend.response.JWTUserData;
import com.advocacychat.backend.service.AccessControlService;
import com.advocacychat.backend.service.DonoService;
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
@RequestMapping("/dono")
@RequiredArgsConstructor
public class DonoController {

    private final DonoService donoService;
    private final UsuarioService usuarioService;
    private final AccessControlService accessControlService;
    private final ProfileVerificationService profileVerificationService;

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getDonoAutenticado(@AuthenticationPrincipal JWTUserData usuario) {
        Optional<DonoResponse> dono = donoService.findDonoByUserId(usuario.id());

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Dono encontrado com sucesso.");
        response.put("Body", dono.get());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getDonoByUserId/{id}")
    public ResponseEntity<Map<String, Object>> getDonoByUserId(
            @PathVariable Long id,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireDonoUsuarioAccess(usuario, id);
        Optional<DonoResponse> dono = donoService.findDonoByUserId(id);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Dono encontrado com sucesso.");
        response.put("Body", dono.get());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getAll")
    public ResponseEntity<Map<String, Object>> getAllDonos(@AuthenticationPrincipal JWTUserData usuario) {
        accessControlService.requireAnyRole(usuario, Role.ADMIN);
        List<DonoResponse> donos = donoService.findAllDonos();

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Donos encontrados com sucesso.");
        response.put("Body", donos);

        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> criarDono(
            @RequestBody CriarDonoRequest request,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireAnyRole(usuario, Role.ADMIN);
        DonoDTO donoDTO = new DonoDTO();
        donoDTO.setTelefone(request.telefone());
        donoDTO.setEscritorioId(request.escritorioId());

        UsuarioRequest usuarioRequest = UsuarioRequest.builder()
                .email(request.email())
                .nome(request.nome())
                .senhaHash(request.senha())
                .role(Role.DONO)
                .ativo(true)
                .donoDTO(donoDTO)
                .build();

        usuarioService.registerUser(usuarioRequest);

        List<DonoResponse> donos = donoService.findAllDonos();
        DonoResponse criado = donos.stream()
                .filter(d -> d.email().equals(request.email()))
                .findFirst()
                .orElseThrow();

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Dono criado com sucesso.");
        response.put("Body", criado);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateDono(
            @PathVariable Long id,
            @Valid @RequestBody DonoDTO request,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireDonoAccess(usuario, id);
        boolean alteracaoPropria = accessControlService.hasRole(usuario, Role.DONO);
        if (alteracaoPropria) {
            profileVerificationService.requireVerifiedProfileChange(usuario);
        }
        if (!accessControlService.hasRole(usuario, Role.ADMIN) && request.getEscritorioId() != null) {
            accessControlService.requireEscritorioAccess(usuario, request.getEscritorioId());
        }
        Optional<DonoResponse> dono = donoService.patchDonoById(id, request);
        if (alteracaoPropria) {
            profileVerificationService.clearVerifiedProfileChange(usuario);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Dono atualizado com sucesso.");
        response.put("Body", dono.get());

        return ResponseEntity.ok(response);
    }

    @PutMapping("/me")
    public ResponseEntity<Map<String, Object>> updateDonoAutenticado(
            @Valid @RequestBody DonoDTO request,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        profileVerificationService.requireVerifiedProfileChange(usuario);
        Optional<DonoResponse> atual = donoService.findDonoByUserId(usuario.id());
        request.setEscritorioId(null);
        Optional<DonoResponse> dono = donoService.patchDonoById(atual.get().donoId(), request);
        profileVerificationService.clearVerifiedProfileChange(usuario);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Dono atualizado com sucesso.");
        response.put("Body", dono.get());

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteDono(
            @PathVariable Long id,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireAnyRole(usuario, Role.ADMIN);
        Long idDeletado = donoService.deleteDonoById(id);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Dono deletado com sucesso.");
        response.put("Body", "Id do dono deletado: " + idDeletado);

        return ResponseEntity.ok(response);
    }
}
