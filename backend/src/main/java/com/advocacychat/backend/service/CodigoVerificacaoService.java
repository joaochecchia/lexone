package com.advocacychat.backend.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class CodigoVerificacaoService {

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String PREFIX_CODIGO    = "2fa:codigo:";
    private static final String PREFIX_VERIFIED  = "2fa:verified:";
    private static final int    TTL_CODIGO_MIN   = 5;
    private static final int    TTL_VERIFIED_MIN = 10;
    private static final int    MAX_TENTATIVAS   = 5;
    private static final String PREFIX_TENTATIVAS = "2fa:tentativas:";

    public String gerarEArmazenar(String email, String proposito) {
        String codigo = String.format("%06d", new SecureRandom().nextInt(1_000_000));
        redisTemplate.opsForValue().set(
                chave(PREFIX_CODIGO, email, proposito),
                codigo,
                TTL_CODIGO_MIN, TimeUnit.MINUTES
        );
        redisTemplate.delete(chave(PREFIX_TENTATIVAS, email, proposito));
        return codigo;
    }

    public boolean verificar(String email, String proposito, String codigo) {
        String chaveCode  = chave(PREFIX_CODIGO, email, proposito);
        String chaveTent  = chave(PREFIX_TENTATIVAS, email, proposito);

        Object tentativasObj = redisTemplate.opsForValue().get(chaveTent);
        int tentativas = tentativasObj != null ? Integer.parseInt(tentativasObj.toString()) : 0;
        if (tentativas >= MAX_TENTATIVAS) return false;

        Object stored = redisTemplate.opsForValue().get(chaveCode);
        if (stored == null || !stored.toString().equals(codigo)) {
            redisTemplate.opsForValue().increment(chaveTent);
            redisTemplate.expire(chaveTent, TTL_CODIGO_MIN, TimeUnit.MINUTES);
            return false;
        }

        redisTemplate.delete(chaveCode);
        redisTemplate.delete(chaveTent);
        redisTemplate.opsForValue().set(
                chave(PREFIX_VERIFIED, email, proposito),
                "true",
                TTL_VERIFIED_MIN, TimeUnit.MINUTES
        );
        return true;
    }

    public boolean isVerificado(String email, String proposito) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(chave(PREFIX_VERIFIED, email, proposito)));
    }

    public void limparVerificado(String email, String proposito) {
        redisTemplate.delete(chave(PREFIX_VERIFIED, email, proposito));
    }

    private String chave(String prefix, String email, String proposito) {
        return prefix + proposito + ":" + email;
    }
}
