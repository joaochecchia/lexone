package com.advocacychat.backend.service;

import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.exceptions.UnauthorizedRoleException;
import com.advocacychat.backend.model.AdvogadoModel;
import com.advocacychat.backend.model.DonoModel;
import com.advocacychat.backend.repository.AdvogadoRepository;
import com.advocacychat.backend.repository.ChatRepository;
import com.advocacychat.backend.repository.ClienteRepository;
import com.advocacychat.backend.repository.DonoRepository;
import com.advocacychat.backend.response.JWTUserData;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AccessControlService {

    private final ChatRepository chatRepository;
    private final ClienteRepository clienteRepository;
    private final AdvogadoRepository advogadoRepository;
    private final DonoRepository donoRepository;

    public boolean hasRole(JWTUserData usuario, Role role) {
        return usuario != null
                && usuario.tipo() != null
                && role.name().equalsIgnoreCase(usuario.tipo());
    }

    public boolean hasAnyRole(JWTUserData usuario, Role... roles) {
        for (Role role : roles) {
            if (hasRole(usuario, role)) {
                return true;
            }
        }
        return false;
    }

    public void requireAnyRole(JWTUserData usuario, Role... roles) {
        if (!hasAnyRole(usuario, roles)) {
            throw new UnauthorizedRoleException("Sem permissão para executar esta ação.");
        }
    }

    public void requireOwnUserOrAdmin(JWTUserData usuario, Long usuarioId) {
        if (hasRole(usuario, Role.ADMIN) || isSameUser(usuario, usuarioId)) {
            return;
        }
        throw new UnauthorizedRoleException("Sem permissão para acessar dados de outro usuário.");
    }

    public boolean canAccessChat(JWTUserData usuario, Long chatId) {
        if (chatId == null || usuario == null) {
            return false;
        }
        if (hasRole(usuario, Role.ADMIN)) {
            return true;
        }
        if (hasRole(usuario, Role.CLIENTE)) {
            return chatRepository.existsByIdAndCliente_Usuario_Id(chatId, usuario.id());
        }
        return findEscritorioId(usuario)
                .map(escritorioId -> chatRepository.existsByIdAndEscritorio_Id(chatId, escritorioId))
                .orElse(false);
    }

    public void requireChatAccess(JWTUserData usuario, Long chatId) {
        if (!canAccessChat(usuario, chatId)) {
            throw new UnauthorizedRoleException("Usuário não autorizado a acessar este chat.");
        }
    }

    public boolean canAccessEscritorio(JWTUserData usuario, Long escritorioId) {
        if (escritorioId == null || usuario == null) {
            return false;
        }
        if (hasRole(usuario, Role.ADMIN)) {
            return true;
        }
        return findEscritorioId(usuario)
                .map(id -> Objects.equals(id, escritorioId))
                .orElse(false);
    }

    public void requireEscritorioAccess(JWTUserData usuario, Long escritorioId) {
        if (!canAccessEscritorio(usuario, escritorioId)) {
            throw new UnauthorizedRoleException("Sem permissão para acessar este escritório.");
        }
    }

    public boolean canAccessCliente(JWTUserData usuario, Long clienteId) {
        if (clienteId == null || usuario == null) {
            return false;
        }
        if (hasRole(usuario, Role.ADMIN)) {
            return true;
        }
        if (hasRole(usuario, Role.CLIENTE)) {
            return clienteRepository.existsByIdAndUsuario_Id(clienteId, usuario.id());
        }
        return findEscritorioId(usuario)
                .map(escritorioId -> clienteRepository.existsByIdAndEscritorio_Id(clienteId, escritorioId))
                .orElse(false);
    }

    public void requireClienteAccess(JWTUserData usuario, Long clienteId) {
        if (!canAccessCliente(usuario, clienteId)) {
            throw new UnauthorizedRoleException("Sem permissão para acessar este cliente.");
        }
    }

    public void requireClienteUsuarioAccess(JWTUserData usuario, Long usuarioId) {
        if (hasRole(usuario, Role.ADMIN) || isSameUser(usuario, usuarioId)) {
            return;
        }

        boolean autorizado = clienteRepository.findByUsuario_Id(usuarioId)
                .map(cliente -> canAccessCliente(usuario, cliente.getId()))
                .orElse(false);
        if (!autorizado) {
            throw new UnauthorizedRoleException("Sem permissão para acessar este cliente.");
        }
    }

    public boolean canAccessAdvogado(JWTUserData usuario, Long advogadoId) {
        if (advogadoId == null || usuario == null) {
            return false;
        }
        if (hasRole(usuario, Role.ADMIN)) {
            return true;
        }
        if (hasRole(usuario, Role.ADVOGADO)) {
            return advogadoRepository.existsByIdAndUsuario_Id(advogadoId, usuario.id());
        }
        if (hasRole(usuario, Role.DONO)) {
            return findEscritorioId(usuario)
                    .map(escritorioId -> advogadoRepository.existsByIdAndEscritorio_Id(advogadoId, escritorioId))
                    .orElse(false);
        }
        return false;
    }

    public void requireAdvogadoAccess(JWTUserData usuario, Long advogadoId) {
        if (!canAccessAdvogado(usuario, advogadoId)) {
            throw new UnauthorizedRoleException("Sem permissão para acessar este advogado.");
        }
    }

    public void requireAdvogadoUsuarioAccess(JWTUserData usuario, Long usuarioId) {
        if (hasRole(usuario, Role.ADMIN) || isSameUser(usuario, usuarioId)) {
            return;
        }

        boolean autorizado = advogadoRepository.findByUsuario_Id(usuarioId)
                .map(advogado -> canAccessAdvogado(usuario, advogado.getId()))
                .orElse(false);
        if (!autorizado) {
            throw new UnauthorizedRoleException("Sem permissão para acessar este advogado.");
        }
    }

    public boolean canAccessDono(JWTUserData usuario, Long donoId) {
        if (donoId == null || usuario == null) {
            return false;
        }
        return hasRole(usuario, Role.ADMIN)
                || (hasRole(usuario, Role.DONO)
                && donoRepository.existsByIdAndUsuario_Id(donoId, usuario.id()));
    }

    public void requireDonoAccess(JWTUserData usuario, Long donoId) {
        if (!canAccessDono(usuario, donoId)) {
            throw new UnauthorizedRoleException("Sem permissão para acessar este dono.");
        }
    }

    public void requireDonoUsuarioAccess(JWTUserData usuario, Long usuarioId) {
        if (hasRole(usuario, Role.ADMIN) || isSameUser(usuario, usuarioId)) {
            return;
        }
        throw new UnauthorizedRoleException("Sem permissão para acessar dados de outro dono.");
    }

    public Long requireManagedEscritorioId(JWTUserData usuario) {
        return findEscritorioId(usuario)
                .orElseThrow(() -> new UnauthorizedRoleException("Usuário não está vinculado a um escritório."));
    }

    private boolean isSameUser(JWTUserData usuario, Long usuarioId) {
        return usuario != null && Objects.equals(usuario.id(), usuarioId);
    }

    private Optional<Long> findEscritorioId(JWTUserData usuario) {
        if (usuario == null || usuario.id() == null) {
            return Optional.empty();
        }

        if (hasRole(usuario, Role.DONO)) {
            return donoRepository.findByUsuario_Id(usuario.id())
                    .map(DonoModel::getEscritorio)
                    .map(escritorio -> escritorio != null ? escritorio.getId() : null);
        }

        if (hasRole(usuario, Role.ADVOGADO)) {
            return advogadoRepository.findByUsuario_Id(usuario.id())
                    .map(AdvogadoModel::getEscritorio)
                    .map(escritorio -> escritorio != null ? escritorio.getId() : null);
        }

        return Optional.empty();
    }
}
