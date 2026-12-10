package com.advocacychat.backend.controlller;

import com.advocacychat.backend.repository.ClienteRepository;
import com.advocacychat.backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/cadastro")
@RequiredArgsConstructor
public class CadastroVerificacaoController {

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;

    @GetMapping("/verificar")
    public ResponseEntity<Map<String, Boolean>> verificar(
            @RequestParam String campo,
            @RequestParam String valor
    ) {
        if (valor == null || valor.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        boolean disponivel = switch (campo) {
            case "email" -> !usuarioRepository.existsByEmail(valor.trim().toLowerCase());
            case "nome" -> !usuarioRepository.existsByNomeIgnoreCase(valor.trim());
            case "cpf" -> {
                String digits = valor.replaceAll("\\D", "");
                yield !clienteRepository.existsByCpf(digits) && !clienteRepository.existsByCpf(formatarCpf(digits));
            }
            case "telefone" -> {
                String digits = valor.replaceAll("\\D", "");
                yield !clienteRepository.existsByTelefone(digits) && !clienteRepository.existsByTelefone(formatarTelefone(digits));
            }
            default -> true;
        };

        return ResponseEntity.ok(Map.of("disponivel", disponivel));
    }

    private String formatarCpf(String d) {
        if (d.length() != 11) return d;
        return d.substring(0, 3) + "." + d.substring(3, 6) + "." + d.substring(6, 9) + "-" + d.substring(9);
    }

    private String formatarTelefone(String d) {
        if (d.length() == 11) return "(" + d.substring(0, 2) + ") " + d.substring(2, 7) + "-" + d.substring(7);
        if (d.length() == 10) return "(" + d.substring(0, 2) + ") " + d.substring(2, 6) + "-" + d.substring(6);
        return d;
    }
}
