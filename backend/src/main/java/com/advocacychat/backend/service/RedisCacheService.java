package com.advocacychat.backend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisCacheService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public Optional<String> getString(String key) {
        try {
            return Optional.ofNullable(redisTemplate.opsForValue().get(key));
        } catch (RuntimeException e) {
            log.debug("Falha ao ler cache Redis para a chave {}", key, e);
            return Optional.empty();
        }
    }

    public void setString(String key, String value, Duration ttl) {
        if (value == null) {
            return;
        }

        try {
            redisTemplate.opsForValue().set(key, value, ttl);
        } catch (RuntimeException e) {
            log.debug("Falha ao gravar cache Redis para a chave {}", key, e);
        }
    }

    public <T> Optional<T> getJson(String key, TypeReference<T> typeReference) {
        Optional<String> cached = getString(key);
        if (cached.isEmpty()) {
            return Optional.empty();
        }

        try {
            return Optional.ofNullable(objectMapper.readValue(cached.get(), typeReference));
        } catch (JsonProcessingException e) {
            log.debug("Falha ao desserializar cache Redis para a chave {}", key, e);
            delete(key);
            return Optional.empty();
        }
    }

    public void setJson(String key, Object value, Duration ttl) {
        if (value == null) {
            return;
        }

        try {
            setString(key, objectMapper.writeValueAsString(value), ttl);
        } catch (JsonProcessingException e) {
            log.debug("Falha ao serializar cache Redis para a chave {}", key, e);
        }
    }

    public void delete(String key) {
        try {
            redisTemplate.delete(key);
        } catch (RuntimeException e) {
            log.debug("Falha ao remover cache Redis para a chave {}", key, e);
        }
    }

    public void delete(Collection<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return;
        }

        try {
            redisTemplate.delete(keys);
        } catch (RuntimeException e) {
            log.debug("Falha ao remover chaves de cache Redis", e);
        }
    }

    public void rememberKey(String indexKey, String key, Duration ttl) {
        try {
            redisTemplate.opsForSet().add(indexKey, key);
            redisTemplate.expire(indexKey, ttl);
        } catch (RuntimeException e) {
            log.debug("Falha ao indexar chave de cache Redis {}", key, e);
        }
    }

    public void deleteTrackedKeys(String indexKey) {
        try {
            Set<String> keys = redisTemplate.opsForSet().members(indexKey);
            delete(keys);
            redisTemplate.delete(indexKey);
        } catch (RuntimeException e) {
            log.debug("Falha ao remover chaves indexadas de cache Redis {}", indexKey, e);
        }
    }
}
