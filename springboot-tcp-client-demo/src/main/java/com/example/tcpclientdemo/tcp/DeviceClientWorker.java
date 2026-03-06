package com.example.tcpclientdemo.tcp;

import com.example.tcpclientdemo.config.DeviceClientProperties;
import com.example.tcpclientdemo.model.DeviceStatus;
import com.example.tcpclientdemo.service.DeviceMessageProcessor;
import com.example.tcpclientdemo.service.DeviceRedisService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class DeviceClientWorker implements Runnable {

    private static final Logger log = LoggerFactory.getLogger(DeviceClientWorker.class);

    private final String deviceId;
    private final String host;
    private final int port;
    private final int connectTimeoutMillis;
    private final int reconnectDelaySeconds;
    private final DeviceMessageProcessor messageProcessor;
    private final DeviceRedisService redisService;
    private final LinkedBlockingQueue<String> outboundCommands = new LinkedBlockingQueue<>();

    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicBoolean connected = new AtomicBoolean(false);
    private final AtomicLong lastConnectedAt = new AtomicLong(0L);
    private final AtomicLong lastMessageAt = new AtomicLong(0L);

    private volatile Socket currentSocket;

    public DeviceClientWorker(
            DeviceClientProperties.Device deviceConfig,
            int reconnectDelaySeconds,
            DeviceMessageProcessor messageProcessor,
            DeviceRedisService redisService
    ) {
        this.deviceId = Objects.requireNonNull(deviceConfig.getId(), "device id must not be null");
        this.host = Objects.requireNonNull(deviceConfig.getHost(), "device host must not be null");
        this.port = deviceConfig.getPort();
        this.connectTimeoutMillis = deviceConfig.getConnectTimeoutMillis();
        this.reconnectDelaySeconds = reconnectDelaySeconds;
        this.messageProcessor = messageProcessor;
        this.redisService = redisService;
    }

    @Override
    public void run() {
        while (running.get()) {
            try {
                connectAndLoop();
            } catch (Exception e) {
                log.warn("Device connection failed. deviceId={}, host={}, port={}, error={}",
                        deviceId, host, port, e.getMessage());
            } finally {
                handleDisconnected();
            }

            sleepBeforeReconnect();
        }
    }

    public boolean enqueueCommand(String command) {
        if (!running.get()) {
            return false;
        }
        return outboundCommands.offer(command);
    }

    public void stop() {
        running.set(false);
        Socket socket = this.currentSocket;
        if (socket != null && !socket.isClosed()) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // Ignore close exception in shutdown path.
            }
        }
    }

    public DeviceStatus snapshot() {
        return new DeviceStatus(
                deviceId,
                host,
                port,
                connected.get(),
                lastConnectedAt.get(),
                lastMessageAt.get()
        );
    }

    private void connectAndLoop() throws IOException {
        Socket socket = new Socket();
        this.currentSocket = socket;
        socket.connect(new InetSocketAddress(host, port), connectTimeoutMillis);
        socket.setSoTimeout(1000);
        connected.set(true);
        lastConnectedAt.set(System.currentTimeMillis());
        safeUpdateOnline(true);
        log.info("Connected to device. deviceId={}, host={}, port={}", deviceId, host, port);

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter writer = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {

            while (running.get() && !socket.isClosed()) {
                flushCommands(writer);
                try {
                    String line = reader.readLine();
                    if (line == null) {
                        return;
                    }
                    lastMessageAt.set(System.currentTimeMillis());
                    messageProcessor.process(deviceId, line);
                } catch (SocketTimeoutException ignored) {
                    // Non-blocking wait style loop to also send queued commands.
                }
            }
        }
    }

    private void flushCommands(PrintWriter writer) throws IOException {
        String command;
        while ((command = outboundCommands.poll()) != null) {
            writer.println(command);
            if (writer.checkError()) {
                throw new IOException("Send command failed.");
            }
            log.info("Command sent. deviceId={}, command={}", deviceId, command);
        }
    }

    private void handleDisconnected() {
        connected.set(false);
        safeUpdateOnline(false);
        Socket socket = this.currentSocket;
        if (socket != null && !socket.isClosed()) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // Ignore close exception.
            }
        }
    }

    private void sleepBeforeReconnect() {
        if (!running.get()) {
            return;
        }
        try {
            TimeUnit.SECONDS.sleep(reconnectDelaySeconds);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            running.set(false);
        }
    }

    private void safeUpdateOnline(boolean online) {
        try {
            redisService.updateDeviceOnline(deviceId, online);
        } catch (Exception e) {
            log.warn("Update online status failed. deviceId={}, online={}, error={}",
                    deviceId, online, e.getMessage());
        }
    }
}
