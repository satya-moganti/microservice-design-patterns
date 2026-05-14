package com.ds.mdp.serviceregistry;

import java.time.LocalDateTime;

/**
 * Represents a registered service instance in the Service Registry.
 */
public class ServiceInstance {

    private String serviceId;
    private String serviceName;
    private String host;
    private int port;
    private String healthCheckUrl;
    private ServiceStatus status;
    private LocalDateTime registeredAt;
    private LocalDateTime lastHeartbeat;

    public ServiceInstance() {}

    public ServiceInstance(String serviceId, String serviceName, String host, int port) {
        this.serviceId = serviceId;
        this.serviceName = serviceName;
        this.host = host;
        this.port = port;
        this.healthCheckUrl = "http://" + host + ":" + port + "/actuator/health";
        this.status = ServiceStatus.UP;
        this.registeredAt = LocalDateTime.now();
        this.lastHeartbeat = LocalDateTime.now();
    }

    public enum ServiceStatus {
        UP, DOWN, STARTING, OUT_OF_SERVICE
    }

    // Getters and Setters
    public String getServiceId() { return serviceId; }
    public void setServiceId(String serviceId) { this.serviceId = serviceId; }

    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }

    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }

    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }

    public String getHealthCheckUrl() { return healthCheckUrl; }
    public void setHealthCheckUrl(String healthCheckUrl) { this.healthCheckUrl = healthCheckUrl; }

    public ServiceStatus getStatus() { return status; }
    public void setStatus(ServiceStatus status) { this.status = status; }

    public LocalDateTime getRegisteredAt() { return registeredAt; }
    public void setRegisteredAt(LocalDateTime registeredAt) { this.registeredAt = registeredAt; }

    public LocalDateTime getLastHeartbeat() { return lastHeartbeat; }
    public void setLastHeartbeat(LocalDateTime lastHeartbeat) { this.lastHeartbeat = lastHeartbeat; }

    public String getBaseUrl() {
        return "http://" + host + ":" + port;
    }
}
