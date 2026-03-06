# Spring Boot 物联网 TCP 客户端 Demo

这个 Demo 展示了如何用 Spring Boot 实现一个 **TCP Client**，并满足以下能力：

- 同时连接多个 TCP Server 型设备（每个设备一个独立工作线程）
- 持续接收设备消息并执行业务处理
- 将处理后的消息保存到 Redis（最新消息 + 历史消息）
- 提供 HTTP API 查询状态、下发命令、读取 Redis 数据

## 1. 快速启动

### 1.1 启动 Redis（本地没有 Redis 时）

```bash
docker run -d --name redis-demo -p 6379:6379 redis:7
```

### 1.2 启动应用

```bash
cd springboot-tcp-client-demo
mvn spring-boot:run
```

默认配置中已开启 `iot.mock.enabled=true`，应用会同时启动两个模拟设备服务端（9001 / 9002），用于本地联调。

## 2. 关键配置（application.yml）

```yaml
iot:
  client:
    reconnect-delay-seconds: 5
    devices:
      - id: dev-001
        host: 127.0.0.1
        port: 9001
      - id: dev-002
        host: 127.0.0.1
        port: 9002
  mock:
    enabled: true
    ports: [9001, 9002]
```

## 3. API 示例

### 3.1 查看设备连接状态

```bash
curl http://127.0.0.1:8080/api/devices/status
```

### 3.2 给设备下发命令

```bash
curl -X POST http://127.0.0.1:8080/api/devices/dev-001/commands \
  -H "Content-Type: application/json" \
  -d '{"command":"reboot"}'
```

### 3.3 获取最新消息（来自 Redis）

```bash
curl http://127.0.0.1:8080/api/devices/dev-001/latest
```

### 3.4 获取历史消息

```bash
curl "http://127.0.0.1:8080/api/devices/dev-001/history?limit=10"
```

## 4. Demo 结构说明

- `tcp/DeviceConnectionManager`：管理所有设备连接生命周期
- `tcp/DeviceClientWorker`：单设备连接、收发消息、断线重连
- `service/DeviceMessageProcessor`：业务处理（解析 `k=v;k=v` 消息、温度告警示例）
- `service/DeviceRedisService`：Redis 持久化与查询
- `mock/MockTcpDeviceServerRunner`：可选模拟设备服务端
- `controller/DeviceClientController`：HTTP 接口

## 5. 生产改造建议

- 接入设备鉴权和 TLS（SSL）链路
- 设计清晰设备协议（帧头、校验、序列号、ACK）
- 引入消息队列（如 Kafka/RabbitMQ）解耦业务处理
- 做连接与消息指标监控（Micrometer + Prometheus）
- 加入重试退避策略与幂等处理
