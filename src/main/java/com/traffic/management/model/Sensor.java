package com.traffic.management.model;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Represents a sensor that collects traffic data at an intersection
 */
public class Sensor {
    private final String id;
    private final Direction direction;
    private final SensorType type;
    private final Map<LocalDateTime, SensorReading> readings;
    private boolean isActive;
    private LocalDateTime lastReading;
    
    public Sensor(String id, Direction direction, SensorType type) {
        this.id = id;
        this.direction = direction;
        this.type = type;
        this.readings = new TreeMap<>();
        this.isActive = true;
        this.lastReading = LocalDateTime.now();
    }
    
    // Getters and setters
    public String getId() {
        return id;
    }
    
    public Direction getDirection() {
        return direction;
    }
    
    public SensorType getType() {
        return type;
    }
    
    public boolean isActive() {
        return isActive;
    }
    
    public void setActive(boolean active) {
        isActive = active;
    }
    
    public LocalDateTime getLastReading() {
        return lastReading;
    }
    
    /**
     * Add a new sensor reading
     */
    public void addReading(SensorReading reading) {
        readings.put(reading.getTimestamp(), reading);
        lastReading = reading.getTimestamp();
    }
    
    /**
     * Get the most recent reading
     */
    public Optional<SensorReading> getLatestReading() {
        if (readings.isEmpty()) {
            return Optional.empty();
        }
        LocalDateTime latestTime = Collections.max(readings.keySet());
        return Optional.of(readings.get(latestTime));
    }
    
    /**
     * Get readings within a specific time range
     */
    public List<SensorReading> getReadingsInRange(LocalDateTime start, LocalDateTime end) {
        return readings.entrySet().stream()
                .filter(entry -> !entry.getKey().isBefore(start) && !entry.getKey().isAfter(end))
                .map(Map.Entry::getValue)
                .sorted(Comparator.comparing(SensorReading::getTimestamp))
                .toList();
    }
    
    /**
     * Get the average vehicle count over the last N minutes
     */
    public double getAverageVehicleCount(int minutes) {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(minutes);
        List<SensorReading> recentReadings = getReadingsInRange(cutoff, LocalDateTime.now());
        
        return recentReadings.stream()
                .mapToInt(SensorReading::getVehicleCount)
                .average()
                .orElse(0.0);
    }
    
    /**
     * Get the average speed over the last N minutes
     */
    public double getAverageSpeed(int minutes) {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(minutes);
        List<SensorReading> recentReadings = getReadingsInRange(cutoff, LocalDateTime.now());
        
        return recentReadings.stream()
                .mapToDouble(SensorReading::getAverageSpeed)
                .average()
                .orElse(0.0);
    }
    
    /**
     * Check if sensor has been silent (no readings) for too long
     */
    public boolean isSilent(int maxSilenceMinutes) {
        return LocalDateTime.now().isAfter(lastReading.plusMinutes(maxSilenceMinutes));
    }
    
    @Override
    public String toString() {
        return String.format("Sensor{id='%s', direction=%s, type=%s, active=%s, lastReading=%s}", 
                           id, direction, type, isActive, lastReading);
    }
    
    /**
     * Enumeration for different types of sensors
     */
    public enum SensorType {
        INDUCTION_LOOP("Induction Loop"),
        CAMERA("Camera"),
        RADAR("Radar"),
        ULTRASONIC("Ultrasonic"),
        INFRARED("Infrared");
        
        private final String displayName;
        
        SensorType(String displayName) {
            this.displayName = displayName;
        }
        
        public String getDisplayName() {
            return displayName;
        }
    }
    
    /**
     * Represents a single sensor reading
     */
    public static class SensorReading {
        private final LocalDateTime timestamp;
        private final int vehicleCount;
        private final double averageSpeed; // km/h
        private final int queueLength;
        private final double occupancy; // percentage
        private final List<Vehicle.VehicleType> detectedVehicleTypes;
        
        public SensorReading(int vehicleCount, double averageSpeed, int queueLength, double occupancy) {
            this.timestamp = LocalDateTime.now();
            this.vehicleCount = vehicleCount;
            this.averageSpeed = averageSpeed;
            this.queueLength = queueLength;
            this.occupancy = Math.max(0, Math.min(100, occupancy));
            this.detectedVehicleTypes = new ArrayList<>();
        }
        
        public SensorReading(LocalDateTime timestamp, int vehicleCount, double averageSpeed, 
                           int queueLength, double occupancy, List<Vehicle.VehicleType> vehicleTypes) {
            this.timestamp = timestamp;
            this.vehicleCount = vehicleCount;
            this.averageSpeed = averageSpeed;
            this.queueLength = queueLength;
            this.occupancy = Math.max(0, Math.min(100, occupancy));
            this.detectedVehicleTypes = new ArrayList<>(vehicleTypes);
        }
        
        // Getters
        public LocalDateTime getTimestamp() {
            return timestamp;
        }
        
        public int getVehicleCount() {
            return vehicleCount;
        }
        
        public double getAverageSpeed() {
            return averageSpeed;
        }
        
        public int getQueueLength() {
            return queueLength;
        }
        
        public double getOccupancy() {
            return occupancy;
        }
        
        public List<Vehicle.VehicleType> getDetectedVehicleTypes() {
            return new ArrayList<>(detectedVehicleTypes);
        }
        
        /**
         * Check if emergency vehicles were detected
         */
        public boolean hasEmergencyVehicles() {
            return detectedVehicleTypes.stream()
                    .anyMatch(type -> type == Vehicle.VehicleType.AMBULANCE || 
                                    type == Vehicle.VehicleType.FIRE_TRUCK || 
                                    type == Vehicle.VehicleType.POLICE);
        }
        
        /**
         * Calculate congestion level based on speed and occupancy
         */
        public CongestionLevel getCongestionLevel() {
            if (occupancy > 80 || averageSpeed < 10) {
                return CongestionLevel.HIGH;
            } else if (occupancy > 60 || averageSpeed < 25) {
                return CongestionLevel.MEDIUM;
            } else if (occupancy > 30 || averageSpeed < 40) {
                return CongestionLevel.LOW;
            } else {
                return CongestionLevel.FREE_FLOW;
            }
        }
        
        @Override
        public String toString() {
            return String.format("SensorReading{timestamp=%s, vehicles=%d, avgSpeed=%.1f, queue=%d, occupancy=%.1f%%}", 
                               timestamp, vehicleCount, averageSpeed, queueLength, occupancy);
        }
    }
    
    /**
     * Enumeration for congestion levels
     */
    public enum CongestionLevel {
        FREE_FLOW("Free Flow"),
        LOW("Low Congestion"),
        MEDIUM("Medium Congestion"),
        HIGH("High Congestion");
        
        private final String displayName;
        
        CongestionLevel(String displayName) {
            this.displayName = displayName;
        }
        
        public String getDisplayName() {
            return displayName;
        }
    }
}
