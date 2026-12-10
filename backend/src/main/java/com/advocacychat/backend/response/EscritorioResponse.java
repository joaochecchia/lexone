package com.advocacychat.backend.response;

import com.advocacychat.backend.model.EscritorioModel;

public record EscritorioResponse(
        Long id,
        String nome,
        String cnpj,
        String telefone,
        String emailContato,
        Long numeroAdvogados,
        String nomeDono
) {
    public static EscritorioResponse fromModel(EscritorioModel model) {
        return new EscritorioResponse(
                model.getId(),
                model.getNomeEscritorio(),
                model.getCnpj(),
                model.getTelefone(),
                model.getEmailContato(),
                model.getNumeroAdvogados(),
                model.getNomeDono()
        );
    }
}
