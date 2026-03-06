package com.example.tcpclientdemo.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class DeviceRedisService {

    private static final Logger log = LoggerFactory.getLogger(DeviceRedisService.class);
    private static final String ONLINE_HASH_KEY = "iot:device:online";
    private static final String LAST_SEEN_HASH_KEY = "iot:device:lastSeen";
    private static final int DEFAULT_HISTORY_LIMIT = 200;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public DeviceRedisService(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public void saveMessage(String deviceId, Map<String, Object> message) {
        String payload = toJson(message);
        String latestKey = latestKey(deviceId);
        String historyKey = historyKey(deviceId);

        redisTemplate.opsForValue().set(latestKey, payload, Duration.ofDays(1));
        redisTemplate.opsForList().leftPush(historyKey, payload);
        redisTemplate.opsForList().trim(historyKey, 0, DEFAULT_HISTORY_LIMIT - 1);
        redisTemplate.opsForHash().put(LAST_SEEN_HASH_KEY, deviceId, Instant.now().toString());
    }

    public Optional<String> getLatest(String deviceId) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(latestKey(deviceId)));
    }

    public List<String> getHistory(String deviceId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, DEFAULT_HISTORY_LIMIT));
        List<String> range = redisTemplate.opsForList().range(historyKey(deviceId), 0, safeLimit - 1);
        return range == null ? Collections.emptyList() : range;
    }

    public void updateDeviceOnline(String deviceId, boolean online) {
        redisTemplate.opsForHash().put(ONLINE_HASH_KEY, deviceId, String.valueOf(online));
        if (!online) {
            redisTemplate.opsForHash().put(LAST_SEEN_HASH_KEY, deviceId, Instant.now().toString());
        }
    }

    private String latestKey(String deviceId) {
        return "iot:device:" + deviceId + ":latest";
    }

    private String historyKey(String deviceId) {
        return "iot:device:" + deviceId + ":history";
    }

    private String toJson(Map<String, Object> message) {
        try {
            return objectMapper.writeValueAsString(message);
        } catch (JsonProcessingException e) {
            log.warn("Serialize message failed, fallback to toString. error={}", e.getMessage());
            return message.toString();
        }
    }
}
