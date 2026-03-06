package com.example.tcpclientdemo.model;

public record DeviceStatus(
        String deviceId,
        String host,
        int port,
        boolean connected,
        long lastConnectedAtEpochMillis,
        long lastMessageAtEpochMillis
) {
}
