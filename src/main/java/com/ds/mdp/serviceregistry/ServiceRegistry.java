package com.ds.mdp.serviceregistry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * PATTERN: Service Registry / Service Discovery
 *
 * The Service Registry pattern maintains a database of available service instances
 * and their network locations. Services register themselves on startup and
 * deregister on shutdown.
 *
 * Two approaches:
 * 1. Client-side discovery: Client queries registry and selects an instance
 * 2. Server-side discovery: Load balancer queries registry and routes requests
 *
 * Key Features:
 * - Service registration and deregistration
 * - Health checking via heartbeats
 * - Load balancing across instances
 * - Automatic removal of unhealthy instances
 *
 * In production: Use Netflix Eureka, Consul, or AWS Cloud Map.
 *
 * Usage: Services register on startup; clients discover services by name.
 */
@Component
public class ServiceRegistry {

    private static final Logger log = LoggerFactory.getLogger(ServiceRegistry.class);

    // Registry: serviceId -> ServiceInstance
    private final Map<String, ServiceInstance> registry = new ConcurrentHashMap<>();

    // Round-robin counter for load balancing
    private final Map<String, Integer> roundRobinCounters = new ConcurrentHashMap<>();

    /**
     * Registers a new service instance.
     */
    public void register(ServiceInstance instance) {
        registry.put(instance.getServiceId(), instance);
        log.info("Service Registry: Registered {} ({}:{})",
                instance.getServiceName(), instance.getHost(), instance.getPort());
    }

    /**
     * Deregisters a service instance.
     */
    public void deregister(String serviceId) {
        ServiceInstance removed = registry.remove(serviceId);
        if (removed != null) {
            log.info("Service Registry: Deregistered {} ({})",
                    removed.getServiceName(), removed.getServiceId());
        }
    }

    /**
     * Discovers all instances of a service by name.
     */
    public List<ServiceInstance> discover(String serviceName) {
        return registry.values().stream()
                .filter(instance -> serviceName.equals(instance.getServiceName()))
                .filter(instance -> instance.getStatus() == ServiceInstance.ServiceStatus.UP)
                .collect(Collectors.toList());
    }

    /**
     * Discovers a single instance using round-robin load balancing.
     */
    public ServiceInstance discoverOne(String serviceName) {
        List<ServiceInstance> instances = discover(serviceName);
        if (instances.isEmpty()) {
            log.warn("Service Registry: No instances found for service: {}", serviceName);
            return null;
        }

        int counter = roundRobinCounters.merge(serviceName, 0, (old, v) -> old + 1);
        int index = counter % instances.size();

        ServiceInstance selected = instances.get(index);
        log.debug("Service Registry: Selected instance {} for service {} (round-robin)",
                selected.getServiceId(), serviceName);
        return selected;
    }

    /**
     * Processes a heartbeat from a service instance.
     */
    public void heartbeat(String serviceId) {
        ServiceInstance instance = registry.get(serviceId);
        if (instance != null) {
            instance.setLastHeartbeat(LocalDateTime.now());
            instance.setStatus(ServiceInstance.ServiceStatus.UP);
            log.debug("Service Registry: Heartbeat received from {}", serviceId);
        }
    }

    /**
     * Marks instances as DOWN if no heartbeat received within threshold.
     */
    public void evictUnhealthyInstances(int heartbeatTimeoutSeconds) {
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(heartbeatTimeoutSeconds);

        registry.values().stream()
                .filter(instance -> instance.getLastHeartbeat().isBefore(threshold))
                .forEach(instance -> {
                    instance.setStatus(ServiceInstance.ServiceStatus.DOWN);
                    log.warn("Service Registry: Marking {} as DOWN (no heartbeat)",
                            instance.getServiceId());
                });
    }

    /**
     * Returns all registered instances.
     */
    public List<ServiceInstance> getAllInstances() {
        return List.copyOf(registry.values());
    }

    /**
     * Returns registry statistics.
     */
    public Map<String, Long> getStatistics() {
        return registry.values().stream()
                .collect(Collectors.groupingBy(
                        instance -> instance.getServiceName() + ":" + instance.getStatus(),
                        Collectors.counting()
                ));
    }
}
