package com.advocacychat.backend.service;

import com.advocacychat.backend.dto.DonoDTO;
import com.advocacychat.backend.exceptions.NotFindObjectByIdentifierException;
import com.advocacychat.backend.exceptions.UniqueFieldException;
import com.advocacychat.backend.model.DonoModel;
import com.advocacychat.backend.model.EscritorioModel;
import com.advocacychat.backend.model.UsuarioModel;
import com.advocacychat.backend.repository.DonoRepository;
import com.advocacychat.backend.repository.EscritorioRepository;
import com.advocacychat.backend.repository.UsuarioRepository;
import com.advocacychat.backend.response.DonoResponse;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class DonoService {

    private final DonoRepository donoRepository;
    private final EscritorioRepository escritorioRepository;
    private final UsuarioRepository usuarioRepository;

    public Optional<DonoResponse> findDonoByUserId(Long usuarioId) {
        DonoModel dono = donoRepository.findByUsuario_Id(usuarioId)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Dono com usuarioId " + usuarioId + " não existe."
                ));
        return Optional.of(DonoResponse.fromModel(dono));
    }

    public List<DonoResponse> findAllDonos() {
        return donoRepository.findAll()
                .stream()
                .map(DonoResponse::fromModel)
                .toList();
    }

    public Optional<DonoResponse> patchDonoById(Long donoId, DonoDTO request) {
        DonoModel dono = donoRepository.findById(donoId)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Dono com id " + donoId + " não existe."
                ));

        if (request.getTelefone() != null) {
            dono.setTelefone(request.getTelefone());
        }

        if (request.getEscritorioId() != null) {
            EscritorioModel escritorio = escritorioRepository.findById(request.getEscritorioId())
                    .orElseThrow(() -> new NotFindObjectByIdentifierException(
                            "Escritório com id " + request.getEscritorioId() + " não existe."
                    ));
            dono.setEscritorio(escritorio);
        }

        if (dono.getUsuario() != null) {
            UsuarioModel usuario = dono.getUsuario();
            if (request.getNome() != null) {
                usuario.setNome(request.getNome());
            }
            if (request.getEmail() != null) {
                if (usuarioRepository.existsByEmailAndIdNot(request.getEmail(), usuario.getId())) {
                    throw new UniqueFieldException("email", "E-mail já cadastrado.");
                }
                usuario.setEmail(request.getEmail());
            }
            usuarioRepository.save(usuario);
        }

        DonoModel atualizado = donoRepository.save(dono);
        return Optional.of(DonoResponse.fromModel(atualizado));
    }

    @Transactional
    public Long deleteDonoById(Long donoId) {
        DonoModel dono = donoRepository.findById(donoId)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Dono com id " + donoId + " não existe."
                ));
        donoRepository.delete(dono);
        return donoId;
    }
}
