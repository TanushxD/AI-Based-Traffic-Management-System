package com.traffic.management.simulation;

import com.traffic.management.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

/**
 * Simulates realistic sensor data for traffic management system testing
 */
public class SensorDataSimulator {
    private static final Logger logger = LoggerFactory.getLogger(SensorDataSimulator.class);
    
    private final Random random;
    private final ScheduledExecutorService scheduler;
    private final Map<String, SimulationParameters> sensorParameters;
    private final Map<String, ScheduledFuture<?>> activeTasks;
    private volatile boolean isRunning;
    
    public SensorDataSimulator() {
        this.random = new Random();
        this.scheduler = Executors.newScheduledThreadPool(10);
        this.sensorParameters = new ConcurrentHashMap<>();
        this.activeTasks = new ConcurrentHashMap<>();
        this.isRunning = false;
    }
    
    /**
     * Start simulation for a sensor with specific parameters
     */
    public void startSimulation(Sensor sensor, SimulationParameters parameters) {
        String sensorId = sensor.getId();
        sensorParameters.put(sensorId, parameters);
        
        ScheduledFuture<?> task = scheduler.scheduleAtFixedRate(
            () -> generateAndAddReading(sensor, parameters),
            0,
            parameters.getUpdateIntervalSeconds(),
            TimeUnit.SECONDS
        );
        
        activeTasks.put(sensorId, task);
        logger.info("Started simulation for sensor: {}", sensorId);
    }
    
    /**
     * Stop simulation for a specific sensor
     */
    public void stopSimulation(String sensorId) {
        ScheduledFuture<?> task = activeTasks.get(sensorId);
        if (task != null) {
            task.cancel(false);
            activeTasks.remove(sensorId);
            sensorParameters.remove(sensorId);
            logger.info("Stopped simulation for sensor: {}", sensorId);
        }
    }
    
    /**
     * Start simulation for all sensors with default parameters
     */
    public void startAllSimulations(List<Sensor> sensors) {
        isRunning = true;
        for (Sensor sensor : sensors) {
            SimulationParameters params = createDefaultParameters(sensor.getDirection());
            startSimulation(sensor, params);
        }
    }
    
    /**
     * Stop all active simulations
     */
    public void stopAllSimulations() {
        isRunning = false;
        activeTasks.forEach((sensorId, task) -> task.cancel(false));
        activeTasks.clear();
        sensorParameters.clear();
        logger.info("Stopped all sensor simulations");
    }
    
