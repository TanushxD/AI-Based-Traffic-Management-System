package com.traffic.management;

import com.traffic.management.ai.AdaptiveTrafficOptimizer;
import com.traffic.management.ai.TrafficOptimizationAlgorithm;
import com.traffic.management.controller.TrafficSignalController;
import com.traffic.management.model.*;
import com.traffic.management.monitoring.TrafficMonitor;
import com.traffic.management.simulation.SensorDataSimulator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Main coordinator for the AI-based traffic management system
 */
public class TrafficManagementSystem {
    private static final Logger logger = LoggerFactory.getLogger(TrafficManagementSystem.class);
    
    private final Map<String, Intersection> intersections;
    private final TrafficOptimizationAlgorithm optimizationAlgorithm;
    private final TrafficSignalController signalController;
    private final SensorDataSimulator sensorSimulator;
    private final TrafficMonitor trafficMonitor;
    private final ScheduledExecutorService scheduler;
    
    private volatile boolean isRunning;
    private String systemName;
    private String version;
    
    public TrafficManagementSystem(String systemName) {
        this.systemName = systemName;
        this.version = "1.0.0";
        this.intersections = new ConcurrentHashMap<>();
        this.optimizationAlgorithm = new AdaptiveTrafficOptimizer();
        this.signalController = new TrafficSignalController(optimizationAlgorithm);
        this.sensorSimulator = new SensorDataSimulator();
        this.trafficMonitor = new TrafficMonitor();
        this.scheduler = Executors.newScheduledThreadPool(5);
        this.isRunning = false;
        
        logger.info("Initialized Traffic Management System: {}", systemName);
    }
    
    /**
     * Add an intersection to the system
     */
    public void addIntersection(Intersection intersection) {
        intersections.put(intersection.getId(), intersection);
        logger.info("Added intersection: {} ({})", intersection.getId(), intersection.getName());
    }
    
    /**
     * Remove an intersection from the system
     */
    public void removeIntersection(String intersectionId) {
        Intersection removed = intersections.remove(intersectionId);
        if (removed != null) {
            // Stop controlling and monitoring this intersection
            if (isRunning) {
                signalController.stopControlling(intersectionId);
                stopSensorSimulation(intersectionId);
            }
            logger.info("Removed intersection: {}", intersectionId);
        }
    }
    
    /**
     * Create a fully configured intersection with traffic lights and sensors
     */
    public Intersection createIntersection(String id, String name, double latitude, double longitude) {
        Intersection intersection = new Intersection(id, name, latitude, longitude);
        
        // Add traffic lights for all directions
        for (Direction direction : Direction.values()) {
            TrafficLight light = new TrafficLight(id + "_" + direction.name() + "_LIGHT", direction);
            intersection.addTrafficLight(light);
        }
        
        // Add sensors for all directions
        for (Direction direction : Direction.values()) {
            Sensor sensor = new Sensor(id + "_" + direction.name() + "_SENSOR", direction, Sensor.SensorType.CAMERA);
            intersection.addSensor(sensor);
        }
        
        addIntersection(intersection);
        return intersection;
    }
    
    /**
     * Start the traffic management system
     */
    public void start() {
        if (isRunning) {
            logger.warn("Traffic Management System is already running");
            return;
        }
        
        isRunning = true;
        
        // Start signal control for all intersections
        List<Intersection> intersectionList = new ArrayList<>(intersections.values());
        signalController.startControllingAll(intersectionList);
        
        // Start sensor simulations
        startAllSensorSimulations();
        
        // Start monitoring
        trafficMonitor.startMonitoring(intersectionList);
        
        // Start periodic system maintenance tasks
        startMaintenanceTasks();
        
        logger.info("Traffic Management System '{}' started successfully with {} intersections", 
                   systemName, intersections.size());
    }
    
    /**
     * Stop the traffic management system
     */
    public void stop() {
        if (!isRunning) {
            logger.warn("Traffic Management System is not running");
            return;
        }
        
        isRunning = false;
        
        // Stop all components
        signalController.stopAll();
        sensorSimulator.stopAllSimulations();
        trafficMonitor.stopMonitoring();
        
        logger.info("Traffic Management System '{}' stopped", systemName);
    }
    
    /**
     * Shutdown the system and release resources
     */
    public void shutdown() {
        stop();
        
        // Shutdown all components
        signalController.shutdown();
        sensorSimulator.shutdown();
        trafficMonitor.shutdown();
        
        // Shutdown scheduler
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
        
        logger.info("Traffic Management System '{}' shut down completely", systemName);
    }
    
