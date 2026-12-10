package com.advocacychat.backend.controlller;

import com.advocacychat.backend.dto.ClienteDTO;
import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.request.CriarClienteRequest;
import com.advocacychat.backend.request.UsuarioRequest;
import com.advocacychat.backend.response.ClienteResponse;
import com.advocacychat.backend.response.JWTUserData;
import com.advocacychat.backend.response.UsuarioResponse;
import com.advocacychat.backend.service.AccessControlService;
import com.advocacychat.backend.service.ClienteService;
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

@RestController
@RequestMapping("/cliente")
@RequiredArgsConstructor
public class ClienteController {

    private final ClienteService clienteService;
    private final UsuarioService usuarioService;
    private final AccessControlService accessControlService;
    private final ProfileVerificationService profileVerificationService;

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getClienteAutenticado(@AuthenticationPrincipal JWTUserData usuario) {
        ClienteResponse cliente = clienteService.findClienteByUserId(usuario.id());

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Cliente encontrado com sucesso.");
        response.put("Body", cliente);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getClienteByUserId/{id}")
    public ResponseEntity<Map<String, Object>> getClienteByUserId(
            @PathVariable Long id,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireClienteUsuarioAccess(usuario, id);
        ClienteResponse cliente = clienteService.findClienteByUserId(id);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Cliente encontrado com sucesso.");
        response.put("Body", cliente);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getCliente/{id}")
    public ResponseEntity<Map<String, Object>> getClienteById(
            @PathVariable Long id,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireClienteAccess(usuario, id);
        ClienteResponse cliente = clienteService.findClienteById(id);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Cliente encontrado com sucesso.");
        response.put("Body", cliente);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getByEscritorioId/{escritorioId}")
    public ResponseEntity<Map<String, Object>> getByEscritorioId(
            @PathVariable Long escritorioId,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireEscritorioAccess(usuario, escritorioId);
        List<ClienteResponse> clientes = clienteService.findClientesByEscritorioId(escritorioId);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Clientes encontrados com sucesso.");
        response.put("Body", clientes);

        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> criarCliente(
            @Valid @RequestBody CriarClienteRequest request,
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

        ClienteDTO clienteDTO = new ClienteDTO();
        clienteDTO.setTelefone(request.telefone());
        clienteDTO.setCpf(request.cpf());
        clienteDTO.setEscritorioId(escritorioId);

        UsuarioRequest usuarioRequest = UsuarioRequest.builder()
                .email(request.email())
                .nome(request.nome())
                .senhaHash(request.senha())
                .role(Role.CLIENTE)
                .ativo(true)
                .clienteDTO(clienteDTO)
                .build();

        UsuarioResponse novoUsuario = usuarioService.registerUser(usuarioRequest);
        ClienteResponse criado = clienteService.findClienteByUserId(novoUsuario.id());

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Cliente criado com sucesso.");
        response.put("Body", criado);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateCliente(
            @PathVariable Long id,
            @Valid @RequestBody ClienteDTO request,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireClienteAccess(usuario, id);
        boolean alteracaoPropria = accessControlService.hasRole(usuario, Role.CLIENTE);
        if (alteracaoPropria) {
            profileVerificationService.requireVerifiedProfileChange(usuario);
        }
        ClienteResponse cliente = clienteService.patchClienteFull(id, request);
        if (alteracaoPropria) {
            profileVerificationService.clearVerifiedProfileChange(usuario);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Cliente atualizado com sucesso.");
        response.put("Body", cliente);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/me")
    public ResponseEntity<Map<String, Object>> updateClienteAutenticado(
            @Valid @RequestBody ClienteDTO request,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        profileVerificationService.requireVerifiedProfileChange(usuario);
        ClienteResponse atual = clienteService.findClienteByUserId(usuario.id());
        ClienteResponse cliente = clienteService.patchClienteFull(atual.clienteId(), request);
        profileVerificationService.clearVerifiedProfileChange(usuario);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Cliente atualizado com sucesso.");
        response.put("Body", cliente);

        return ResponseEntity.ok(response);
    }

    @PatchMapping("/patchCliente/{id}")
    public ResponseEntity<Map<String, Object>> patchCliente(
            @PathVariable Long id,
            @RequestBody ClienteDTO request,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireClienteAccess(usuario, id);
        boolean alteracaoPropria = accessControlService.hasRole(usuario, Role.CLIENTE);
        if (alteracaoPropria) {
            profileVerificationService.requireVerifiedProfileChange(usuario);
        }
        ClienteResponse cliente = clienteService.patchClienteById(id, request);
        if (alteracaoPropria) {
            profileVerificationService.clearVerifiedProfileChange(usuario);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Cliente editado com sucesso.");
        response.put("Body", cliente);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteCliente(
            @PathVariable Long id,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        accessControlService.requireClienteAccess(usuario, id);
        Long idDeletado = clienteService.deleteClienteById(id);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Cliente deletado com sucesso.");
        response.put("Body", "Id do cliente deletado: " + idDeletado);

        return ResponseEntity.ok(response);
    }
}
