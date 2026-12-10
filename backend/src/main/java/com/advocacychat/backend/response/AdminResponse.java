package com.advocacychat.backend.response;

import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.model.AdminModel;

public record AdminResponse(
        Long adminId,
        Long usuarioId,
        String nome,
        String email,
        Role role,
        Boolean ativo
) {
    public static AdminResponse fromModel(AdminModel admin) {
        return new AdminResponse(
                admin.getId(),
                admin.getUsuario() != null ? admin.getUsuario().getId() : null,
                admin.getUsuario() != null ? admin.getUsuario().getNome() : null,
                admin.getUsuario() != null ? admin.getUsuario().getEmail() : null,
                admin.getUsuario() != null ? admin.getUsuario().getRole() : null,
                admin.getUsuario() != null ? admin.getUsuario().getAtivo() : null
        );
    }
}
