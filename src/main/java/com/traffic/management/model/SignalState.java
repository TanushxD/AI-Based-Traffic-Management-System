package com.traffic.management.model;

/**
 * Enumeration representing the state of a traffic signal
 */
public enum SignalState {
    RED("Red", 0),
    YELLOW("Yellow", 1),
    GREEN("Green", 2);
    
    private final String displayName;
    private final int priority;
    
    SignalState(String displayName, int priority) {
        this.displayName = displayName;
        this.priority = priority;
    }
    
    public String getDisplayName() {
        return displayName;
    }
    
    public int getPriority() {
        return priority;
    }
    
    /**
     * Check if vehicles can proceed through this signal
     */
    public boolean canProceed() {
        return this == GREEN;
    }
    
    /**
     * Check if vehicles should prepare to stop
     */
    public boolean shouldPrepareToStop() {
        return this == YELLOW;
    }
    
    /**
     * Check if vehicles must stop
     */
    public boolean mustStop() {
        return this == RED;
    }
}
