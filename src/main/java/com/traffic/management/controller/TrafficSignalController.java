package com.traffic.management.controller;

import com.traffic.management.ai.TrafficOptimizationAlgorithm;
import com.traffic.management.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

/**
 * Controls traffic signals at intersections using AI optimization algorithms
 */
public class TrafficSignalController {
    private static final Logger logger = LoggerFactory.getLogger(TrafficSignalController.class);
    
    private final TrafficOptimizationAlgorithm optimizationAlgorithm;
    private final ScheduledExecutorService scheduler;
    private final Map<String, ScheduledFuture<?>> controlTasks;
    private final Map<String, SignalControlState> controlStates;
    
    private volatile boolean isRunning;
    private int defaultControlCycleSeconds = 5;
    
    public TrafficSignalController(TrafficOptimizationAlgorithm optimizationAlgorithm) {
        this.optimizationAlgorithm = optimizationAlgorithm;
        this.scheduler = Executors.newScheduledThreadPool(20);
        this.controlTasks = new ConcurrentHashMap<>();
        this.controlStates = new ConcurrentHashMap<>();
        this.isRunning = false;
    }
    
    /**
     * Start controlling signals for an intersection
     */
    public void startControlling(Intersection intersection) {
        String intersectionId = intersection.getId();
        
        if (controlTasks.containsKey(intersectionId)) {
            logger.warn("Already controlling intersection: {}", intersectionId);
            return;
        }
        
        // Initialize control state
        SignalControlState state = new SignalControlState(intersection);
        controlStates.put(intersectionId, state);
        
        // Schedule control task
        ScheduledFuture<?> task = scheduler.scheduleAtFixedRate(
            () -> controlIntersection(intersection, state),
            0,
            defaultControlCycleSeconds,
            TimeUnit.SECONDS
        );
        
        controlTasks.put(intersectionId, task);
        logger.info("Started controlling intersection: {} with algorithm: {}", 
                   intersectionId, optimizationAlgorithm.getAlgorithmName());
    }
    
    /**
     * Stop controlling signals for an intersection
     */
    public void stopControlling(String intersectionId) {
        ScheduledFuture<?> task = controlTasks.remove(intersectionId);
        if (task != null) {
            task.cancel(false);
            controlStates.remove(intersectionId);
            logger.info("Stopped controlling intersection: {}", intersectionId);
        }
    }
    
    /**
     * Start controlling all provided intersections
     */
    public void startControllingAll(List<Intersection> intersections) {
        isRunning = true;
        for (Intersection intersection : intersections) {
            startControlling(intersection);
        }
    }
    
    /**
     * Stop all signal control
     */
    public void stopAll() {
        isRunning = false;
        controlTasks.forEach((id, task) -> task.cancel(false));
        controlTasks.clear();
        controlStates.clear();
        logger.info("Stopped all signal control");
    }
    
