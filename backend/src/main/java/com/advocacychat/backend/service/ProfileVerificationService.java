package com.advocacychat.backend.service;

import com.advocacychat.backend.exceptions.UnauthorizedRoleException;
import com.advocacychat.backend.response.JWTUserData;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProfileVerificationService {

    private static final String PROPOSITO_ALTERAR_DADOS = "alterar_dados";

    private final CodigoVerificacaoService codigoVerificacaoService;

    public void requireVerifiedProfileChange(JWTUserData usuario) {
        if (usuario == null || usuario.email() == null || usuario.email().isBlank()) {
            throw new UnauthorizedRoleException("Sessão inválida para confirmar alteração de perfil.");
        }

        String email = usuario.email().trim().toLowerCase();
        if (!codigoVerificacaoService.isVerificado(email, PROPOSITO_ALTERAR_DADOS)) {
            throw new UnauthorizedRoleException("Confirme sua identidade antes de alterar dados do perfil.");
        }
    }

    public void clearVerifiedProfileChange(JWTUserData usuario) {
        codigoVerificacaoService.limparVerificado(usuario.email().trim().toLowerCase(), PROPOSITO_ALTERAR_DADOS);
    }
}
