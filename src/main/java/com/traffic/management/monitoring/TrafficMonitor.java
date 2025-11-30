package com.traffic.management.monitoring;

import com.traffic.management.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

/**
 * Monitors traffic conditions and generates performance reports
 */
public class TrafficMonitor {
    private static final Logger logger = LoggerFactory.getLogger(TrafficMonitor.class);
    
    private final ScheduledExecutorService scheduler;
    private final Map<String, PerformanceMetrics> intersectionMetrics;
    private final List<TrafficEvent> eventLog;
    
    private volatile boolean isRunning;
    private ScheduledFuture<?> monitoringTask;
    private int monitoringIntervalSeconds = 30;
    private int maxEventLogSize = 1000;
    
    public TrafficMonitor() {
        this.scheduler = Executors.newScheduledThreadPool(2);
        this.intersectionMetrics = new ConcurrentHashMap<>();
        this.eventLog = Collections.synchronizedList(new ArrayList<>());
        this.isRunning = false;
    }
    
    /**
     * Start monitoring intersections
     */
    public void startMonitoring(List<Intersection> intersections) {
        if (isRunning) {
            logger.warn("Traffic monitoring is already running");
            return;
        }
        
        isRunning = true;
        
        // Initialize metrics for all intersections
        for (Intersection intersection : intersections) {
            intersectionMetrics.put(intersection.getId(), new PerformanceMetrics(intersection.getId()));
        }
        
        // Start periodic monitoring
        monitoringTask = scheduler.scheduleAtFixedRate(
            () -> performMonitoringCycle(intersections),
            0,
            monitoringIntervalSeconds,
            TimeUnit.SECONDS
        );
        
        logger.info("Started traffic monitoring for {} intersections", intersections.size());
    }
    
    /**
     * Stop monitoring
     */
    public void stopMonitoring() {
        if (!isRunning) {
            return;
        }
        
        isRunning = false;
        
        if (monitoringTask != null) {
            monitoringTask.cancel(false);
            monitoringTask = null;
        }
        
        logger.info("Stopped traffic monitoring");
    }
    