    /**
     * Shutdown the controller
     */
    public void shutdown() {
        stopAll();
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
    
    /**
     * Force immediate signal change for emergency vehicles
     */
    public void handleEmergencyOverride(Intersection intersection, Direction emergencyDirection) {
        String intersectionId = intersection.getId();
        SignalControlState state = controlStates.get(intersectionId);
        
        if (state != null) {
            logger.warn("Emergency override activated for intersection {} direction {}", 
                       intersectionId, emergencyDirection);
            
            // Set all lights to red except emergency direction
            for (Direction direction : Direction.values()) {
                TrafficLight light = intersection.getTrafficLight(direction);
                if (light != null) {
                    if (direction == emergencyDirection) {
                        light.changeToState(SignalState.GREEN);
                        light.setGreenDuration(60); // Extended green for emergency
                    } else {
                        light.changeToState(SignalState.RED);
                    }
                }
            }
            
            state.setEmergencyMode(true);
            state.setEmergencyDirection(emergencyDirection);
            state.setEmergencyStartTime(LocalDateTime.now());
        }
    }
    
    /**
     * Control signal timing for a single intersection
     */
    private void controlIntersection(Intersection intersection, SignalControlState state) {
        try {
            if (!intersection.isActive()) {
                return;
            }
            
            // Handle emergency mode
            if (state.isInEmergencyMode()) {
                handleEmergencyMode(intersection, state);
                return;
            }
            
            // Check if emergency protocol should be activated
            if (optimizationAlgorithm.shouldActivateEmergencyProtocol(intersection)) {
                Direction emergencyDir = findEmergencyDirection(intersection);
                if (emergencyDir != null) {
                    handleEmergencyOverride(intersection, emergencyDir);
                    return;
                }
            }
            
            // Normal operation
            performNormalControl(intersection, state);
            
        } catch (Exception e) {
            logger.error("Error controlling intersection {}: {}", 
                        intersection.getId(), e.getMessage(), e);
        }
    }
    
    /**
     * Handle intersection in emergency mode
     */
    private void handleEmergencyMode(Intersection intersection, SignalControlState state) {
        LocalDateTime now = LocalDateTime.now();
        Duration emergencyDuration = Duration.between(state.getEmergencyStartTime(), now);
        
        // Exit emergency mode after 2 minutes or when no emergency vehicles remain
        if (emergencyDuration.getSeconds() > 120 || !hasEmergencyVehiclesInDirection(intersection, state.getEmergencyDirection())) {
            logger.info("Exiting emergency mode for intersection {}", intersection.getId());
            state.setEmergencyMode(false);
            state.setEmergencyDirection(null);
            
            // Reset to normal operation
            initializeNormalSignalCycle(intersection, state);
        }
    }
    
    /**
     * Perform normal signal control operations
     */
    private void performNormalControl(Intersection intersection, SignalControlState state) {
        // Get current active direction
        Direction currentGreenDirection = getCurrentGreenDirection(intersection);
        
        if (currentGreenDirection == null) {
            // Initialize if no direction is green
            initializeNormalSignalCycle(intersection, state);
            return;
        }
        
        TrafficLight currentLight = intersection.getTrafficLight(currentGreenDirection);
        if (currentLight == null) {
            return;
        }
        
        // Check if current phase should end
        if (shouldChangeSignal(intersection, currentGreenDirection, currentLight)) {
            // Transition to yellow, then red, then next green
            if (currentLight.getCurrentState() == SignalState.GREEN) {
                currentLight.changeToState(SignalState.YELLOW);
                state.setLastStateChange(LocalDateTime.now());
            } else if (currentLight.getCurrentState() == SignalState.YELLOW && 
                      currentLight.getTimeInCurrentState() >= currentLight.getYellowDuration()) {
                
                // Change to red and activate next direction
                currentLight.changeToState(SignalState.RED);
                activateNextDirection(intersection, state);
            }
        }
        
        // Update signal timings based on current conditions
        updateSignalTimings(intersection);
    }
    
    /**
     * Check if signal should change based on AI recommendations
     */
    private boolean shouldChangeSignal(Intersection intersection, Direction currentDirection, TrafficLight currentLight) {
        // Always change if exceeded maximum time
        if (currentLight.shouldChangeState()) {
            return true;
        }
        
        // Check if minimum time has passed
        if (!currentLight.canChangeState()) {
            return false;
        }
        
        // Use AI to determine if change is beneficial
        Direction recommendedNext = optimizationAlgorithm.getNextGreenDirection(intersection);
        
        // Change if AI recommends different direction and it has significantly higher priority
        if (recommendedNext != currentDirection) {
            double currentPriority = optimizationAlgorithm.calculatePriorityScore(intersection, currentDirection);
            double nextPriority = optimizationAlgorithm.calculatePriorityScore(intersection, recommendedNext);
            
            // Change if next direction has at least 50% higher priority
            return nextPriority > currentPriority * 1.5;
        }
        
        return false;
    }
    
    /**
     * Activate the next direction based on AI recommendation
     */
    private void activateNextDirection(Intersection intersection, SignalControlState state) {
        Direction nextDirection = optimizationAlgorithm.getNextGreenDirection(intersection);
        TrafficLight nextLight = intersection.getTrafficLight(nextDirection);
        
        if (nextLight != null) {
            nextLight.changeToState(SignalState.GREEN);
            state.setCurrentGreenDirection(nextDirection);
            state.setLastStateChange(LocalDateTime.now());
            
            logger.debug("Activated green light for direction {} at intersection {}", 
                        nextDirection, intersection.getId());
        }
    }
    
    /**
     * Update signal timings based on AI recommendations
     */
    private void updateSignalTimings(Intersection intersection) {
        Map<Direction, Integer> optimalTimings = optimizationAlgorithm.calculateOptimalTiming(intersection);
        
        for (Map.Entry<Direction, Integer> entry : optimalTimings.entrySet()) {
            TrafficLight light = intersection.getTrafficLight(entry.getKey());
            if (light != null) {
                light.setGreenDuration(entry.getValue());
            }
        }
    }
    
    /**
     * Initialize normal signal cycle
     */
    private void initializeNormalSignalCycle(Intersection intersection, SignalControlState state) {
        // Set all lights to red first
        for (Direction direction : Direction.values()) {
            TrafficLight light = intersection.getTrafficLight(direction);
            if (light != null) {
                light.changeToState(SignalState.RED);
            }
        }
        
        // Activate the direction with highest priority
        Direction startDirection = optimizationAlgorithm.getNextGreenDirection(intersection);
        TrafficLight startLight = intersection.getTrafficLight(startDirection);
        if (startLight != null) {
            startLight.changeToState(SignalState.GREEN);
            state.setCurrentGreenDirection(startDirection);
            state.setLastStateChange(LocalDateTime.now());
        }
    }
    
    /**
     * Get currently active (green) direction
     */
    private Direction getCurrentGreenDirection(Intersection intersection) {
        for (Direction direction : Direction.values()) {
            TrafficLight light = intersection.getTrafficLight(direction);
            if (light != null && light.getCurrentState().canProceed()) {
                return direction;
            }
        }
        return null;
    }
    
    /**
     * Find direction with emergency vehicles
     */
    private Direction findEmergencyDirection(Intersection intersection) {
        for (Direction direction : Direction.values()) {
            if (hasEmergencyVehiclesInDirection(intersection, direction)) {
                return direction;
            }
        }
        return null;
    }
    
    /**
     * Check if direction has emergency vehicles
     */
    private boolean hasEmergencyVehiclesInDirection(Intersection intersection, Direction direction) {
        Queue<Vehicle> queue = intersection.getVehicleQueue(direction);
        return queue != null && queue.stream().anyMatch(Vehicle::isEmergencyVehicle);
    }
    
    // Getters and setters
    public boolean isRunning() {
        return isRunning;
    }
    
    public int getControlledIntersectionCount() {
        return controlTasks.size();
    }
    
    public void setDefaultControlCycleSeconds(int seconds) {
        this.defaultControlCycleSeconds = Math.max(1, Math.min(60, seconds));
    }
    
    public SignalControlState getControlState(String intersectionId) {
        return controlStates.get(intersectionId);
    }
    
    /**
     * Inner class to maintain control state for each intersection
     */
    public static class SignalControlState {
        private final Intersection intersection;
        private Direction currentGreenDirection;
        private LocalDateTime lastStateChange;
        private boolean emergencyMode;
        private Direction emergencyDirection;
        private LocalDateTime emergencyStartTime;
        
        public SignalControlState(Intersection intersection) {
            this.intersection = intersection;
            this.lastStateChange = LocalDateTime.now();
            this.emergencyMode = false;
        }
        
        // Getters and setters
        public Intersection getIntersection() { return intersection; }
        
        public Direction getCurrentGreenDirection() { return currentGreenDirection; }
        public void setCurrentGreenDirection(Direction currentGreenDirection) { 
            this.currentGreenDirection = currentGreenDirection; 
        }
        
        public LocalDateTime getLastStateChange() { return lastStateChange; }
        public void setLastStateChange(LocalDateTime lastStateChange) { 
            this.lastStateChange = lastStateChange; 
        }
        
        public boolean isInEmergencyMode() { return emergencyMode; }
        public void setEmergencyMode(boolean emergencyMode) { 
            this.emergencyMode = emergencyMode; 
        }
        
        public Direction getEmergencyDirection() { return emergencyDirection; }
        public void setEmergencyDirection(Direction emergencyDirection) { 
            this.emergencyDirection = emergencyDirection; 
        }
        
        public LocalDateTime getEmergencyStartTime() { return emergencyStartTime; }
        public void setEmergencyStartTime(LocalDateTime emergencyStartTime) { 
            this.emergencyStartTime = emergencyStartTime; 
        }
    }
}