    /**
     * Handle emergency vehicle detected at intersection
     */
    public void handleEmergencyVehicle(String intersectionId, Direction direction, Vehicle emergencyVehicle) {
        Intersection intersection = intersections.get(intersectionId);
        if (intersection != null) {
            // Add emergency vehicle to queue
            intersection.addVehicleToQueue(direction, emergencyVehicle);
            
            // Force emergency override
            signalController.handleEmergencyOverride(intersection, direction);
            
            logger.warn("Emergency vehicle {} detected at intersection {} direction {}", 
                       emergencyVehicle.getId(), intersectionId, direction);
        }
    }
    
    /**
     * Add vehicle to intersection queue
     */
    public void addVehicleToIntersection(String intersectionId, Direction direction, Vehicle vehicle) {
        Intersection intersection = intersections.get(intersectionId);
        if (intersection != null) {
            intersection.addVehicleToQueue(direction, vehicle);
            
            // Check if it's an emergency vehicle
            if (vehicle.isEmergencyVehicle()) {
                handleEmergencyVehicle(intersectionId, direction, vehicle);
            }
        }
    }
    
    /**
     * Process vehicle through intersection (remove from queue)
     */
    public void processVehicleThroughIntersection(String intersectionId, Direction direction) {
        Intersection intersection = intersections.get(intersectionId);
        if (intersection != null) {
            Vehicle processed = intersection.removeVehicleFromQueue(direction);
            if (processed != null) {
                logger.debug("Vehicle {} processed through intersection {} from direction {}", 
                           processed.getId(), intersectionId, direction);
            }
        }
    }
    
    /**
     * Get system status
     */
    public SystemStatus getSystemStatus() {
        return new SystemStatus(
            systemName,
            version,
            isRunning,
            intersections.size(),
            signalController.getControlledIntersectionCount(),
            sensorSimulator.getActiveSensorCount(),
            trafficMonitor.isRunning()
        );
    }
    
    /**
     * Get intersection by ID
     */
    public Intersection getIntersection(String intersectionId) {
        return intersections.get(intersectionId);
    }
    
    /**
     * Get all intersections
     */
    public Collection<Intersection> getAllIntersections() {
        return new ArrayList<>(intersections.values());
    }
    
    /**
     * Get traffic performance metrics
     */
    public Map<String, Object> getPerformanceMetrics() {
        Map<String, Object> metrics = new HashMap<>();
        
        // System-wide metrics
        int totalVehicles = intersections.values().stream()
                .mapToInt(Intersection::getTotalVehicleCount)
                .sum();
        
        double avgWaitTime = intersections.values().stream()
                .mapToDouble(Intersection::getAverageWaitingTime)
                .average()
                .orElse(0.0);
        
        long emergencyVehicles = intersections.values().stream()
                .mapToLong(i -> i.getEmergencyVehicles().size())
                .sum();
        
        metrics.put("totalVehiclesInSystem", totalVehicles);
        metrics.put("averageWaitTime", avgWaitTime);
        metrics.put("emergencyVehiclesInSystem", emergencyVehicles);
        metrics.put("activeIntersections", intersections.size());
        metrics.put("systemEfficiency", calculateSystemEfficiency());
        
        // Per-intersection metrics
        Map<String, Object> intersectionMetrics = new HashMap<>();
        for (Intersection intersection : intersections.values()) {
            Map<String, Object> iMetrics = new HashMap<>();
            iMetrics.put("vehicleCount", intersection.getTotalVehicleCount());
            iMetrics.put("avgWaitTime", intersection.getAverageWaitingTime());
            iMetrics.put("congestionLevel", intersection.getCongestionLevel().getDisplayName());
            iMetrics.put("hasEmergencyVehicles", intersection.hasEmergencyVehicles());
            intersectionMetrics.put(intersection.getId(), iMetrics);
        }
        metrics.put("intersections", intersectionMetrics);
        
        return metrics;
    }
    
    /**
     * Start sensor simulations for all intersections
     */
    private void startAllSensorSimulations() {
        for (Intersection intersection : intersections.values()) {
            for (Sensor sensor : intersection.getAllSensors().values()) {
                sensorSimulator.startSimulation(sensor, 
                    new SensorDataSimulator.SimulationParameters()
                        .setUpdateIntervalSeconds(5)
                        .setEmergencyVehiclesPossible(true));
            }
        }
    }
    
