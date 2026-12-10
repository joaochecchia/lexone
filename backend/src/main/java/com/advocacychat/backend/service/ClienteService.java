package com.advocacychat.backend.service;

import com.advocacychat.backend.dto.ClienteDTO;
import com.advocacychat.backend.exceptions.NotFindObjectByIdentifierException;
import com.advocacychat.backend.exceptions.UniqueFieldException;
import com.advocacychat.backend.model.ClienteModel;
import com.advocacychat.backend.model.UsuarioModel;
import com.advocacychat.backend.repository.ClienteRepository;
import com.advocacychat.backend.repository.UsuarioRepository;
import com.advocacychat.backend.response.ClienteResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ClienteService {

    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;

    public List<ClienteResponse> findClientesByEscritorioId(Long escritorioId) {
        return clienteRepository.findByEscritorio_Id(escritorioId)
                .stream()
                .map(ClienteResponse::fromModel)
                .toList();
    }

    public ClienteResponse patchClienteFull(Long id, ClienteDTO request) {
        ClienteModel model = clienteRepository.findById(id)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Cliente com id " + id + " nao existe."
                ));

        java.util.Map<String, String> errors = new java.util.LinkedHashMap<>();
        if (request.getCpf() != null && clienteRepository.existsByCpfAndIdNot(request.getCpf(), id))
            errors.put("cpf", "CPF já cadastrado.");
        if (request.getTelefone() != null && clienteRepository.existsByTelefoneAndIdNot(request.getTelefone(), id))
            errors.put("telefone", "Telefone já cadastrado.");
        if (model.getUsuario() != null && request.getEmail() != null &&
                usuarioRepository.existsByEmailAndIdNot(request.getEmail(), model.getUsuario().getId()))
            errors.put("email", "E-mail já cadastrado.");
        if (!errors.isEmpty()) throw new UniqueFieldException(errors);

        if (request.getCpf() != null) model.setCpf(request.getCpf());
        if (request.getTelefone() != null) model.setTelefone(request.getTelefone());

        if (model.getUsuario() != null) {
            UsuarioModel usuario = model.getUsuario();
            if (request.getNome() != null) usuario.setNome(request.getNome());
            if (request.getEmail() != null) usuario.setEmail(request.getEmail());
            usuarioRepository.save(usuario);
        }

        return ClienteResponse.fromModel(clienteRepository.save(model));
    }

    public ClienteResponse findClienteByUserId(Long id) {
        ClienteModel model = clienteRepository.findByUsuario_Id(id)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Usuario com id " + id + " nao existe."
                ));

        return ClienteResponse.fromModel(model);
    }

    public ClienteResponse findClienteById(Long id) {
        ClienteModel model = clienteRepository.findById(id)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Cliente com id " + id + " nao existe."
                ));

        return ClienteResponse.fromModel(model);
    }

    public ClienteResponse patchClienteById(Long id, ClienteDTO request) {
        ClienteModel model = clienteRepository.findById(id)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Cliente com id " + id + " nao existe."
                ));

        java.util.Map<String, String> errors = new java.util.LinkedHashMap<>();
        if (request.getCpf() != null && clienteRepository.existsByCpfAndIdNot(request.getCpf(), id))
            errors.put("cpf", "CPF já cadastrado.");
        if (request.getTelefone() != null && clienteRepository.existsByTelefoneAndIdNot(request.getTelefone(), id))
            errors.put("telefone", "Telefone já cadastrado.");
        if (!errors.isEmpty()) throw new UniqueFieldException(errors);

        if (request.getCpf() != null) model.setCpf(request.getCpf());
        if (request.getTelefone() != null) model.setTelefone(request.getTelefone());

        return ClienteResponse.fromModel(clienteRepository.save(model));
    }

    @jakarta.transaction.Transactional
    public Long deleteClienteById(Long id) {
        ClienteModel cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Cliente com id " + id + " nao existe."
                ));

        Long usuarioId = cliente.getUsuario() != null ? cliente.getUsuario().getId() : null;

        cliente.setUsuario(null);
        clienteRepository.delete(cliente);

        if (usuarioId != null) {
            usuarioRepository.deleteById(usuarioId);
        }

        return id;
    }
}
