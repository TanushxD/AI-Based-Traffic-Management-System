package com.traffic.management.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents a vehicle in the traffic management system
 */
public class Vehicle {
    private final String id;
    private final VehicleType type;
    private final LocalDateTime entryTime;
    private Direction currentDirection;
    private Direction targetDirection;
    private double speed; // km/h
    private int priority;
    
    public Vehicle(String id, VehicleType type, Direction currentDirection, Direction targetDirection) {
        this.id = id;
        this.type = type;
        this.currentDirection = currentDirection;
        this.targetDirection = targetDirection;
        this.entryTime = LocalDateTime.now();
        this.speed = type.getTypicalSpeed();
        this.priority = type.getPriority();
    }
    
    // Getters and setters
    public String getId() {
        return id;
    }
    
    public VehicleType getType() {
        return type;
    }
    
    public LocalDateTime getEntryTime() {
        return entryTime;
    }
    
    public Direction getCurrentDirection() {
        return currentDirection;
    }
    
    public void setCurrentDirection(Direction currentDirection) {
        this.currentDirection = currentDirection;
    }
    
    public Direction getTargetDirection() {
        return targetDirection;
    }
    
    public void setTargetDirection(Direction targetDirection) {
        this.targetDirection = targetDirection;
    }
    
    public double getSpeed() {
        return speed;
    }
    
    public void setSpeed(double speed) {
        this.speed = Math.max(0, speed);
    }
    
    public int getPriority() {
        return priority;
    }
    
    public void setPriority(int priority) {
        this.priority = priority;
    }
    
    /**
     * Calculate waiting time in seconds
     */
    public long getWaitingTime() {
        return java.time.Duration.between(entryTime, LocalDateTime.now()).getSeconds();
    }
    
    /**
     * Check if this is an emergency vehicle
     */
    public boolean isEmergencyVehicle() {
        return type == VehicleType.AMBULANCE || type == VehicleType.FIRE_TRUCK || type == VehicleType.POLICE;
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Vehicle vehicle = (Vehicle) o;
        return Objects.equals(id, vehicle.id);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
    
    @Override
    public String toString() {
        return String.format("Vehicle{id='%s', type=%s, direction=%s->%s, speed=%.1f km/h, priority=%d}", 
                           id, type, currentDirection, targetDirection, speed, priority);
    }
    
    /**
     * Enumeration for different types of vehicles
     */
    public enum VehicleType {
        CAR("Car", 50.0, 1),
        TRUCK("Truck", 40.0, 2),
        BUS("Bus", 45.0, 3),
        MOTORCYCLE("Motorcycle", 60.0, 1),
        BICYCLE("Bicycle", 25.0, 1),
        AMBULANCE("Ambulance", 70.0, 10),
        FIRE_TRUCK("Fire Truck", 65.0, 10),
        POLICE("Police", 80.0, 9);
        
        private final String displayName;
        private final double typicalSpeed;
        private final int priority;
        
        VehicleType(String displayName, double typicalSpeed, int priority) {
            this.displayName = displayName;
            this.typicalSpeed = typicalSpeed;
            this.priority = priority;
        }
        
        public String getDisplayName() {
            return displayName;
        }
        
        public double getTypicalSpeed() {
            return typicalSpeed;
        }
        
        public int getPriority() {
            return priority;
        }
    }
}