    /**
     * Shutdown the simulator
     */
    public void shutdown() {
        stopAllSimulations();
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
     * Generate a single reading for a sensor
     */
    private void generateAndAddReading(Sensor sensor, SimulationParameters params) {
        try {
            Sensor.SensorReading reading = generateReading(params);
            sensor.addReading(reading);
            
            logger.debug("Generated reading for sensor {}: {}", 
                        sensor.getId(), reading);
        } catch (Exception e) {
            logger.error("Error generating reading for sensor {}: {}", 
                        sensor.getId(), e.getMessage());
        }
    }
    
    /**
     * Generate a realistic sensor reading based on parameters
     */
    private Sensor.SensorReading generateReading(SimulationParameters params) {
        // Apply time-based traffic patterns
        double timeMultiplier = getTimeBasedMultiplier();
        
        // Generate vehicle count with variation
        int baseVehicleCount = (int) (params.getBaseVehicleCount() * timeMultiplier);
        int vehicleCount = Math.max(0, (int)(baseVehicleCount + randomGaussian(0, params.getVehicleCountVariation())));
        
        // Generate average speed (inversely related to vehicle count)
        double congestionFactor = Math.min(1.0, vehicleCount / (double) params.getMaxVehicleCount());
        double baseSpeed = params.getBaseSpeed() * (1.0 - congestionFactor * 0.7);
        double averageSpeed = Math.max(5.0, baseSpeed + randomGaussian(0, params.getSpeedVariation()));
        
        // Generate queue length (correlated with vehicle count)
        int queueLength = Math.max(0, (int) (vehicleCount * 0.6 + randomGaussian(0, 2)));
        
        // Generate occupancy percentage
        double occupancy = Math.min(100.0, 
            (vehicleCount / (double) params.getMaxVehicleCount()) * 100 + 
            randomGaussian(0, 5));
        
        // Generate detected vehicle types
        List<Vehicle.VehicleType> vehicleTypes = generateVehicleTypes(vehicleCount, params);
        
        return new Sensor.SensorReading(
            LocalDateTime.now(),
            vehicleCount,
            averageSpeed,
            queueLength,
            Math.max(0, occupancy),
            vehicleTypes
        );
    }
    
    /**
     * Get time-based traffic multiplier (simulates rush hour patterns)
     */
    private double getTimeBasedMultiplier() {
        int hour = LocalDateTime.now().getHour();
        
        // Morning rush hour (7-9 AM)
        if (hour >= 7 && hour <= 9) {
            return 1.5;
        }
        // Evening rush hour (5-7 PM)
        else if (hour >= 17 && hour <= 19) {
            return 1.6;
        }
        // Lunch hour (12-1 PM)
        else if (hour >= 12 && hour <= 13) {
            return 1.2;
        }
        // Night time (10 PM - 6 AM)
        else if (hour >= 22 || hour <= 6) {
            return 0.3;
        }
        // Regular hours
        else {
            return 1.0;
        }
    }
    
    /**
     * Generate random vehicle types based on realistic distributions
     */
    private List<Vehicle.VehicleType> generateVehicleTypes(int vehicleCount, SimulationParameters params) {
        List<Vehicle.VehicleType> types = new ArrayList<>();
        
        for (int i = 0; i < vehicleCount; i++) {
            double rand = random.nextDouble();
            
            // Emergency vehicles (rare)
            if (rand < 0.01 && params.isEmergencyVehiclesPossible()) {
                types.add(getRandomEmergencyVehicle());
            }
            // Trucks (10%)
            else if (rand < 0.11) {
                types.add(Vehicle.VehicleType.TRUCK);
            }
            // Buses (5%)
            else if (rand < 0.16) {
                types.add(Vehicle.VehicleType.BUS);
            }
            // Motorcycles (15%)
            else if (rand < 0.31) {
                types.add(Vehicle.VehicleType.MOTORCYCLE);
            }
            // Bicycles (10%)
            else if (rand < 0.41) {
                types.add(Vehicle.VehicleType.BICYCLE);
            }
            // Cars (remaining 59%)
            else {
                types.add(Vehicle.VehicleType.CAR);
            }
        }
        
        return types;
    }
    
    /**
     * Get a random emergency vehicle type
     */
    private Vehicle.VehicleType getRandomEmergencyVehicle() {
        Vehicle.VehicleType[] emergencyTypes = {
            Vehicle.VehicleType.AMBULANCE,
            Vehicle.VehicleType.FIRE_TRUCK,
            Vehicle.VehicleType.POLICE
        };
        return emergencyTypes[random.nextInt(emergencyTypes.length)];
    }
    
    /**
     * Create default simulation parameters for a direction
     */
    private SimulationParameters createDefaultParameters(Direction direction) {
        // Vary parameters based on direction (simulate different road types)
        return switch (direction) {
            case NORTH, SOUTH -> new SimulationParameters()
                .setBaseVehicleCount(8)
                .setMaxVehicleCount(25)
                .setBaseSpeed(45.0)
                .setVehicleCountVariation(3)
                .setSpeedVariation(8.0)
                .setUpdateIntervalSeconds(5)
                .setEmergencyVehiclesPossible(true);
                
            case EAST, WEST -> new SimulationParameters()
                .setBaseVehicleCount(12)
                .setMaxVehicleCount(30)
                .setBaseSpeed(40.0)
                .setVehicleCountVariation(4)
                .setSpeedVariation(10.0)
                .setUpdateIntervalSeconds(5)
                .setEmergencyVehiclesPossible(true);
        };
    }
    
    /**
     * Generate a random gaussian value with mean and standard deviation
     */
    private double randomGaussian(double mean, double stdDev) {
        return mean + random.nextGaussian() * stdDev;
    }
    
    /**
     * Check if simulator is running
     */
    public boolean isRunning() {
        return isRunning;
    }
    
    /**
     * Get active sensor count
     */
    public int getActiveSensorCount() {
        return activeTasks.size();
    }
    
    /**
     * Configuration class for simulation parameters
     */
    public static class SimulationParameters {
        private int baseVehicleCount = 10;
        private int maxVehicleCount = 25;
        private double baseSpeed = 50.0; // km/h
        private int vehicleCountVariation = 3;
        private double speedVariation = 10.0;
        private int updateIntervalSeconds = 5;
        private boolean emergencyVehiclesPossible = true;
        
        // Getters and setters with fluent interface
        public int getBaseVehicleCount() { return baseVehicleCount; }
        public SimulationParameters setBaseVehicleCount(int baseVehicleCount) {
            this.baseVehicleCount = baseVehicleCount;
            return this;
        }
        
        public int getMaxVehicleCount() { return maxVehicleCount; }
        public SimulationParameters setMaxVehicleCount(int maxVehicleCount) {
            this.maxVehicleCount = maxVehicleCount;
            return this;
        }
        
        public double getBaseSpeed() { return baseSpeed; }
        public SimulationParameters setBaseSpeed(double baseSpeed) {
            this.baseSpeed = baseSpeed;
            return this;
        }
        
        public int getVehicleCountVariation() { return vehicleCountVariation; }
        public SimulationParameters setVehicleCountVariation(int vehicleCountVariation) {
            this.vehicleCountVariation = vehicleCountVariation;
            return this;
        }
        
        public double getSpeedVariation() { return speedVariation; }
        public SimulationParameters setSpeedVariation(double speedVariation) {
            this.speedVariation = speedVariation;
            return this;
        }
        
        public int getUpdateIntervalSeconds() { return updateIntervalSeconds; }
        public SimulationParameters setUpdateIntervalSeconds(int updateIntervalSeconds) {
            this.updateIntervalSeconds = updateIntervalSeconds;
            return this;
        }
        
        public boolean isEmergencyVehiclesPossible() { return emergencyVehiclesPossible; }
        public SimulationParameters setEmergencyVehiclesPossible(boolean emergencyVehiclesPossible) {
            this.emergencyVehiclesPossible = emergencyVehiclesPossible;
            return this;
        }
    }
}
