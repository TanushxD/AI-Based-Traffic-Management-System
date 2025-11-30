package com.traffic.management.model;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Represents a traffic intersection with traffic lights, sensors, and vehicle queues
 */
public class Intersection {
    private final String id;
    private final String name;
    private final double latitude;
    private final double longitude;
    private final Map<Direction, TrafficLight> trafficLights;
    private final Map<Direction, Sensor> sensors;
    private final Map<Direction, Queue<Vehicle>> vehicleQueues;
    private final Set<String> connectedIntersections;
    private IntersectionType type;
    private boolean isActive;
    private int priorityLevel; // 1-10, 10 being highest priority
    
    public Intersection(String id, String name, double latitude, double longitude) {
        this.id = id;
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
        this.trafficLights = new ConcurrentHashMap<>();
        this.sensors = new ConcurrentHashMap<>();
        this.vehicleQueues = new ConcurrentHashMap<>();
        this.connectedIntersections = new HashSet<>();
        this.type = IntersectionType.STANDARD;
        this.isActive = true;
        this.priorityLevel = 5;
        
        // Initialize vehicle queues for all directions
        for (Direction direction : Direction.values()) {
            vehicleQueues.put(direction, new ConcurrentLinkedQueue<>());
        }
    }
    
    // Getters and setters
    public String getId() {
        return id;
    }
    
    public String getName() {
        return name;
    }
    
    public double getLatitude() {
        return latitude;
    }
    
    public double getLongitude() {
        return longitude;
    }
    
    public IntersectionType getType() {
        return type;
    }
    
    public void setType(IntersectionType type) {
        this.type = type;
    }
    
    public boolean isActive() {
        return isActive;
    }
    
    public void setActive(boolean active) {
        isActive = active;
    }
    
    public int getPriorityLevel() {
        return priorityLevel;
    }
    
    public void setPriorityLevel(int priorityLevel) {
        this.priorityLevel = Math.max(1, Math.min(10, priorityLevel));
    }
    
    // Traffic light management
    public void addTrafficLight(TrafficLight trafficLight) {
        trafficLights.put(trafficLight.getDirection(), trafficLight);
    }
    
    public TrafficLight getTrafficLight(Direction direction) {
        return trafficLights.get(direction);
    }
    
    public Map<Direction, TrafficLight> getAllTrafficLights() {
        return new HashMap<>(trafficLights);
    }
    
    // Sensor management
    public void addSensor(Sensor sensor) {
        sensors.put(sensor.getDirection(), sensor);
    }
    
    public Sensor getSensor(Direction direction) {
        return sensors.get(direction);
    }
    
    public Map<Direction, Sensor> getAllSensors() {
        return new HashMap<>(sensors);
    }
    
    // Vehicle queue management
    public void addVehicleToQueue(Direction direction, Vehicle vehicle) {
        Queue<Vehicle> queue = vehicleQueues.get(direction);
        if (queue != null) {
            queue.offer(vehicle);
        }
    }
    
    public Vehicle removeVehicleFromQueue(Direction direction) {
        Queue<Vehicle> queue = vehicleQueues.get(direction);
        return queue != null ? queue.poll() : null;
    }
    
    public Queue<Vehicle> getVehicleQueue(Direction direction) {
        return vehicleQueues.get(direction);
    }
    
    public int getQueueLength(Direction direction) {
        Queue<Vehicle> queue = vehicleQueues.get(direction);
        return queue != null ? queue.size() : 0;
    }
    
    public Map<Direction, Queue<Vehicle>> getAllVehicleQueues() {
        return new HashMap<>(vehicleQueues);
    }
    
    // Connected intersections
    public void addConnectedIntersection(String intersectionId) {
        connectedIntersections.add(intersectionId);
    }
    
    public void removeConnectedIntersection(String intersectionId) {
        connectedIntersections.remove(intersectionId);
    }
    
    public Set<String> getConnectedIntersections() {
        return new HashSet<>(connectedIntersections);
    }
    
    /**
     * Get total number of vehicles waiting at this intersection
     */
    public int getTotalVehicleCount() {
        return vehicleQueues.values().stream()
                .mapToInt(Queue::size)
                .sum();
    }
    
    /**
     * Get the direction with the longest queue
     */
    public Optional<Direction> getDirectionWithLongestQueue() {
        return vehicleQueues.entrySet().stream()
                .max(Comparator.comparing(entry -> entry.getValue().size()))
                .map(Map.Entry::getKey);
    }
    
    /**
     * Check if any emergency vehicles are waiting
     */
    public boolean hasEmergencyVehicles() {
        return vehicleQueues.values().stream()
                .flatMap(Queue::stream)
                .anyMatch(Vehicle::isEmergencyVehicle);
    }
    
    /**
     * Get emergency vehicles from all queues
     */
    public List<Vehicle> getEmergencyVehicles() {
        return vehicleQueues.values().stream()
                .flatMap(Queue::stream)
                .filter(Vehicle::isEmergencyVehicle)
                .toList();
    }
    
    /**
     * Calculate average waiting time for all vehicles
     */
    public double getAverageWaitingTime() {
        List<Vehicle> allVehicles = vehicleQueues.values().stream()
                .flatMap(Queue::stream)
                .toList();
        
        if (allVehicles.isEmpty()) {
            return 0.0;
        }
        
        return allVehicles.stream()
                .mapToLong(Vehicle::getWaitingTime)
                .average()
                .orElse(0.0);
    }
    
    /**
     * Get current traffic congestion level
     */
    public Sensor.CongestionLevel getCongestionLevel() {
        int totalVehicles = getTotalVehicleCount();
        double avgWaitTime = getAverageWaitingTime();
        
        if (totalVehicles > 20 || avgWaitTime > 120) {
            return Sensor.CongestionLevel.HIGH;
        } else if (totalVehicles > 10 || avgWaitTime > 60) {
            return Sensor.CongestionLevel.MEDIUM;
        } else if (totalVehicles > 5 || avgWaitTime > 30) {
            return Sensor.CongestionLevel.LOW;
        } else {
            return Sensor.CongestionLevel.FREE_FLOW;
        }
    }
    
    /**
     * Check if all traffic lights are operational
     */
    public boolean areAllLightsOperational() {
        return trafficLights.values().stream()
                .allMatch(light -> light != null);
    }
    
    /**
     * Check if all sensors are operational
     */
    public boolean areAllSensorsOperational() {
        return sensors.values().stream()
                .allMatch(sensor -> sensor != null && sensor.isActive());
    }
    
    @Override
    public String toString() {
        return String.format("Intersection{id='%s', name='%s', type=%s, vehicles=%d, congestion=%s}", 
                           id, name, type, getTotalVehicleCount(), getCongestionLevel());
    }
    
    /**
     * Enumeration for different types of intersections
     */
    public enum IntersectionType {
        STANDARD("Standard 4-way"),
        T_JUNCTION("T-Junction"),
        ROUNDABOUT("Roundabout"),
        HIGHWAY_INTERCHANGE("Highway Interchange"),
        PEDESTRIAN_CROSSING("Pedestrian Crossing"),
        SCHOOL_ZONE("School Zone"),
        HOSPITAL_ZONE("Hospital Zone");
        
        private final String displayName;
        
        IntersectionType(String displayName) {
            this.displayName = displayName;
        }
        
        public String getDisplayName() {
            return displayName;
        }
    }
}
