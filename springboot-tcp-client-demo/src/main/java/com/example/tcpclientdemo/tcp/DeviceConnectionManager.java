package com.example.tcpclientdemo.tcp;

import com.example.tcpclientdemo.config.DeviceClientProperties;
import com.example.tcpclientdemo.model.DeviceStatus;
import com.example.tcpclientdemo.service.DeviceMessageProcessor;
import com.example.tcpclientdemo.service.DeviceRedisService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class DeviceConnectionManager implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(DeviceConnectionManager.class);

    private final DeviceClientProperties properties;
    private final DeviceMessageProcessor messageProcessor;
    private final DeviceRedisService redisService;

    private final Map<String, DeviceClientWorker> workers = new ConcurrentHashMap<>();
    private final ExecutorService workerExecutor = Executors.newCachedThreadPool();
    private volatile boolean running = false;

    public DeviceConnectionManager(
            DeviceClientProperties properties,
            DeviceMessageProcessor messageProcessor,
            DeviceRedisService redisService
    ) {
        this.properties = properties;
        this.messageProcessor = messageProcessor;
        this.redisService = redisService;
    }

    @Override
    public void start() {
        if (running) {
            return;
        }
        validateConfig();

        int reconnectDelaySeconds = properties.getClient().getReconnectDelaySeconds();
        for (DeviceClientProperties.Device device : properties.getClient().getDevices()) {
            DeviceClientWorker worker = new DeviceClientWorker(
                    device,
                    reconnectDelaySeconds,
                    messageProcessor,
                    redisService
            );
            workers.put(device.getId(), worker);
            workerExecutor.submit(worker);
        }

        running = true;
        log.info("Device connection manager started. deviceCount={}", workers.size());
    }

    @Override
    public void stop() {
        running = false;
        workers.values().forEach(DeviceClientWorker::stop);
        workerExecutor.shutdownNow();
        log.info("Device connection manager stopped.");
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isAutoStartup() {
        return true;
    }

    @Override
    public void stop(Runnable callback) {
        stop();
        callback.run();
    }

    public Collection<DeviceStatus> allStatus() {
        Collection<DeviceStatus> result = new ArrayList<>();
        workers.values().forEach(worker -> result.add(worker.snapshot()));
        return result;
    }

    public boolean sendCommand(String deviceId, String command) {
        DeviceClientWorker worker = workers.get(deviceId);
        if (worker == null) {
            return false;
        }
        return worker.enqueueCommand(command);
    }

    private void validateConfig() {
        if (properties.getClient().getDevices().isEmpty()) {
            throw new IllegalArgumentException("iot.client.devices must not be empty");
        }

        Set<String> idSet = ConcurrentHashMap.newKeySet();
        for (DeviceClientProperties.Device device : properties.getClient().getDevices()) {
            if (!idSet.add(device.getId())) {
                throw new IllegalArgumentException("duplicated device id: " + device.getId());
            }
            if (device.getPort() <= 0) {
                throw new IllegalArgumentException("invalid device port: " + device.getPort());
            }
        }
    }
}
