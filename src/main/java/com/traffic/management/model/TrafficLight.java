package com.traffic.management.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents a traffic light controlling a specific direction at an intersection
 */
public class TrafficLight {
    private final String id;
    private final Direction direction;
    private SignalState currentState;
    private LocalDateTime lastStateChange;
    private int greenDuration; // seconds
    private int yellowDuration; // seconds
    private int redDuration; // seconds
    private int minimumGreenTime; // seconds
    private int maximumGreenTime; // seconds
    
    public TrafficLight(String id, Direction direction) {
        this.id = id;
        this.direction = direction;
        this.currentState = SignalState.RED;
        this.lastStateChange = LocalDateTime.now();
        
        // Default timing values
        this.greenDuration = 30;
        this.yellowDuration = 3;
        this.redDuration = 60;
        this.minimumGreenTime = 10;
        this.maximumGreenTime = 120;
    }
    
    // Getters and setters
    public String getId() {
        return id;
    }
    
    public Direction getDirection() {
        return direction;
    }
    
    public SignalState getCurrentState() {
        return currentState;
    }
    
    public void setCurrentState(SignalState newState) {
        if (this.currentState != newState) {
            this.currentState = newState;
            this.lastStateChange = LocalDateTime.now();
        }
    }
    
    public LocalDateTime getLastStateChange() {
        return lastStateChange;
    }
    
    public int getGreenDuration() {
        return greenDuration;
    }
    
    public void setGreenDuration(int greenDuration) {
        this.greenDuration = Math.max(minimumGreenTime, Math.min(maximumGreenTime, greenDuration));
    }
    
    public int getYellowDuration() {
        return yellowDuration;
    }
    
    public void setYellowDuration(int yellowDuration) {
        this.yellowDuration = Math.max(2, Math.min(10, yellowDuration));
    }
    
    public int getRedDuration() {
        return redDuration;
    }
    
    public void setRedDuration(int redDuration) {
        this.redDuration = Math.max(10, redDuration);
    }
    
    public int getMinimumGreenTime() {
        return minimumGreenTime;
    }
    
    public void setMinimumGreenTime(int minimumGreenTime) {
        this.minimumGreenTime = Math.max(5, minimumGreenTime);
    }
    
    public int getMaximumGreenTime() {
        return maximumGreenTime;
    }
    
    public void setMaximumGreenTime(int maximumGreenTime) {
        this.maximumGreenTime = Math.max(minimumGreenTime, maximumGreenTime);
    }
    
    /**
     * Get the time elapsed since the last state change in seconds
     */
    public long getTimeInCurrentState() {
        return java.time.Duration.between(lastStateChange, LocalDateTime.now()).getSeconds();
    }
    
    /**
     * Check if the light can change to the next state based on timing
     */
    public boolean canChangeState() {
        long timeInState = getTimeInCurrentState();
        
        return switch (currentState) {
            case GREEN -> timeInState >= minimumGreenTime;
            case YELLOW -> timeInState >= yellowDuration;
            case RED -> timeInState >= redDuration;
        };
    }
    
    /**
     * Check if the light should change state based on maximum timing
     */
    public boolean shouldChangeState() {
        long timeInState = getTimeInCurrentState();
        
        return switch (currentState) {
            case GREEN -> timeInState >= greenDuration;
            case YELLOW -> timeInState >= yellowDuration;
            case RED -> timeInState >= redDuration;
        };
    }
    
    /**
     * Get the next logical state in the cycle
     */
    public SignalState getNextState() {
        return switch (currentState) {
            case GREEN -> SignalState.YELLOW;
            case YELLOW -> SignalState.RED;
            case RED -> SignalState.GREEN;
        };
    }
    
    /**
     * Force immediate state change to next state
     */
    public void changeToNextState() {
        setCurrentState(getNextState());
    }
    
    /**
     * Force state change to a specific state
     */
    public void changeToState(SignalState newState) {
        setCurrentState(newState);
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TrafficLight that = (TrafficLight) o;
        return Objects.equals(id, that.id);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
    
    @Override
    public String toString() {
        return String.format("TrafficLight{id='%s', direction=%s, state=%s, timeInState=%ds}", 
                           id, direction, currentState, getTimeInCurrentState());
    }
}
