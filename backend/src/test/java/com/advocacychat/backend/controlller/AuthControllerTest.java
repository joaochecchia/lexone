package com.advocacychat.backend.controlller;

import com.advocacychat.backend.config.TokenConfig;
import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.model.UsuarioModel;
import com.advocacychat.backend.response.UsuarioResponse;
import com.advocacychat.backend.service.LoginRateLimitService;
import com.advocacychat.backend.service.UsuarioService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockitoBean UsuarioService usuarioService;
    @MockitoBean AuthenticationManager authenticationManager;
    @MockitoBean TokenConfig tokenConfig;
    @MockitoBean LoginRateLimitService rateLimitService;

    private UsuarioModel buildUsuario() {
        UsuarioModel u = new UsuarioModel();
        u.setId(1L);
        u.setEmail("user@test.com");
        u.setNome("User Teste");
        u.setRole(Role.CLIENTE);
        u.setSenhaHash("hash");
        return u;
    }

    // ---- POST /auth/login ----

    @Test
    void deveRetornar200NoLoginComSucesso() throws Exception {
        UsuarioModel usuario = buildUsuario();
        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken(usuario, null, usuario.getAuthorities());

        when(authenticationManager.authenticate(any())).thenReturn(authToken);
        when(tokenConfig.gerarToken(usuario)).thenReturn("jwt.token.valido");

        String body = objectMapper.writeValueAsString(Map.of(
                "email", "user@test.com",
                "senha", "Senha123!"
        ));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.Message").value("Usuario logado com sucesso."))
                .andExpect(jsonPath("$.Body.token").value("jwt.token.valido"))
                .andExpect(jsonPath("$.Body.email").value("user@test.com"));
    }

    @Test
    void deveRetornar401QuandoCredenciaisInvalidas() throws Exception {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Credenciais inválidas"));
        when(rateLimitService.registerFailure(any())).thenReturn(4L);

        String body = objectMapper.writeValueAsString(Map.of(
                "email", "user@test.com",
                "senha", "SenhaErrada1"
        ));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.Message").value("Email ou senha inválidos."))
                .andExpect(jsonPath("$.tentativasRestantes").value(4));
    }

    // ---- POST /auth/register ----

    @Test
    void deveRetornar200NoRegistroComSucesso() throws Exception {
        UsuarioResponse resp = UsuarioResponse.builder()
                .id(1L)
                .email("novo@test.com")
                .build();

        when(usuarioService.registerUser(any())).thenReturn(resp);

        String body = objectMapper.writeValueAsString(Map.of(
                "email", "novo@test.com",
                "nome", "Novo Usuario",
                "senhaHash", "Senha123!",
                "role", "ADMIN",
                "ativo", true,
                "adminDTO", Map.of()
        ));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.Message").value("Usuario registrado com sucesso."))
                .andExpect(jsonPath("$.Body.email").value("novo@test.com"));
    }

    @Test
    void deveRetornar400QuandoEmailInvalidoNoRegistro() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "email", "email-invalido",
                "nome", "Teste",
                "senhaHash", "Senha123!",
                "role", "ADMIN",
                "ativo", true,
                "adminDTO", Map.of()
        ));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400QuandoSenhaMuitoCurtaNoRegistro() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "email", "user@test.com",
                "nome", "Teste",
                "senhaHash", "curta",
                "role", "ADMIN",
                "ativo", true,
                "adminDTO", Map.of()
        ));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400QuandoEmailEmBrancoNoRegistro() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "email", "",
                "nome", "Teste",
                "senhaHash", "Senha123!",
                "role", "ADMIN",
                "ativo", true,
                "adminDTO", Map.of()
        ));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }
}
