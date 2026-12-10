package com.advocacychat.backend.response;

import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.model.DonoModel;

public record DonoResponse(
        Long donoId,
        Long usuarioId,
        String nome,
        String email,
        Role role,
        Boolean ativo,
        String telefone,
        Long escritorioId,
        String escritorioNome
) {
    public static DonoResponse fromModel(DonoModel dono) {
        Long escritorioId = null;
        String escritorioNome = null;
        if (dono.getEscritorio() != null) {
            escritorioId = dono.getEscritorio().getId();
            escritorioNome = dono.getEscritorio().getNomeEscritorio();
        }
        return new DonoResponse(
                dono.getId(),
                dono.getUsuario() != null ? dono.getUsuario().getId() : null,
                dono.getUsuario() != null ? dono.getUsuario().getNome() : null,
                dono.getUsuario() != null ? dono.getUsuario().getEmail() : null,
                dono.getUsuario() != null ? dono.getUsuario().getRole() : null,
                dono.getUsuario() != null ? dono.getUsuario().getAtivo() : null,
                dono.getTelefone(),
                escritorioId,
                escritorioNome
        );
    }
}
