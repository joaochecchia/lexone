package com.advocacychat.backend.service;

import com.advocacychat.backend.dto.AdminDTO;
import com.advocacychat.backend.dto.ClienteDTO;
import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.exceptions.*;
import com.advocacychat.backend.mapper.*;
import com.advocacychat.backend.model.UsuarioModel;
import com.advocacychat.backend.repository.*;
import com.advocacychat.backend.request.AlterarSenhaRequest;
import com.advocacychat.backend.request.UsuarioRequest;
import com.advocacychat.backend.response.UsuarioResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock private UsuarioMapper usuarioMapper;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private EscritorioRepository escritorioRepository;
    @Mock private AdminRepository adminRepository;
    @Mock private DonoRepository donoRepository;
    @Mock private ClienteRepository clienteRepository;
    @Mock private AdvogadoRepository advogadoRepository;
    @Mock private AdminMapper adminMapper;
    @Mock private DonoMapper donoMapper;
    @Mock private ClienteMapper clienteMapper;
    @Mock private AdvogadoMapper advogadoMapper;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioService usuarioService;

    private UsuarioModel usuarioSalvo;

    @BeforeEach
    void setUp() {
        usuarioSalvo = new UsuarioModel();
        usuarioSalvo.setId(1L);
        usuarioSalvo.setEmail("teste@email.com");
        usuarioSalvo.setNome("Teste");
        usuarioSalvo.setRole(Role.ADMIN);
        usuarioSalvo.setSenhaHash("hash_da_senha");
    }

    // ---- registerUser ----

    @Test
    void deveRegistrarAdminComSucesso() {
        AdminDTO adminDTO = new AdminDTO();

        UsuarioRequest request = UsuarioRequest.builder()
                .email("admin@test.com")
                .nome("Admin")
                .senhaHash("Senha123!")
                .role(Role.ADMIN)
                .ativo(true)
                .adminDTO(adminDTO)
                .build();

        when(usuarioRepository.existsByEmail(anyString())).thenReturn(false);
        when(usuarioMapper.requestToModel(any())).thenReturn(usuarioSalvo);
        when(passwordEncoder.encode(any())).thenReturn("hash");
        when(usuarioRepository.save(any())).thenReturn(usuarioSalvo);
        when(adminMapper.dtoToModel(any())).thenReturn(new com.advocacychat.backend.model.AdminModel());
        when(adminRepository.save(any())).thenReturn(null);

        UsuarioResponse resultado = usuarioService.registerUser(request);

        assertThat(resultado).isNotNull();
        assertThat(resultado.email()).isEqualTo("teste@email.com");
        verify(usuarioRepository).save(any());
    }

    @Test
    void deveLancarExcecaoQuandoClienteSemClienteDTO() {
        UsuarioRequest request = UsuarioRequest.builder()
                .email("cli@test.com")
                .nome("Cliente")
                .senhaHash("Senha123!")
                .role(Role.CLIENTE)
                .ativo(true)
                .clienteDTO(null)
                .build();

        assertThatThrownBy(() -> usuarioService.registerUser(request))
                .isInstanceOf(NullFieldException.class)
                .hasMessageContaining("ClienteDTO");
    }

    @Test
    void deveLancarExcecaoQuandoAdvogadoSemAdvogadoDTO() {
        UsuarioRequest request = UsuarioRequest.builder()
                .email("adv@test.com")
                .nome("Advogado")
                .senhaHash("Senha123!")
                .role(Role.ADVOGADO)
                .ativo(true)
                .advogadoDTO(null)
                .build();

        assertThatThrownBy(() -> usuarioService.registerUser(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("AdvogadoDTO");
    }

    @Test
    void deveLancarExcecaoQuandoEmailDuplicado() {
        AdminDTO adminDTO = new AdminDTO();
        UsuarioRequest request = UsuarioRequest.builder()
                .email("existente@test.com")
                .nome("Teste")
                .senhaHash("Senha123!")
                .role(Role.ADMIN)
                .ativo(true)
                .adminDTO(adminDTO)
                .build();

        when(usuarioRepository.existsByEmail("existente@test.com")).thenReturn(true);

        assertThatThrownBy(() -> usuarioService.registerUser(request))
                .isInstanceOf(UniqueFieldException.class);
    }

    @Test
    void deveLancarExcecaoQuandoClienteComAdvogadoDTO() {
        ClienteDTO clienteDTO = new ClienteDTO();
        UsuarioRequest request = UsuarioRequest.builder()
                .email("cli@test.com")
                .nome("Cliente")
                .senhaHash("Senha123!")
                .role(Role.CLIENTE)
                .ativo(true)
                .clienteDTO(clienteDTO)
                .advogadoDTO(new com.advocacychat.backend.dto.AdvogadoDTO())
                .build();

        assertThatThrownBy(() -> usuarioService.registerUser(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("AdvogadoDTO");
    }

    // ---- alterarSenha ----

    @Test
    void deveAlterarSenhaComSucesso() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuarioSalvo));
        when(passwordEncoder.matches("Atual@123", "hash_da_senha")).thenReturn(true);
        when(passwordEncoder.encode(anyString())).thenReturn("novo_hash");

        AlterarSenhaRequest req = new AlterarSenhaRequest("Atual@123", "Nova@Senha1");
        String resultado = usuarioService.alterarSenha(1L, req);

        assertThat(resultado).contains("alterada com sucesso");
        verify(usuarioRepository).save(usuarioSalvo);
    }

    @Test
    void deveLancarExcecaoQuandoSenhaAtualErrada() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuarioSalvo));
        when(passwordEncoder.matches("SenhaErrada", "hash_da_senha")).thenReturn(false);

        AlterarSenhaRequest req = new AlterarSenhaRequest("SenhaErrada", "Nova@Senha1");

        assertThatThrownBy(() -> usuarioService.alterarSenha(1L, req))
                .isInstanceOf(PasswordDontMatchException.class)
                .hasMessageContaining("Senha atual incorreta");
    }

    @Test
    void deveLancarExcecaoQuandoNovaSenhaFraca() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuarioSalvo));
        when(passwordEncoder.matches(any(), any())).thenReturn(true);

        AlterarSenhaRequest req = new AlterarSenhaRequest("Atual@123", "fraca");

        assertThatThrownBy(() -> usuarioService.alterarSenha(1L, req))
                .isInstanceOf(PasswordDontMatchException.class)
                .hasMessageContaining("requisitos");
    }

    @Test
    void deveLancarExcecaoQuandoNovaSenhaVazia() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuarioSalvo));

        AlterarSenhaRequest req = new AlterarSenhaRequest("Atual@123", "");

        assertThatThrownBy(() -> usuarioService.alterarSenha(1L, req))
                .isInstanceOf(NullFieldException.class)
                .hasMessageContaining("vazia");
    }

    @Test
    void deveLancarExcecaoQuandoUsuarioNaoEncontrado() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        AlterarSenhaRequest req = new AlterarSenhaRequest("Atual@123", "Nova@Senha1");

        assertThatThrownBy(() -> usuarioService.alterarSenha(99L, req))
                .isInstanceOf(NotFindObjectByIdentifierException.class)
                .hasMessageContaining("99");
    }

    @Test
    void deveLancarExcecaoQuandoNovaSenhaNullaBranca() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuarioSalvo));

        AlterarSenhaRequest req = new AlterarSenhaRequest("Atual@123", "   ");

        assertThatThrownBy(() -> usuarioService.alterarSenha(1L, req))
                .isInstanceOf(NullFieldException.class);
    }
}