    /**
     * Stop sensor simulation for specific intersection
     */
    private void stopSensorSimulation(String intersectionId) {
        Intersection intersection = intersections.get(intersectionId);
        if (intersection != null) {
            for (Sensor sensor : intersection.getAllSensors().values()) {
                sensorSimulator.stopSimulation(sensor.getId());
            }
        }
    }
    
    /**
     * Start periodic maintenance tasks
     */
    private void startMaintenanceTasks() {
        // Periodic system health check
        scheduler.scheduleAtFixedRate(
            this::performSystemHealthCheck,
            60, // Initial delay
            300, // Every 5 minutes
            TimeUnit.SECONDS
        );
        
        // Periodic performance optimization
        scheduler.scheduleAtFixedRate(
            this::optimizeSystemPerformance,
            120, // Initial delay
            600, // Every 10 minutes
            TimeUnit.SECONDS
        );
    }
    
    /**
     * Perform system health check
     */
    private void performSystemHealthCheck() {
        try {
            logger.debug("Performing system health check");
            
            int healthyIntersections = 0;
            int unhealthyIntersections = 0;
            
            for (Intersection intersection : intersections.values()) {
                boolean isHealthy = intersection.areAllLightsOperational() && 
                                  intersection.areAllSensorsOperational();
                
                if (isHealthy) {
                    healthyIntersections++;
                } else {
                    unhealthyIntersections++;
                    logger.warn("Intersection {} health issues detected", intersection.getId());
                }
            }
            
            logger.debug("Health check complete: {} healthy, {} unhealthy intersections", 
                        healthyIntersections, unhealthyIntersections);
            
        } catch (Exception e) {
            logger.error("Error during system health check: {}", e.getMessage());
        }
    }
    
    /**
     * Optimize system performance
     */
    private void optimizeSystemPerformance() {
        try {
            logger.debug("Optimizing system performance");
            
            // Could implement advanced optimization strategies here
            // For now, just log current performance metrics
            Map<String, Object> metrics = getPerformanceMetrics();
            logger.debug("Current system performance: {}", metrics);
            
        } catch (Exception e) {
            logger.error("Error during performance optimization: {}", e.getMessage());
        }
    }
    
    /**
     * Calculate overall system efficiency
     */
    private double calculateSystemEfficiency() {
        if (intersections.isEmpty()) {
            return 1.0;
        }
        
        double totalEfficiency = 0.0;
        int count = 0;
        
        for (Intersection intersection : intersections.values()) {
            if (optimizationAlgorithm instanceof AdaptiveTrafficOptimizer) {
                AdaptiveTrafficOptimizer optimizer = (AdaptiveTrafficOptimizer) optimizationAlgorithm;
                totalEfficiency += optimizer.getTrafficFlowEfficiency(intersection);
                count++;
            }
        }
        
        return count > 0 ? totalEfficiency / count : 1.0;
    }
    
    // Getters
    public String getSystemName() { return systemName; }
    public String getVersion() { return version; }
    public boolean isRunning() { return isRunning; }
    public TrafficOptimizationAlgorithm getOptimizationAlgorithm() { return optimizationAlgorithm; }
    public TrafficSignalController getSignalController() { return signalController; }
    public SensorDataSimulator getSensorSimulator() { return sensorSimulator; }
    public TrafficMonitor getTrafficMonitor() { return trafficMonitor; }
    
    /**
     * System status data class
     */
    public static class SystemStatus {
        private final String systemName;
        private final String version;
        private final boolean running;
        private final int totalIntersections;
        private final int controlledIntersections;
        private final int activeSensors;
        private final boolean monitoringActive;
        
        public SystemStatus(String systemName, String version, boolean running, 
                          int totalIntersections, int controlledIntersections, 
                          int activeSensors, boolean monitoringActive) {
            this.systemName = systemName;
            this.version = version;
            this.running = running;
            this.totalIntersections = totalIntersections;
            this.controlledIntersections = controlledIntersections;
            this.activeSensors = activeSensors;
            this.monitoringActive = monitoringActive;
        }
        
        // Getters
        public String getSystemName() { return systemName; }
        public String getVersion() { return version; }
        public boolean isRunning() { return running; }
        public int getTotalIntersections() { return totalIntersections; }
        public int getControlledIntersections() { return controlledIntersections; }
        public int getActiveSensors() { return activeSensors; }
        public boolean isMonitoringActive() { return monitoringActive; }
        
        @Override
        public String toString() {
            return String.format("SystemStatus{name='%s', version='%s', running=%s, intersections=%d/%d, sensors=%d, monitoring=%s}",
                    systemName, version, running, controlledIntersections, totalIntersections, activeSensors, monitoringActive);
        }
    }
}
