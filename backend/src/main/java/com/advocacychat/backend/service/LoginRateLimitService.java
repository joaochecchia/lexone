package com.advocacychat.backend.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class LoginRateLimitService {

    private final StringRedisTemplate redisTemplate;

    private static final int MAX_ATTEMPTS = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final Duration BLOCK = Duration.ofMinutes(30);

    public boolean isBlocked(String ip) {
        return Boolean.TRUE.equals(redisTemplate.hasKey("login:blocked:" + ip));
    }

    public long registerFailure(String ip) {
        String key = "login:attempts:" + ip;
        Long count = redisTemplate.opsForValue().increment(key);
        if (count == null) count = 1L;

        if (count == 1) {
            redisTemplate.expire(key, WINDOW);
        }
        if (count >= MAX_ATTEMPTS) {
            redisTemplate.opsForValue().set("login:blocked:" + ip, "1", BLOCK);
        }

        return Math.max(0, MAX_ATTEMPTS - count);
    }

    public void clearAttempts(String ip) {
        redisTemplate.delete("login:attempts:" + ip);
        redisTemplate.delete("login:blocked:" + ip);
    }
}
