package com.example.tcpclientdemo.controller;

import com.example.tcpclientdemo.model.DeviceStatus;
import com.example.tcpclientdemo.service.DeviceRedisService;
import com.example.tcpclientdemo.tcp.DeviceConnectionManager;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/devices")
@Validated
public class DeviceClientController {

    private final DeviceConnectionManager connectionManager;
    private final DeviceRedisService redisService;

    public DeviceClientController(DeviceConnectionManager connectionManager, DeviceRedisService redisService) {
        this.connectionManager = connectionManager;
        this.redisService = redisService;
    }

    @GetMapping("/status")
    public Collection<DeviceStatus> status() {
        return connectionManager.allStatus();
    }

    @PostMapping("/{deviceId}/commands")
    public ResponseEntity<Map<String, Object>> sendCommand(
            @PathVariable String deviceId,
            @RequestBody @Valid CommandRequest request
    ) {
        boolean success = connectionManager.sendCommand(deviceId, request.command().trim());
        if (!success) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", "device not found"));
        }
        return ResponseEntity.ok(Map.of("success", true));
    }

    @GetMapping("/{deviceId}/latest")
    public ResponseEntity<String> latest(@PathVariable String deviceId) {
        return redisService.getLatest(deviceId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/{deviceId}/history")
    public List<String> history(@PathVariable String deviceId, @RequestParam(defaultValue = "20") int limit) {
        return redisService.getHistory(deviceId, limit);
    }

    public record CommandRequest(@NotBlank String command) {
    }
}
