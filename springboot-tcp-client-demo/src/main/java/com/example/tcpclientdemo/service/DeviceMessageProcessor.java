package com.example.tcpclientdemo.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class DeviceMessageProcessor {

    private static final Logger log = LoggerFactory.getLogger(DeviceMessageProcessor.class);

    private final DeviceRedisService deviceRedisService;

    public DeviceMessageProcessor(DeviceRedisService deviceRedisService) {
        this.deviceRedisService = deviceRedisService;
    }

    public void process(String deviceId, String rawMessage) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("deviceId", deviceId);
        event.put("receivedAt", Instant.now().toString());
        event.put("raw", rawMessage);

        Map<String, String> fields = parseKeyValue(rawMessage);
        if (!fields.isEmpty()) {
            event.put("fields", fields);
            appendBusinessResult(event, fields);
        }

        log.info("Device message processed. deviceId={}, payload={}", deviceId, rawMessage);
        try {
            deviceRedisService.saveMessage(deviceId, event);
        } catch (Exception e) {
            // Do not break TCP read loop when Redis is temporarily unavailable.
            log.warn("Save message to Redis failed. deviceId={}, error={}", deviceId, e.getMessage());
        }
    }

    private void appendBusinessResult(Map<String, Object> event, Map<String, String> fields) {
        String tempValue = fields.get("temp");
        if (tempValue == null) {
            return;
        }

        try {
            double temp = Double.parseDouble(tempValue);
            if (temp >= 60.0) {
                event.put("alarm", "HIGH_TEMP");
            } else if (temp <= 0.0) {
                event.put("alarm", "LOW_TEMP");
            } else {
                event.put("alarm", "NORMAL");
            }
        } catch (NumberFormatException ignored) {
            // Ignore malformed numbers from device side.
        }
    }

    private Map<String, String> parseKeyValue(String rawMessage) {
        Map<String, String> fields = new LinkedHashMap<>();
        String[] segments = rawMessage.split(";");
        for (String segment : segments) {
            int idx = segment.indexOf('=');
            if (idx <= 0 || idx >= segment.length() - 1) {
                continue;
            }
            String key = segment.substring(0, idx).trim();
            String value = segment.substring(idx + 1).trim();
            if (!key.isEmpty() && !value.isEmpty()) {
                fields.put(key, value);
            }
        }
        return fields;
    }
}
