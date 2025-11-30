package com.traffic.management.ai;

import com.traffic.management.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Adaptive traffic optimization algorithm that adjusts signal timing based on real-time data
 */
public class AdaptiveTrafficOptimizer implements TrafficOptimizationAlgorithm {
    private static final Logger logger = LoggerFactory.getLogger(AdaptiveTrafficOptimizer.class);
    
    // Algorithm parameters
    private static final double QUEUE_WEIGHT = 0.4;
    private static final double WAIT_TIME_WEIGHT = 0.3;
    private static final double CONGESTION_WEIGHT = 0.2;
    private static final double EMERGENCY_WEIGHT = 0.1;
    
    private static final int MIN_GREEN_TIME = 10;
    private static final int MAX_GREEN_TIME = 120;
    private static final int BASE_GREEN_TIME = 30;
    
    private static final double EMERGENCY_PRIORITY_MULTIPLIER = 10.0;
    private static final int EMERGENCY_GREEN_TIME = 60;
    
    @Override
    public Map<Direction, Integer> calculateOptimalTiming(Intersection intersection) {
        Map<Direction, Integer> timings = new HashMap<>();
        
        for (Direction direction : Direction.values()) {
            int optimalTime = calculateOptimalTimeForDirection(intersection, direction);
            timings.put(direction, optimalTime);
        }
        
        logger.debug("Calculated optimal timings for intersection {}: {}", 
                    intersection.getId(), timings);
        
        return timings;
    }
    
    @Override
    public Direction getNextGreenDirection(Intersection intersection) {
        // Check for emergency vehicles first
        if (shouldActivateEmergencyProtocol(intersection)) {
            return getEmergencyDirection(intersection);
        }
        
        // Calculate priority scores for all directions
        Map<Direction, Double> priorities = new HashMap<>();
        for (Direction direction : Direction.values()) {
            priorities.put(direction, calculatePriorityScore(intersection, direction));
        }
        
        // Find direction with highest priority
        Direction nextDirection = priorities.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(Direction.NORTH);
        
        logger.debug("Next green direction for intersection {}: {} (priority: {})", 
                    intersection.getId(), nextDirection, priorities.get(nextDirection));
        
        return nextDirection;
    }
    
    @Override
    public boolean shouldActivateEmergencyProtocol(Intersection intersection) {
        return intersection.hasEmergencyVehicles();
    }
    
    @Override
    public double calculatePriorityScore(Intersection intersection, Direction direction) {
        double score = 0.0;
        
        // Queue length factor
        int queueLength = intersection.getQueueLength(direction);
        double queueScore = Math.min(queueLength / 20.0, 1.0); // Normalize to 0-1
        score += queueScore * QUEUE_WEIGHT;
        
        // Waiting time factor
        double avgWaitTime = calculateAverageWaitingTime(intersection, direction);
        double waitScore = Math.min(avgWaitTime / 120.0, 1.0); // Normalize to 0-1 (max 2 minutes)
        score += waitScore * WAIT_TIME_WEIGHT;
        
        // Congestion factor (from sensor data)
        double congestionScore = getCongestionScore(intersection, direction);
        score += congestionScore * CONGESTION_WEIGHT;
        
        // Emergency vehicle factor
        double emergencyScore = getEmergencyScore(intersection, direction);
        score += emergencyScore * EMERGENCY_WEIGHT;
        
        // Apply emergency multiplier if needed
        if (hasEmergencyVehicles(intersection, direction)) {
            score *= EMERGENCY_PRIORITY_MULTIPLIER;
        }
        
        return score;
    }
    
    @Override
    public String getAlgorithmName() {
        return "Adaptive Traffic Optimizer";
    }
    
    @Override
    public String getVersion() {
        return "1.0.0";
    }
    
    /**
     * Calculate optimal green time for a specific direction
     */
    private int calculateOptimalTimeForDirection(Intersection intersection, Direction direction) {
        double priorityScore = calculatePriorityScore(intersection, direction);
        
        // Base timing adjustment based on priority
        int adjustedTime = (int) (BASE_GREEN_TIME + (priorityScore * 60));
        
        // Apply constraints
        adjustedTime = Math.max(MIN_GREEN_TIME, Math.min(MAX_GREEN_TIME, adjustedTime));
        
        // Special handling for emergency vehicles
        if (hasEmergencyVehicles(intersection, direction)) {
            adjustedTime = Math.max(adjustedTime, EMERGENCY_GREEN_TIME);
        }
        
        return adjustedTime;
    }
    
    /**
     * Get direction with emergency vehicles
     */
    private Direction getEmergencyDirection(Intersection intersection) {
        for (Direction direction : Direction.values()) {
            if (hasEmergencyVehicles(intersection, direction)) {
                return direction;
            }
        }
        // Fallback to highest priority direction
        return getNextGreenDirection(intersection);
    }
    
