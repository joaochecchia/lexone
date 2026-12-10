package com.advocacychat.backend.controlller;

import com.advocacychat.backend.config.TokenConfig;
import com.advocacychat.backend.dto.ClienteDTO;
import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.exceptions.UnauthorizedRoleException;
import com.advocacychat.backend.model.UsuarioModel;
import com.advocacychat.backend.request.AlterarSenhaRequest;
import com.advocacychat.backend.request.LoginRequest;
import com.advocacychat.backend.request.UsuarioRequest;
import com.advocacychat.backend.response.JWTUserData;
import com.advocacychat.backend.response.LoginResponse;
import com.advocacychat.backend.response.UsuarioResponse;
import com.advocacychat.backend.service.LoginRateLimitService;
import com.advocacychat.backend.service.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/auth/")
@RequiredArgsConstructor
public class AuthController {

    private final UsuarioService userService;
    private final AuthenticationManager authenticationManager;
    private final TokenConfig tokenConfig;
    private final LoginRateLimitService rateLimitService;

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody @Valid UsuarioRequest request) {
        ClienteDTO clienteDTO = request.clienteDTO() != null ? request.clienteDTO() : new ClienteDTO();
        UsuarioRequest clienteRequest = UsuarioRequest.builder()
                .email(request.email())
                .nome(request.nome())
                .senhaHash(request.senhaHash())
                .role(Role.CLIENTE)
                .ativo(true)
                .clienteDTO(clienteDTO)
                .build();

        UsuarioResponse newUser = userService.registerUser(clienteRequest);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", "Usuario registrado com sucesso.");
        response.put("Body", newUser);

        return ResponseEntity.ok(response);
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String ip = getClientIp(httpRequest);

        if (rateLimitService.isBlocked(ip)) {
            Map<String, Object> response = new HashMap<>();
            response.put("Message", "Muitas tentativas. Tente novamente em 30 minutos.");
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(response);
        }

        try {
            UsernamePasswordAuthenticationToken userAndPass =
                    new UsernamePasswordAuthenticationToken(request.email(), request.senha());
            Authentication authentication = authenticationManager.authenticate(userAndPass);

            UsuarioModel usuario = (UsuarioModel) authentication.getPrincipal();
            String token = tokenConfig.gerarToken(usuario);

            rateLimitService.clearAttempts(ip);
            setJwtCookie(httpResponse, token);

            Map<String, Object> response = new HashMap<>();
            response.put("Message", "Usuario logado com sucesso.");
            response.put("Body", new LoginResponse(usuario.getId(), usuario.getEmail(), token));

            return ResponseEntity.ok(response);

        } catch (BadCredentialsException e) {
            long remaining = rateLimitService.registerFailure(ip);
            Map<String, Object> response = new HashMap<>();
            response.put("Message", "Email ou senha inválidos.");
            response.put("tentativasRestantes", remaining);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
        }
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(
            @CookieValue(name = "jwt", required = false) String cookieToken,
            @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
        String token = resolveToken(cookieToken, authHeader);
        if (token == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        Optional<JWTUserData> userData = tokenConfig.verifyToken(token);
        if (userData.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        JWTUserData user = userData.get();
        Map<String, Object> body = new HashMap<>();
        body.put("id", user.id());
        body.put("email", user.email());
        body.put("nome", user.name());
        body.put("role", user.tipo().toLowerCase());

        Map<String, Object> response = new HashMap<>();
        response.put("Body", body);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse httpResponse) {
        ResponseCookie cookie = ResponseCookie.from("jwt", "")
                .httpOnly(true)
                .path("/")
                .maxAge(0)
                .sameSite("Lax")
                .build();
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/alterarSenha/{id}")
    public ResponseEntity<Map<String, Object>> alterarSenha(
            @PathVariable Long id,
            @RequestBody AlterarSenhaRequest request
    ) {
        JWTUserData usuarioAutenticado = (JWTUserData) SecurityContextHolder
                .getContext().getAuthentication().getPrincipal();

        if (!usuarioAutenticado.id().equals(id)) {
            throw new UnauthorizedRoleException("Sem permissão para alterar a senha de outro usuário.");
        }

        String mensagem = userService.alterarSenha(id, request);

        Map<String, Object> response = new HashMap<>();
        response.put("Message", mensagem);

        return ResponseEntity.ok(response);
    }

    private void setJwtCookie(HttpServletResponse response, String token) {
        ResponseCookie cookie = ResponseCookie.from("jwt", token)
                .httpOnly(true)
                .path("/")
                .maxAge(86400)
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String resolveToken(String cookieToken, String authHeader) {
        if (cookieToken != null && !cookieToken.isBlank()) return cookieToken;
        if (authHeader != null && authHeader.startsWith("Bearer ")) return authHeader.substring(7);
        return null;
    }

    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
