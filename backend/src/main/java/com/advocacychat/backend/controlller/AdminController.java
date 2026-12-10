package com.advocacychat.backend.controlller;

import com.advocacychat.backend.dto.AdminDTO;
import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.request.UsuarioRequest;
import com.advocacychat.backend.response.AdminResponse;
import com.advocacychat.backend.response.JWTUserData;
import com.advocacychat.backend.service.AdminService;
import com.advocacychat.backend.service.ProfileVerificationService;
import com.advocacychat.backend.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final UsuarioService usuarioService;
    private final ProfileVerificationService profileVerificationService;

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getAdminAutenticado(@AuthenticationPrincipal JWTUserData usuario) {
        AdminResponse admin = adminService.findAdminByUsuarioId(usuario.id());

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Admin encontrado com sucesso.");
        response.put("Body", admin);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getAll")
    public ResponseEntity<Map<String, Object>> getAllAdmins() {
        List<AdminResponse> admins = adminService.findAllAdmins();

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Admins encontrados com sucesso.");
        response.put("Body", admins);

        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> criarAdmin(@RequestBody Map<String, String> body) {
        AdminDTO adminDTO = new AdminDTO();

        UsuarioRequest usuarioRequest = UsuarioRequest.builder()
                .email(body.get("email"))
                .nome(body.get("nome"))
                .senhaHash(body.get("senha"))
                .role(Role.ADMIN)
                .ativo(true)
                .adminDTO(adminDTO)
                .build();

        usuarioService.registerUser(usuarioRequest);

        List<AdminResponse> admins = adminService.findAllAdmins();
        AdminResponse criado = admins.stream()
                .filter(a -> a.email().equals(body.get("email")))
                .findFirst()
                .orElseThrow();

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Admin criado com sucesso.");
        response.put("Body", criado);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/getAdminByUserId/{userId}")
    public ResponseEntity<Map<String, Object>> getAdminByUserId(@PathVariable Long userId) {
        AdminResponse admin = adminService.findAdminByUsuarioId(userId);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Admin encontrado com sucesso.");
        response.put("Body", admin);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateAdmin(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        AdminResponse atual = adminService.findAdminByUsuarioId(usuario.id());
        boolean alteracaoPropria = atual.adminId().equals(id);
        if (alteracaoPropria) {
            profileVerificationService.requireVerifiedProfileChange(usuario);
        }
        AdminResponse admin = adminService.updateAdminById(id, body);
        if (alteracaoPropria) {
            profileVerificationService.clearVerifiedProfileChange(usuario);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Admin atualizado com sucesso.");
        response.put("Body", admin);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/me")
    public ResponseEntity<Map<String, Object>> updateAdminAutenticado(
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal JWTUserData usuario
    ) {
        profileVerificationService.requireVerifiedProfileChange(usuario);
        AdminResponse atual = adminService.findAdminByUsuarioId(usuario.id());
        AdminResponse admin = adminService.updateAdminById(atual.adminId(), body);
        profileVerificationService.clearVerifiedProfileChange(usuario);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Admin atualizado com sucesso.");
        response.put("Body", admin);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteAdmin(@PathVariable Long id) {
        Long idDeletado = adminService.deleteAdminById(id);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Admin deletado com sucesso.");
        response.put("Body", "Id do admin deletado: " + idDeletado);

        return ResponseEntity.ok(response);
    }
}
