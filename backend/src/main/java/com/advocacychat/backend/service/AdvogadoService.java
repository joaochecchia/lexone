package com.advocacychat.backend.service;

import com.advocacychat.backend.dto.AdvogadoDTO;
import com.advocacychat.backend.exceptions.NotFindObjectByIdentifierException;
import com.advocacychat.backend.exceptions.UniqueFieldException;
import com.advocacychat.backend.model.AdvogadoModel;
import com.advocacychat.backend.model.EscritorioModel;
import com.advocacychat.backend.model.UsuarioModel;
import com.advocacychat.backend.repository.AdvogadoRepository;
import com.advocacychat.backend.repository.EscritorioRepository;
import com.advocacychat.backend.repository.MensagensRepository;
import com.advocacychat.backend.repository.UsuarioRepository;
import com.advocacychat.backend.response.AdvogadoResponse;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AdvogadoService {

    private final AdvogadoRepository advogadoRepository;
    private final EscritorioRepository escritorioRepository;
    private final MensagensRepository mensagensRepository;
    private final UsuarioRepository usuarioRepository;

    public List<AdvogadoResponse> findAdvogadosByEscritorioId(Long escritorioId) {
        return advogadoRepository.findByEscritorio_Id(escritorioId)
                .stream()
                .map(AdvogadoResponse::fromModel)
                .toList();
    }

    public Optional<AdvogadoResponse> findAdvogadoByUserId(Long id){
        Optional<AdvogadoModel> model = advogadoRepository.findByUsuario_Id(id);

        if(model.isEmpty()){
            throw new NotFindObjectByIdentifierException("Advogado com id " + id + " nao existe.");
        }

        return Optional.of(AdvogadoResponse.fromModel(model.get()));
    }

    public Optional<AdvogadoResponse> findAdvogadoById(Long id){
        Optional<AdvogadoModel> model = advogadoRepository.findById(id);

        if(model.isEmpty()){
            throw new NotFindObjectByIdentifierException("Advogado com id " + id + " nao existe.");
        }

        return Optional.of(AdvogadoResponse.fromModel(model.get()));
    }


    public Optional<AdvogadoResponse> patchAdvogadoFull(Long id, AdvogadoDTO request) {
        AdvogadoModel model = advogadoRepository.findById(id)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Advogado com id " + id + " nao existe."
                ));

        java.util.Map<String, String> errors = new java.util.LinkedHashMap<>();
        if (request.getOab() != null && advogadoRepository.existsByOabAndIdNot(request.getOab(), id))
            errors.put("oab", "OAB já cadastrada.");
        if (request.getTelefone() != null && advogadoRepository.existsByTelefoneAndIdNot(request.getTelefone(), id))
            errors.put("telefone", "Telefone já cadastrado.");
        if (model.getUsuario() != null && request.getEmail() != null &&
                usuarioRepository.existsByEmailAndIdNot(request.getEmail(), model.getUsuario().getId()))
            errors.put("email", "E-mail já cadastrado.");
        if (!errors.isEmpty()) throw new UniqueFieldException(errors);

        if (request.getOab() != null) model.setOab(request.getOab());
        if (request.getTelefone() != null) model.setTelefone(request.getTelefone());

        if (request.getEscritorioId() != null) {
            EscritorioModel escritorio = escritorioRepository.findById(request.getEscritorioId())
                    .orElseThrow(() -> new NotFindObjectByIdentifierException(
                            "Escritório com id " + request.getEscritorioId() + " não existe."
                    ));
            model.setEscritorio(escritorio);
        }

        if (model.getUsuario() != null) {
            UsuarioModel usuario = model.getUsuario();
            if (request.getNome() != null) usuario.setNome(request.getNome());
            if (request.getEmail() != null) usuario.setEmail(request.getEmail());
            usuarioRepository.save(usuario);
        }

        return Optional.of(AdvogadoResponse.fromModel(advogadoRepository.save(model)));
    }

    public Optional<AdvogadoResponse> patchAdvogadoById(Long id, AdvogadoDTO request) {
        AdvogadoModel model = advogadoRepository.findById(id)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Advogado com id " + id + " nao existe."
                ));

        java.util.Map<String, String> errors = new java.util.LinkedHashMap<>();
        if (request.getOab() != null && advogadoRepository.existsByOabAndIdNot(request.getOab(), id))
            errors.put("oab", "OAB já cadastrada.");
        if (request.getTelefone() != null && advogadoRepository.existsByTelefoneAndIdNot(request.getTelefone(), id))
            errors.put("telefone", "Telefone já cadastrado.");
        if (!errors.isEmpty()) throw new UniqueFieldException(errors);

        if (request.getOab() != null) model.setOab(request.getOab());
        if (request.getTelefone() != null) model.setTelefone(request.getTelefone());

        if (request.getEscritorioId() != null) {
            EscritorioModel escritorio = escritorioRepository.findById(request.getEscritorioId())
                    .orElseThrow(() -> new NotFindObjectByIdentifierException(
                            "Escritório com id " + request.getEscritorioId() + " não existe."
                    ));
            model.setEscritorio(escritorio);
        }

        AdvogadoModel atualizado = advogadoRepository.save(model);

        return Optional.of(AdvogadoResponse.fromModel(atualizado));
    }


    @Transactional
    public Long deleteAdvogadoById(Long id) {

        AdvogadoModel advogado = advogadoRepository.findById(id)
                .orElseThrow(() ->
                        new NotFindObjectByIdentifierException(
                                "Advogado com id " + id + " nao existe."
                        )
                );

        Long usuarioId = advogado.getUsuario() != null ? advogado.getUsuario().getId() : null;
        if (usuarioId != null) {
            mensagensRepository.deleteAllByUsuario_Id(usuarioId);
        }

        advogadoRepository.delete(advogado);

        if (usuarioId != null) {
            usuarioRepository.deleteById(usuarioId);
        }

        return id;
    }

}