    /**
     * Calculate average waiting time for vehicles in a direction
     */
    private double calculateAverageWaitingTime(Intersection intersection, Direction direction) {
        Queue<Vehicle> queue = intersection.getVehicleQueue(direction);
        if (queue == null || queue.isEmpty()) {
            return 0.0;
        }
        
        return queue.stream()
                .mapToLong(Vehicle::getWaitingTime)
                .average()
                .orElse(0.0);
    }
    
    /**
     * Get congestion score from sensor data
     */
    private double getCongestionScore(Intersection intersection, Direction direction) {
        Sensor sensor = intersection.getSensor(direction);
        if (sensor == null) {
            return 0.0;
        }
        
        Optional<Sensor.SensorReading> latestReading = sensor.getLatestReading();
        if (latestReading.isEmpty()) {
            return 0.0;
        }
        
        Sensor.SensorReading reading = latestReading.get();
        Sensor.CongestionLevel congestionLevel = reading.getCongestionLevel();
        
        return switch (congestionLevel) {
            case FREE_FLOW -> 0.1;
            case LOW -> 0.3;
            case MEDIUM -> 0.6;
            case HIGH -> 1.0;
        };
    }
    
    /**
     * Get emergency vehicle score for a direction
     */
    private double getEmergencyScore(Intersection intersection, Direction direction) {
        if (hasEmergencyVehicles(intersection, direction)) {
            return 1.0;
        }
        
        // Check sensor data for emergency vehicles
        Sensor sensor = intersection.getSensor(direction);
        if (sensor != null) {
            Optional<Sensor.SensorReading> latestReading = sensor.getLatestReading();
            if (latestReading.isPresent() && latestReading.get().hasEmergencyVehicles()) {
                return 1.0;
            }
        }
        
        return 0.0;
    }
    
    /**
     * Check if there are emergency vehicles in a direction
     */
    private boolean hasEmergencyVehicles(Intersection intersection, Direction direction) {
        Queue<Vehicle> queue = intersection.getVehicleQueue(direction);
        if (queue == null) {
            return false;
        }
        
        return queue.stream().anyMatch(Vehicle::isEmergencyVehicle);
    }
    
    /**
     * Get traffic flow efficiency score for the intersection
     */
    public double getTrafficFlowEfficiency(Intersection intersection) {
        double totalVehicles = intersection.getTotalVehicleCount();
        double avgWaitTime = intersection.getAverageWaitingTime();
        
        if (totalVehicles == 0) {
            return 1.0; // Perfect efficiency when no traffic
        }
        
        // Efficiency decreases with wait time and increases with throughput
        double waitTimePenalty = Math.max(0, 1.0 - (avgWaitTime / 180.0)); // 3 minutes max
        double throughputScore = Math.min(1.0, 50.0 / totalVehicles); // Optimal around 50 vehicles
        
        return (waitTimePenalty + throughputScore) / 2.0;
    }
    
    /**
     * Predict future traffic load based on historical patterns
     */
    public Map<Direction, Double> predictTrafficLoad(Intersection intersection, int minutesAhead) {
        Map<Direction, Double> predictions = new HashMap<>();
        
        for (Direction direction : Direction.values()) {
            Sensor sensor = intersection.getSensor(direction);
            if (sensor != null) {
                // Simple prediction based on recent trends
                double recentAvg = sensor.getAverageVehicleCount(5);
                double longerAvg = sensor.getAverageVehicleCount(30);
                
                // Apply time-of-day factor
                double timeMultiplier = getTimeBasedMultiplier(minutesAhead);
                
                // Calculate trend
                double trend = (recentAvg - longerAvg) / longerAvg;
                double prediction = recentAvg * (1 + trend * 0.1) * timeMultiplier;
                
                predictions.put(direction, Math.max(0, prediction));
            } else {
                predictions.put(direction, 0.0);
            }
        }
        
        return predictions;
    }
    
    /**
     * Get time-based traffic multiplier for predictions
     */
    private double getTimeBasedMultiplier(int minutesAhead) {
        int futureHour = (java.time.LocalDateTime.now().plusMinutes(minutesAhead)).getHour();
        
        // Rush hour patterns
        if (futureHour >= 7 && futureHour <= 9) {
            return 1.5;
        } else if (futureHour >= 17 && futureHour <= 19) {
            return 1.6;
        } else if (futureHour >= 12 && futureHour <= 13) {
            return 1.2;
        } else if (futureHour >= 22 || futureHour <= 6) {
            return 0.3;
        } else {
            return 1.0;
        }
    }
}
