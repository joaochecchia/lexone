package com.advocacychat.backend.config;

import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.model.UsuarioModel;
import com.advocacychat.backend.response.JWTUserData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

class TokenConfigTest {

    private TokenConfig tokenConfig;

    @BeforeEach
    void setUp() {
        tokenConfig = new TokenConfig();
        ReflectionTestUtils.setField(tokenConfig, "secret", "test-secret-key-for-unit-tests-only");
    }

    private UsuarioModel buildUsuario() {
        UsuarioModel u = new UsuarioModel();
        u.setId(1L);
        u.setEmail("teste@email.com");
        u.setNome("Teste");
        u.setRole(Role.CLIENTE);
        return u;
    }

    @Test
    void deveGerarTokenNaoNulo() {
        String token = tokenConfig.gerarToken(buildUsuario());
        assertThat(token).isNotNull().isNotBlank();
    }

    @Test
    void deveGerarTokenComTresParte() {
        String token = tokenConfig.gerarToken(buildUsuario());
        assertThat(token.split("\\.")).hasSize(3);
    }

    @Test
    void deveVerificarTokenValidoERetornarDados() {
        UsuarioModel usuario = buildUsuario();
        String token = tokenConfig.gerarToken(usuario);

        Optional<JWTUserData> resultado = tokenConfig.verifyToken(token);

        assertThat(resultado).isPresent();
        assertThat(resultado.get().email()).isEqualTo("teste@email.com");
        assertThat(resultado.get().id()).isEqualTo(1L);
        assertThat(resultado.get().name()).isEqualTo("Teste");
        assertThat(resultado.get().tipo()).isEqualTo("CLIENTE");
    }

    @Test
    void deveRetornarEmptyParaTokenInvalido() {
        Optional<JWTUserData> resultado = tokenConfig.verifyToken("token.invalido.aqui");
        assertThat(resultado).isEmpty();
    }

    @Test
    void deveRetornarEmptyParaTokenVazio() {
        Optional<JWTUserData> resultado = tokenConfig.verifyToken("");
        assertThat(resultado).isEmpty();
    }

    @Test
    void deveRetornarEmptyParaTokenAssinadoComSegredoDiferente() {
        TokenConfig outroConfig = new TokenConfig();
        ReflectionTestUtils.setField(outroConfig, "secret", "outro-segredo-diferente");

        String tokenOutroSegredo = outroConfig.gerarToken(buildUsuario());
        Optional<JWTUserData> resultado = tokenConfig.verifyToken(tokenOutroSegredo);

        assertThat(resultado).isEmpty();
    }

    @Test
    void deveGerarTokenDiferentesParaUsuariosDiferentes() {
        UsuarioModel u1 = buildUsuario();
        UsuarioModel u2 = buildUsuario();
        u2.setId(2L);
        u2.setEmail("outro@email.com");

        String t1 = tokenConfig.gerarToken(u1);
        String t2 = tokenConfig.gerarToken(u2);

        assertThat(t1).isNotEqualTo(t2);
    }

    @Test
    void deveTratarRoleNulaSemErro() {
        UsuarioModel usuario = buildUsuario();
        usuario.setRole(null);

        String token = tokenConfig.gerarToken(usuario);
        Optional<JWTUserData> resultado = tokenConfig.verifyToken(token);

        assertThat(resultado).isPresent();
        assertThat(resultado.get().tipo()).isNull();
    }
}
