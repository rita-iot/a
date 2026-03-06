package com.example.tcpclientdemo.mock;

import com.example.tcpclientdemo.config.DeviceClientProperties;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@Component
public class MockTcpDeviceServerRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(MockTcpDeviceServerRunner.class);
    private final Random random = new Random();

    private final DeviceClientProperties properties;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final List<ServerSocket> serverSockets = new ArrayList<>();

    public MockTcpDeviceServerRunner(DeviceClientProperties properties) {
        this.properties = properties;
    }

    @Override
    public void run(String... args) {
        if (!properties.getMock().isEnabled()) {
            return;
        }

        for (Integer port : properties.getMock().getPorts()) {
            executor.submit(() -> runServer(port));
        }
        log.info("Mock TCP device server started. ports={}", properties.getMock().getPorts());
    }

    @PreDestroy
    public void shutdown() {
        for (ServerSocket serverSocket : serverSockets) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
                // Ignore close exception in shutdown path.
            }
        }
        executor.shutdownNow();
    }

    private void runServer(int port) {
        try (ServerSocket server = new ServerSocket(port)) {
            synchronized (serverSockets) {
                serverSockets.add(server);
            }

            while (!Thread.currentThread().isInterrupted()) {
                Socket socket = server.accept();
                executor.submit(() -> serveClient(port, socket));
            }
        } catch (IOException e) {
            log.warn("Mock server exit. port={}, error={}", port, e.getMessage());
        }
    }

    private void serveClient(int port, Socket socket) {
        try (socket;
             BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter writer = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {

            int seq = 0;
            while (!socket.isClosed()) {
                if (reader.ready()) {
                    String cmd = reader.readLine();
                    if (cmd == null) {
                        return;
                    }
                    writer.println("ack=" + cmd + ";ts=" + Instant.now());
                }

                String message = "temp=" + (20 + random.nextInt(50))
                        + ";hum=" + (30 + random.nextInt(40))
                        + ";seq=" + seq++
                        + ";port=" + port;
                writer.println(message);
                TimeUnit.SECONDS.sleep(2);
            }
        } catch (Exception e) {
            log.info("Mock client disconnected. port={}, error={}", port, e.getMessage());
        }
    }
}
