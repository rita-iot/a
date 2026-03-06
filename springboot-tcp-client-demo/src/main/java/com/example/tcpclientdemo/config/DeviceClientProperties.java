package com.example.tcpclientdemo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "iot")
public class DeviceClientProperties {

    private final Client client = new Client();
    private final Mock mock = new Mock();

    public Client getClient() {
        return client;
    }

    public Mock getMock() {
        return mock;
    }

    public static class Client {
        private int reconnectDelaySeconds = 5;
        private List<Device> devices = new ArrayList<>();

        public int getReconnectDelaySeconds() {
            return reconnectDelaySeconds;
        }

        public void setReconnectDelaySeconds(int reconnectDelaySeconds) {
            this.reconnectDelaySeconds = reconnectDelaySeconds;
        }

        public List<Device> getDevices() {
            return devices;
        }

        public void setDevices(List<Device> devices) {
            this.devices = devices;
        }
    }

    public static class Device {
        private String id;
        private String host;
        private int port;
        private int connectTimeoutMillis = 3000;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getHost() {
            return host;
        }

        public void setHost(String host) {
            this.host = host;
        }

        public int getPort() {
            return port;
        }

        public void setPort(int port) {
            this.port = port;
        }

        public int getConnectTimeoutMillis() {
            return connectTimeoutMillis;
        }

        public void setConnectTimeoutMillis(int connectTimeoutMillis) {
            this.connectTimeoutMillis = connectTimeoutMillis;
        }
    }

    public static class Mock {
        private boolean enabled = false;
        private List<Integer> ports = List.of(9001, 9002);

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public List<Integer> getPorts() {
            return ports;
        }

        public void setPorts(List<Integer> ports) {
            this.ports = ports;
        }
    }
}
