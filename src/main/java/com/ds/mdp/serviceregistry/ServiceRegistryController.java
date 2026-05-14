package com.ds.mdp.serviceregistry;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST controller demonstrating the Service Registry pattern.
 */
@RestController
@RequestMapping("/api/service-registry")
public class ServiceRegistryController {

    private final ServiceRegistry serviceRegistry;

    public ServiceRegistryController(ServiceRegistry serviceRegistry) {
        this.serviceRegistry = serviceRegistry;
    }

    /**
     * Register a new service instance.
     */
    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, Object> request) {
        String serviceName = (String) request.get("serviceName");
        String host = (String) request.get("host");
        int port = (int) request.get("port");
        String serviceId = serviceName + "-" + UUID.randomUUID().toString().substring(0, 8);

        ServiceInstance instance = new ServiceInstance(serviceId, serviceName, host, port);
        serviceRegistry.register(instance);

        return ResponseEntity.ok(Map.of(
                "serviceId", serviceId,
                "serviceName", serviceName,
                "message", "Service registered successfully"
        ));
    }

    /**
     * Deregister a service instance.
     */
    @DeleteMapping("/deregister/{serviceId}")
    public ResponseEntity<Map<String, String>> deregister(@PathVariable String serviceId) {
        serviceRegistry.deregister(serviceId);
        return ResponseEntity.ok(Map.of("message", "Service deregistered: " + serviceId));
    }

    /**
     * Discover all instances of a service.
     */
    @GetMapping("/discover/{serviceName}")
    public ResponseEntity<Map<String, Object>> discover(@PathVariable String serviceName) {
        List<ServiceInstance> instances = serviceRegistry.discover(serviceName);
        return ResponseEntity.ok(Map.of(
                "serviceName", serviceName,
                "instanceCount", instances.size(),
                "instances", instances
        ));
    }

    /**
     * Discover one instance (load balanced).
     */
    @GetMapping("/discover-one/{serviceName}")
    public ResponseEntity<Map<String, Object>> discoverOne(@PathVariable String serviceName) {
        ServiceInstance instance = serviceRegistry.discoverOne(serviceName);
        if (instance == null) {
            return ResponseEntity.ok(Map.of(
                    "serviceName", serviceName,
                    "message", "No healthy instances available"
            ));
        }
        return ResponseEntity.ok(Map.of(
                "serviceName", serviceName,
                "selectedInstance", Map.of(
                        "serviceId", instance.getServiceId(),
                        "baseUrl", instance.getBaseUrl(),
                        "status", instance.getStatus().name()
                )
        ));
    }

    /**
     * Send heartbeat for a service instance.
     */
    @PostMapping("/heartbeat/{serviceId}")
    public ResponseEntity<Map<String, String>> heartbeat(@PathVariable String serviceId) {
        serviceRegistry.heartbeat(serviceId);
        return ResponseEntity.ok(Map.of("message", "Heartbeat received for: " + serviceId));
    }

    /**
     * Get all registered services.
     */
    @GetMapping("/services")
    public ResponseEntity<Map<String, Object>> getAllServices() {
        return ResponseEntity.ok(Map.of(
                "instances", serviceRegistry.getAllInstances(),
                "statistics", serviceRegistry.getStatistics()
        ));
    }
}
