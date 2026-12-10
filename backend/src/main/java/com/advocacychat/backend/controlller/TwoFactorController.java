package com.advocacychat.backend.controlller;

import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.model.UsuarioModel;
import com.advocacychat.backend.repository.AdvogadoRepository;
import com.advocacychat.backend.repository.ClienteRepository;
import com.advocacychat.backend.repository.DonoRepository;
import com.advocacychat.backend.repository.UsuarioRepository;
import com.advocacychat.backend.service.CodigoVerificacaoService;
import com.advocacychat.backend.service.EmailService;
import com.advocacychat.backend.service.SmsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/auth/2fa")
@RequiredArgsConstructor
public class TwoFactorController {

    private final CodigoVerificacaoService codigoService;
    private final EmailService emailService;
    private final SmsService smsService;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final AdvogadoRepository advogadoRepository;
    private final DonoRepository donoRepository;

    @PostMapping("/enviar")
    public ResponseEntity<Map<String, String>> enviar(@RequestBody Map<String, String> body) {
        String email     = body.get("email");
        String proposito = body.getOrDefault("proposito", "geral");
        String canal     = body.getOrDefault("canal", "email");

        if (email == null || email.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "E-mail é obrigatório."));
        }

        UsuarioModel usuario = usuarioRepository.findUsuarioByEmail(email.trim().toLowerCase()).orElse(null);
        if (usuario == null) {
            return ResponseEntity.ok(Map.of(
                "message", "Se o e-mail estiver cadastrado, você receberá o código.",
                "contato", ""
            ));
        }

        String codigo = codigoService.gerarEArmazenar(email.trim().toLowerCase(), proposito);

        try {
            if ("sms".equals(canal)) {
                String telefone = buscarTelefone(usuario);
                if (telefone == null || telefone.isBlank()) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("error", "Nenhum telefone cadastrado para este usuário."));
                }
                if (!smsService.isConfigured()) {
                    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                            .body(Map.of("error", "Envio de SMS não está disponível no momento."));
                }
                smsService.enviarCodigoVerificacao(telefone, codigo, proposito);
                return ResponseEntity.ok(Map.of(
                    "message", "Código enviado via SMS.",
                    "contato", mascarTelefone(telefone)
                ));
            } else {
                emailService.enviarCodigoVerificacao(email.trim().toLowerCase(), codigo, proposito);
                return ResponseEntity.ok(Map.of(
                    "message", "Código enviado para " + email + ".",
                    "contato", mascarEmail(email.trim().toLowerCase())
                ));
            }
        } catch (Exception e) {
            log.error("Erro ao enviar código 2FA ({}) para {}: {}", canal, email, e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Não foi possível enviar o código. Tente novamente."));
        }
    }

    @PostMapping("/verificar")
    public ResponseEntity<Map<String, String>> verificar(@RequestBody Map<String, String> body) {
        String email     = body.get("email");
        String proposito = body.getOrDefault("proposito", "geral");
        String codigo    = body.get("codigo");

        if (email == null || email.isBlank() || codigo == null || codigo.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "E-mail e código são obrigatórios."));
        }

        if (!codigoService.verificar(email.trim().toLowerCase(), proposito, codigo)) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                    .body(Map.of("error", "Código inválido ou expirado."));
        }

        return ResponseEntity.ok(Map.of("message", "Código verificado com sucesso."));
    }

    private String buscarTelefone(UsuarioModel usuario) {
        return switch (usuario.getRole()) {
            case CLIENTE  -> clienteRepository.findByUsuario_Id(usuario.getId())
                    .map(c -> c.getTelefone()).orElse(null);
            case ADVOGADO -> advogadoRepository.findByUsuario_Id(usuario.getId())
                    .map(a -> a.getTelefone()).orElse(null);
            case DONO     -> donoRepository.findByUsuario_Id(usuario.getId())
                    .map(d -> d.getTelefone()).orElse(null);
            default       -> null;
        };
    }

    private String mascarEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 1) return email;
        return email.charAt(0) + "***" + email.substring(at);
    }

    private String mascarTelefone(String telefone) {
        String digits = telefone.replaceAll("\\D", "");
        if (digits.length() < 4) return telefone;
        String ultimos = digits.substring(digits.length() - 4);
        return "*****-" + ultimos;
    }
}
