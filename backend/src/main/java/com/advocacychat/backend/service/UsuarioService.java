package com.advocacychat.backend.service;
import com.advocacychat.backend.exceptions.*;
import com.advocacychat.backend.mapper.*;
import com.advocacychat.backend.model.*;
import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.repository.*;
import com.advocacychat.backend.request.AlterarSenhaRequest;
import com.advocacychat.backend.request.UsuarioRequest;
import com.advocacychat.backend.response.UsuarioResponse;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Transactional
@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioMapper usuarioMapper;

    private final UsuarioRepository usuarioRepository;

    private final EscritorioRepository escritorioRepository;

    private final AdminRepository adminRepository;
    private final DonoRepository donoRepository;
    private final ClienteRepository clienteRepository;
    private final AdvogadoRepository advogadoRepository;

    private final AdminMapper adminMapper;
    private final DonoMapper donoMapper;
    private final ClienteMapper clienteMapper;
    private final AdvogadoMapper advogadoMapper;

    private final PasswordEncoder passwordEncoder;

    public UsuarioResponse registerUser(UsuarioRequest request) {

        if (request.role() == Role.CLIENTE && request.clienteDTO() == null) {
            throw new NullFieldException("ClienteDTO é obrigatório para clientes.");
        }

        if (request.role() == Role.ADVOGADO && request.advogadoDTO() == null) {
            throw new BusinessRuleException("AdvogadoDTO é obrigatório para advogados.");
        }

        if (request.role() == Role.ADMIN && request.adminDTO() == null) {
            throw new BusinessRuleException("AdminDTO é obrigatório para administradores.");
        }

        if (request.role() == Role.CLIENTE && request.advogadoDTO() != null) {
            throw new BusinessRuleException("Cliente não pode possuir AdvogadoDTO.");
        }

        java.util.Map<String, String> uniquenessErrors = new java.util.LinkedHashMap<>();
        if (usuarioRepository.existsByEmail(request.email()))
            uniquenessErrors.put("email", "E-mail já cadastrado.");
        if (request.role() == Role.CLIENTE && request.clienteDTO() != null) {
            if (request.clienteDTO().getCpf() != null && clienteRepository.existsByCpf(request.clienteDTO().getCpf()))
                uniquenessErrors.put("cpf", "CPF já cadastrado.");
            if (request.clienteDTO().getTelefone() != null && clienteRepository.existsByTelefone(request.clienteDTO().getTelefone()))
                uniquenessErrors.put("telefone", "Telefone já cadastrado.");
        }
        if (request.role() == Role.ADVOGADO && request.advogadoDTO() != null) {
            if (request.advogadoDTO().getOab() != null && advogadoRepository.existsByOab(request.advogadoDTO().getOab()))
                uniquenessErrors.put("oab", "OAB já cadastrada.");
            if (request.advogadoDTO().getTelefone() != null && advogadoRepository.existsByTelefone(request.advogadoDTO().getTelefone()))
                uniquenessErrors.put("telefone", "Telefone já cadastrado.");
        }
        if (!uniquenessErrors.isEmpty()) throw new UniqueFieldException(uniquenessErrors);

        if (request.role() == Role.ADVOGADO && request.advogadoDTO() != null && request.advogadoDTO().getEscritorioId() != null) {
            if (!escritorioRepository.existsById(request.advogadoDTO().getEscritorioId())) {
                throw new NotFindObjectByIdentifierException("Escritório não existe.");
            }
        }

        if (request.role() == Role.DONO && request.donoDTO() != null &&
            request.donoDTO().getEscritorioId() != null) {

            if (!escritorioRepository.existsById(request.donoDTO().getEscritorioId())) {
                throw new NotFindObjectByIdentifierException("Escritório não existe.");
            }
        }

        UsuarioModel usuarioModel = usuarioMapper.requestToModel(request);
        usuarioModel.setSenhaHash(passwordEncoder.encode(usuarioModel.getSenhaHash()));

        UsuarioModel novoUsuario = usuarioRepository.save(usuarioModel);

        if(request.role() == Role.ADMIN){
            AdminModel admin = adminMapper.dtoToModel(request.adminDTO());
            admin.setUsuario(novoUsuario);

            adminRepository.save(admin);
        }

        if (request.role() == Role.DONO) {
            DonoModel dono = donoMapper.dtoToModel(request.donoDTO());
            dono.setUsuario(novoUsuario);

            if (request.donoDTO().getEscritorioId() != null) {
                EscritorioModel escritorio = escritorioRepository.findById(
                        request.donoDTO().getEscritorioId()
                ).orElseThrow(() -> new NotFindObjectByIdentifierException("Escritório não existe"));

                dono.setEscritorio(escritorio);
            }

            donoRepository.save(dono);
        }

        if (request.role() == Role.CLIENTE) {
            ClienteModel cliente = clienteMapper.dtoToModel(request.clienteDTO());
            cliente.setUsuario(novoUsuario);

            EscritorioModel escritorioCliente = null;
            if (request.clienteDTO().getEscritorioId() != null) {
                escritorioCliente = escritorioRepository.findById(
                        request.clienteDTO().getEscritorioId()
                ).orElseThrow(() -> new NotFindObjectByIdentifierException("Escritório não existe"));
                cliente.setEscritorio(escritorioCliente);
            }

            ChatModel chat = new ChatModel();
            chat.setCliente(cliente);
            chat.setEscritorio(escritorioCliente);

            cliente.setChats(List.of(chat));

            clienteRepository.save(cliente);
        }

        if (request.role() == Role.ADVOGADO) {
            AdvogadoModel advogado = advogadoMapper.dtoToModel(request.advogadoDTO());
            advogado.setUsuario(novoUsuario);

            if (request.advogadoDTO().getEscritorioId() != null) {
                EscritorioModel escritorio = escritorioRepository.findById(
                        request.advogadoDTO().getEscritorioId()
                ).orElseThrow(() -> new NotFindObjectByIdentifierException("Escritório não existe"));

                advogado.setEscritorio(escritorio);
            }

            advogadoRepository.save(advogado);
        }

        return UsuarioResponse.builder()
                .id(novoUsuario.getId())
                .email(novoUsuario.getEmail())
                .build();
    }

    public String alterarSenha(Long id, AlterarSenhaRequest request){

        UsuarioModel usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new NotFindObjectByIdentifierException(
                        "Usuário com id " + id + " não existe."
                ));

        if (request.novaSenha() == null || request.novaSenha().isBlank()) {
            throw new NullFieldException("A nova senha não pode ser vazia.");
        }

        if (request.senhaAtual() != null && !passwordEncoder.matches(request.senhaAtual(), usuario.getSenhaHash())) {
            throw new PasswordDontMatchException("Senha atual incorreta.");
        }

        String regex = "^(?=.*[A-Z])(?=.*[0-9]).{8,}$";
        if (!request.novaSenha().matches(regex)) {
            throw new PasswordDontMatchException("Senha nao cumpre com os requisitos.");
        }

        usuario.setSenhaHash(passwordEncoder.encode(request.novaSenha()));
        usuarioRepository.save(usuario);

        return "Senha do usuário com id " + usuario.getId() + " alterada com sucesso.";
    }
}