    /**
     * Shutdown the monitor
     */
    public void shutdown() {
        stopMonitoring();
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
    
    /**
     * Log a traffic event
     */
    public void logEvent(TrafficEvent event) {
        eventLog.add(event);
        
        // Keep event log size manageable
        if (eventLog.size() > maxEventLogSize) {
            eventLog.remove(0);
        }
        
        logger.debug("Logged traffic event: {}", event);
    }
    
    /**
     * Get performance metrics for an intersection
     */
    public PerformanceMetrics getMetrics(String intersectionId) {
        return intersectionMetrics.get(intersectionId);
    }
    
    /**
     * Get system-wide performance summary
     */
    public SystemPerformanceSummary getSystemSummary() {
        if (intersectionMetrics.isEmpty()) {
            return new SystemPerformanceSummary();
        }
        
        double totalEfficiency = intersectionMetrics.values().stream()
                .mapToDouble(PerformanceMetrics::getEfficiencyScore)
                .average()
                .orElse(0.0);
        
        double avgWaitTime = intersectionMetrics.values().stream()
                .mapToDouble(PerformanceMetrics::getAverageWaitTime)
                .average()
                .orElse(0.0);
        
        int totalVehiclesProcessed = intersectionMetrics.values().stream()
                .mapToInt(PerformanceMetrics::getTotalVehiclesProcessed)
                .sum();
        
        int totalEmergencyVehicles = intersectionMetrics.values().stream()
                .mapToInt(PerformanceMetrics::getEmergencyVehiclesHandled)
                .sum();
        
        return new SystemPerformanceSummary(
            intersectionMetrics.size(),
            totalEfficiency,
            avgWaitTime,
            totalVehiclesProcessed,
            totalEmergencyVehicles,
            eventLog.size()
        );
    }
    
    /**
     * Generate performance report
     */
    public TrafficPerformanceReport generateReport(LocalDateTime startTime, LocalDateTime endTime) {
        List<TrafficEvent> periodEvents = eventLog.stream()
                .filter(event -> !event.getTimestamp().isBefore(startTime) && 
                               !event.getTimestamp().isAfter(endTime))
                .toList();
        
        Map<String, PerformanceMetrics> periodMetrics = new HashMap<>(intersectionMetrics);
        
        return new TrafficPerformanceReport(
            startTime,
            endTime,
            periodMetrics,
            periodEvents,
            getSystemSummary()
        );
    }
    
    /**
     * Get recent traffic events
     */
    public List<TrafficEvent> getRecentEvents(int maxCount) {
        synchronized (eventLog) {
            int size = eventLog.size();
            int startIndex = Math.max(0, size - maxCount);
            return new ArrayList<>(eventLog.subList(startIndex, size));
        }
    }
    
    /**
     * Perform a monitoring cycle
     */
    private void performMonitoringCycle(List<Intersection> intersections) {
        try {
            for (Intersection intersection : intersections) {
                updateIntersectionMetrics(intersection);
            }
        } catch (Exception e) {
            logger.error("Error during monitoring cycle: {}", e.getMessage());
        }
    }
    
    /**
     * Update metrics for a single intersection
     */
    private void updateIntersectionMetrics(Intersection intersection) {
        PerformanceMetrics metrics = intersectionMetrics.get(intersection.getId());
        if (metrics == null) {
            metrics = new PerformanceMetrics(intersection.getId());
            intersectionMetrics.put(intersection.getId(), metrics);
        }
        
        // Update metrics
        metrics.updateFromIntersection(intersection);
        
        // Check for events to log
        checkForTrafficEvents(intersection, metrics);
    }
    
    /**
     * Check for traffic events worth logging
     */
    private void checkForTrafficEvents(Intersection intersection, PerformanceMetrics metrics) {
        // High congestion event
        if (intersection.getCongestionLevel() == Sensor.CongestionLevel.HIGH &&
            metrics.getLastCongestionLevel() != Sensor.CongestionLevel.HIGH) {
            logEvent(new TrafficEvent(
                TrafficEvent.EventType.HIGH_CONGESTION,
                intersection.getId(),
                "High congestion detected",
                LocalDateTime.now()
            ));
        }
        
        // Emergency vehicle event
        if (intersection.hasEmergencyVehicles()) {
            logEvent(new TrafficEvent(
                TrafficEvent.EventType.EMERGENCY_VEHICLE,
                intersection.getId(),
                "Emergency vehicle detected",
                LocalDateTime.now()
            ));
        }
        
        // Long wait time event
        double avgWaitTime = intersection.getAverageWaitingTime();
        if (avgWaitTime > 180) { // 3 minutes
            logEvent(new TrafficEvent(
                TrafficEvent.EventType.LONG_WAIT_TIME,
                intersection.getId(),
                String.format("Long average wait time: %.1f seconds", avgWaitTime),
                LocalDateTime.now()
            ));
        }
    }
    
    // Getters and setters
    public boolean isRunning() { return isRunning; }
    
    public void setMonitoringIntervalSeconds(int seconds) {
        this.monitoringIntervalSeconds = Math.max(10, Math.min(300, seconds));
    }
    
    public void setMaxEventLogSize(int size) {
        this.maxEventLogSize = Math.max(100, size);
    }
    
    /**
     * Performance metrics for a single intersection
     */
    public static class PerformanceMetrics {
        private final String intersectionId;
        private double averageWaitTime;
        private double efficiencyScore;
        private int totalVehiclesProcessed;
        private int emergencyVehiclesHandled;
        private Sensor.CongestionLevel lastCongestionLevel;
        private LocalDateTime lastUpdated;
        
        public PerformanceMetrics(String intersectionId) {
            this.intersectionId = intersectionId;
            this.lastCongestionLevel = Sensor.CongestionLevel.FREE_FLOW;
            this.lastUpdated = LocalDateTime.now();
        }
        
        public void updateFromIntersection(Intersection intersection) {
            this.averageWaitTime = intersection.getAverageWaitingTime();
            this.lastCongestionLevel = intersection.getCongestionLevel();
            this.lastUpdated = LocalDateTime.now();
            
            // Calculate efficiency score (higher is better)
            if (averageWaitTime == 0) {
                this.efficiencyScore = 1.0;
            } else {
                // Efficiency decreases with wait time
                this.efficiencyScore = Math.max(0.0, 1.0 - (averageWaitTime / 300.0)); // 5 minutes max
            }
            
            // Count emergency vehicles
            this.emergencyVehiclesHandled += intersection.getEmergencyVehicles().size();
        }
        
        // Getters
        public String getIntersectionId() { return intersectionId; }
        public double getAverageWaitTime() { return averageWaitTime; }
        public double getEfficiencyScore() { return efficiencyScore; }
        public int getTotalVehiclesProcessed() { return totalVehiclesProcessed; }
        public int getEmergencyVehiclesHandled() { return emergencyVehiclesHandled; }
        public Sensor.CongestionLevel getLastCongestionLevel() { return lastCongestionLevel; }
        public LocalDateTime getLastUpdated() { return lastUpdated; }
        
        @Override
        public String toString() {
            return String.format("Metrics{id='%s', wait=%.1fs, efficiency=%.2f, processed=%d}",
                    intersectionId, averageWaitTime, efficiencyScore, totalVehiclesProcessed);
        }
    }
    
    /**
     * System-wide performance summary
     */
    public static class SystemPerformanceSummary {
        private final int totalIntersections;
        private final double systemEfficiency;
        private final double averageWaitTime;
        private final int totalVehiclesProcessed;
        private final int totalEmergencyVehicles;
        private final int totalEvents;
        private final LocalDateTime generatedAt;
        
        public SystemPerformanceSummary() {
            this(0, 0.0, 0.0, 0, 0, 0);
        }
        
        public SystemPerformanceSummary(int totalIntersections, double systemEfficiency, 
                                      double averageWaitTime, int totalVehiclesProcessed,
                                      int totalEmergencyVehicles, int totalEvents) {
            this.totalIntersections = totalIntersections;
            this.systemEfficiency = systemEfficiency;
            this.averageWaitTime = averageWaitTime;
            this.totalVehiclesProcessed = totalVehiclesProcessed;
            this.totalEmergencyVehicles = totalEmergencyVehicles;
            this.totalEvents = totalEvents;
            this.generatedAt = LocalDateTime.now();
        }
        
        // Getters
        public int getTotalIntersections() { return totalIntersections; }
        public double getSystemEfficiency() { return systemEfficiency; }
        public double getAverageWaitTime() { return averageWaitTime; }
        public int getTotalVehiclesProcessed() { return totalVehiclesProcessed; }
        public int getTotalEmergencyVehicles() { return totalEmergencyVehicles; }
        public int getTotalEvents() { return totalEvents; }
        public LocalDateTime getGeneratedAt() { return generatedAt; }
        
        @Override
        public String toString() {
            return String.format("SystemSummary{intersections=%d, efficiency=%.2f, avgWait=%.1fs, processed=%d}",
                    totalIntersections, systemEfficiency, averageWaitTime, totalVehiclesProcessed);
        }
    }
    
    /**
     * Traffic event for logging significant occurrences
     */
    public static class TrafficEvent {
        private final EventType type;
        private final String intersectionId;
        private final String description;
        private final LocalDateTime timestamp;
        
        public TrafficEvent(EventType type, String intersectionId, String description, LocalDateTime timestamp) {
            this.type = type;
            this.intersectionId = intersectionId;
            this.description = description;
            this.timestamp = timestamp;
        }
        
        public enum EventType {
            HIGH_CONGESTION,
            EMERGENCY_VEHICLE,
            LONG_WAIT_TIME,
            SENSOR_FAILURE,
            SIGNAL_MALFUNCTION,
            SYSTEM_ALERT
        }
        
        // Getters
        public EventType getType() { return type; }
        public String getIntersectionId() { return intersectionId; }
        public String getDescription() { return description; }
        public LocalDateTime getTimestamp() { return timestamp; }
        
        @Override
        public String toString() {
            return String.format("Event{type=%s, intersection='%s', desc='%s', time=%s}",
                    type, intersectionId, description, timestamp);
        }
    }
    
    /**
     * Comprehensive traffic performance report
     */
    public static class TrafficPerformanceReport {
        private final LocalDateTime startTime;
        private final LocalDateTime endTime;
        private final Map<String, PerformanceMetrics> intersectionMetrics;
        private final List<TrafficEvent> events;
        private final SystemPerformanceSummary summary;
        private final LocalDateTime generatedAt;
        
        public TrafficPerformanceReport(LocalDateTime startTime, LocalDateTime endTime,
                                      Map<String, PerformanceMetrics> intersectionMetrics,
                                      List<TrafficEvent> events, SystemPerformanceSummary summary) {
            this.startTime = startTime;
            this.endTime = endTime;
            this.intersectionMetrics = new HashMap<>(intersectionMetrics);
            this.events = new ArrayList<>(events);
            this.summary = summary;
            this.generatedAt = LocalDateTime.now();
        }
        
        // Getters
        public LocalDateTime getStartTime() { return startTime; }
        public LocalDateTime getEndTime() { return endTime; }
        public Map<String, PerformanceMetrics> getIntersectionMetrics() { return intersectionMetrics; }
        public List<TrafficEvent> getEvents() { return events; }
        public SystemPerformanceSummary getSummary() { return summary; }
        public LocalDateTime getGeneratedAt() { return generatedAt; }
        
        @Override
        public String toString() {
            return String.format("TrafficReport{period=%s to %s, intersections=%d, events=%d}",
                    startTime, endTime, intersectionMetrics.size(), events.size());
        }
    }
}
