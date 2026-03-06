package com.example.tcpclientdemo;

import com.example.tcpclientdemo.config.DeviceClientProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(DeviceClientProperties.class)
public class TcpClientDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(TcpClientDemoApplication.class, args);
    }
}
