package com.traffic.management;

import com.traffic.management.model.*;
import com.traffic.management.monitoring.TrafficMonitor;
import com.traffic.management.web.WebServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import java.util.Scanner;
import java.util.concurrent.TimeUnit;

/**
 * Demonstration and testing application for the AI-Based Traffic Management System
 */
public class TrafficManagementSystemDemo {
    private static final Logger logger = LoggerFactory.getLogger(TrafficManagementSystemDemo.class);
    
    private static TrafficManagementSystem trafficSystem;
    private static final Random random = new Random();
    private static boolean demoRunning = true;
    private static WebServer webServer;
    
    public static void main(String[] args) {
        System.out.println("===========================================");
        System.out.println("AI-Based Traffic Management System Demo");
        System.out.println("===========================================");
        
        try {
            // Initialize the system
            initializeSystem();
            
            // Create sample intersections
            createSampleIntersections();
            
            // Start the system
            startSystem();
            
            // Start lightweight web server for localhost viewing
            startWeb();
            
            // Add initial traffic
            addInitialTraffic();
            
            // Run interactive demo
            runInteractiveDemo();
            
        } catch (Exception e) {
            logger.error("Demo error: {}", e.getMessage(), e);
            System.err.println("Demo encountered an error: " + e.getMessage());
        } finally {
            shutdownSystem();
        }
    }
    
    /**
     * Initialize the traffic management system
     */
    private static void initializeSystem() {
        System.out.println("\n🚦 Initializing AI Traffic Management System...");
        trafficSystem = new TrafficManagementSystem("Downtown Traffic Control");
        System.out.println("✅ System initialized: " + trafficSystem.getSystemName());
    }
    
    /**
     * Create sample intersections for the demo
     */
    private static void createSampleIntersections() {
        System.out.println("\n🏢 Creating sample intersections...");
        
        // Main intersections
        trafficSystem.createIntersection("INT001", "Main St & Oak Ave", 40.7128, -74.0060);
        trafficSystem.createIntersection("INT002", "Broadway & 5th St", 40.7589, -73.9851);
        trafficSystem.createIntersection("INT003", "Park Ave & Center St", 40.7505, -73.9934);
        trafficSystem.createIntersection("INT004", "Highway 101 & Industrial Blvd", 40.7282, -74.0776);
        
        // Configure intersection types
        Intersection mainIntersection = trafficSystem.getIntersection("INT001");
        mainIntersection.setType(Intersection.IntersectionType.STANDARD);
        mainIntersection.setPriorityLevel(8);
        
        Intersection broadwayIntersection = trafficSystem.getIntersection("INT002");
        broadwayIntersection.setType(Intersection.IntersectionType.STANDARD);
        broadwayIntersection.setPriorityLevel(7);
        
        Intersection hospitalIntersection = trafficSystem.getIntersection("INT003");
        hospitalIntersection.setType(Intersection.IntersectionType.HOSPITAL_ZONE);
        hospitalIntersection.setPriorityLevel(9);
        
        Intersection highwayIntersection = trafficSystem.getIntersection("INT004");
        highwayIntersection.setType(Intersection.IntersectionType.HIGHWAY_INTERCHANGE);
        highwayIntersection.setPriorityLevel(6);
        
        System.out.printf("✅ Created %d intersections\n", trafficSystem.getAllIntersections().size());
    }
    
    /**
     * Start the traffic management system
     */
    private static void startSystem() {
        System.out.println("\n🚀 Starting traffic management system...");
        trafficSystem.start();
        
        // Wait a moment for system to initialize
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        TrafficManagementSystem.SystemStatus status = trafficSystem.getSystemStatus();
        System.out.println("✅ System started: " + status);
    }

    private static void startWeb() {
        try {
            webServer = new WebServer(trafficSystem, 8080);
            webServer.start();
            System.out.println("\n🌐 View in browser: http://localhost:8080");
            System.out.println("   APIs: /api/status, /api/intersections, /api/metrics");
        } catch (Exception ex) {
            System.out.println("⚠️ Failed to start web server on port 8080: " + ex.getMessage());
        }
    }
    
    /**
     * Add initial traffic to demonstrate the system
     */
    private static void addInitialTraffic() {
        System.out.println("\n🚗 Adding initial traffic to intersections...");
        
        String[] intersectionIds = {"INT001", "INT002", "INT003", "INT004"};
        Direction[] directions = Direction.values();
        Vehicle.VehicleType[] vehicleTypes = {
            Vehicle.VehicleType.CAR, Vehicle.VehicleType.CAR, Vehicle.VehicleType.CAR,
            Vehicle.VehicleType.TRUCK, Vehicle.VehicleType.BUS, Vehicle.VehicleType.MOTORCYCLE
        };
        
        // Add regular vehicles
        for (int i = 0; i < 20; i++) {
            String intersectionId = intersectionIds[random.nextInt(intersectionIds.length)];
            Direction direction = directions[random.nextInt(directions.length)];
            Direction targetDirection = directions[random.nextInt(directions.length)];
            Vehicle.VehicleType type = vehicleTypes[random.nextInt(vehicleTypes.length)];
            
            Vehicle vehicle = new Vehicle("VEH" + String.format("%03d", i + 1), type, direction, targetDirection);
            trafficSystem.addVehicleToIntersection(intersectionId, direction, vehicle);
        }
        
        // Add a few emergency vehicles
        Vehicle ambulance = new Vehicle("AMB001", Vehicle.VehicleType.AMBULANCE, Direction.NORTH, Direction.SOUTH);
        trafficSystem.addVehicleToIntersection("INT003", Direction.NORTH, ambulance);
        
        Vehicle fireEngine = new Vehicle("FIRE001", Vehicle.VehicleType.FIRE_TRUCK, Direction.EAST, Direction.WEST);
        trafficSystem.addVehicleToIntersection("INT001", Direction.EAST, fireEngine);
        
        System.out.println("✅ Added initial traffic with emergency vehicles");
    }
    
    /**
     * Run interactive demo with user options
     */
    private static void runInteractiveDemo() {
        Scanner scanner = new Scanner(System.in);
        
        System.out.println("\n🎮 Interactive Demo Started!");
        System.out.println("The system is now running with AI-based traffic optimization.");
        System.out.println("Real-time sensor data is being simulated and traffic signals are being controlled automatically.");
        
        while (demoRunning) {
            System.out.println("\n" + "=".repeat(60));
            System.out.println("DEMO MENU:");
            System.out.println("1. View System Status");
            System.out.println("2. View Intersection Details");
            System.out.println("3. Add Emergency Vehicle");
            System.out.println("4. Add Random Traffic");
            System.out.println("5. View Performance Metrics");
            System.out.println("6. Generate Traffic Report");
            System.out.println("7. View Recent Events");
            System.out.println("8. Simulate Time (30 seconds)");
            System.out.println("0. Exit Demo");
            System.out.print("Choose an option: ");
            
            try {
                int choice = Integer.parseInt(scanner.nextLine().trim());
                
                switch (choice) {
                    case 1 -> showSystemStatus();
                    case 2 -> showIntersectionDetails(scanner);
                    case 3 -> addEmergencyVehicle(scanner);
                    case 4 -> addRandomTraffic();
                    case 5 -> showPerformanceMetrics();
                    case 6 -> generateTrafficReport();
                    case 7 -> showRecentEvents();
                    case 8 -> simulateTime();
                    case 0 -> {
                        demoRunning = false;
                        System.out.println("\n👋 Exiting demo...");
                    }
                    default -> System.out.println("Invalid option. Please try again.");
                }
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a number.");
            }
        }
        
        scanner.close();
    }
    
    /**
     * Show current system status
     */
    private static void showSystemStatus() {
        System.out.println("\n📊 SYSTEM STATUS:");
        System.out.println("-".repeat(40));
        
        TrafficManagementSystem.SystemStatus status = trafficSystem.getSystemStatus();
        System.out.printf("System Name: %s%n", status.getSystemName());
        System.out.printf("Version: %s%n", status.getVersion());
        System.out.printf("Status: %s%n", status.isRunning() ? "🟢 RUNNING" : "🔴 STOPPED");
        System.out.printf("Total Intersections: %d%n", status.getTotalIntersections());
        System.out.printf("Controlled Intersections: %d%n", status.getControlledIntersections());
        System.out.printf("Active Sensors: %d%n", status.getActiveSensors());
        System.out.printf("Monitoring: %s%n", status.isMonitoringActive() ? "🟢 ACTIVE" : "🔴 INACTIVE");
        
        System.out.println("\n🏢 INTERSECTIONS:");
        for (Intersection intersection : trafficSystem.getAllIntersections()) {
            System.out.printf("• %s (%s) - %d vehicles, %s%n", 
                intersection.getName(),
                intersection.getId(),
                intersection.getTotalVehicleCount(),
                intersection.getCongestionLevel().getDisplayName()
            );
        }
    }
    
    /**
     * Show details for a specific intersection
     */
    private static void showIntersectionDetails(Scanner scanner) {
        System.out.println("\n🏢 INTERSECTION DETAILS:");
        System.out.println("Available intersections:");
        for (Intersection intersection : trafficSystem.getAllIntersections()) {
            System.out.printf("• %s (%s)%n", intersection.getName(), intersection.getId());
        }
        
        System.out.print("Enter intersection ID: ");
        String intersectionId = scanner.nextLine().trim().toUpperCase();
        
        Intersection intersection = trafficSystem.getIntersection(intersectionId);
        if (intersection == null) {
            System.out.println("Intersection not found!");
            return;
        }
        
        System.out.println("-".repeat(50));
        System.out.printf("Name: %s%n", intersection.getName());
        System.out.printf("ID: %s%n", intersection.getId());
        System.out.printf("Type: %s%n", intersection.getType().getDisplayName());
        System.out.printf("Priority Level: %d/10%n", intersection.getPriorityLevel());
        System.out.printf("Total Vehicles: %d%n", intersection.getTotalVehicleCount());
        System.out.printf("Congestion Level: %s%n", intersection.getCongestionLevel().getDisplayName());
        System.out.printf("Average Wait Time: %.1f seconds%n", intersection.getAverageWaitingTime());
        System.out.printf("Emergency Vehicles: %s%n", intersection.hasEmergencyVehicles() ? "🚨 YES" : "No");
        
        System.out.println("\n🚦 TRAFFIC LIGHTS:");
        for (Direction direction : Direction.values()) {
            TrafficLight light = intersection.getTrafficLight(direction);
            if (light != null) {
                String stateIcon = switch (light.getCurrentState()) {
                    case GREEN -> "🟢";
                    case YELLOW -> "🟡";
                    case RED -> "🔴";
                };
                System.out.printf("%s %s: %s %s (for %ds)%n", 
                    stateIcon, direction, light.getCurrentState(),
                    light.getCurrentState().getDisplayName(), light.getTimeInCurrentState());
            }
        }
        
        System.out.println("\n🚗 VEHICLE QUEUES:");
        for (Direction direction : Direction.values()) {
            int queueLength = intersection.getQueueLength(direction);
            System.out.printf("%s: %d vehicles%n", direction, queueLength);
        }
    }
    
    /**
     * Add an emergency vehicle to demonstrate priority handling
     */
    private static void addEmergencyVehicle(Scanner scanner) {
        System.out.println("\n🚨 ADD EMERGENCY VEHICLE:");
        
        System.out.println("Emergency Vehicle Types:");
        System.out.println("1. Ambulance");
        System.out.println("2. Fire Truck");
        System.out.println("3. Police");
        System.out.print("Choose type (1-3): ");
        
        Vehicle.VehicleType emergencyType;
        try {
            int typeChoice = Integer.parseInt(scanner.nextLine().trim());
            emergencyType = switch (typeChoice) {
                case 1 -> Vehicle.VehicleType.AMBULANCE;
                case 2 -> Vehicle.VehicleType.FIRE_TRUCK;
                case 3 -> Vehicle.VehicleType.POLICE;
                default -> {
                    System.out.println("Invalid choice, defaulting to Ambulance");
                    yield Vehicle.VehicleType.AMBULANCE;
                }
            };
        } catch (NumberFormatException e) {
            emergencyType = Vehicle.VehicleType.AMBULANCE;
            System.out.println("Invalid input, defaulting to Ambulance");
        }
        
        System.out.println("\nIntersections:");
        int index = 1;
        String[] intersectionIds = {"INT001", "INT002", "INT003", "INT004"};
        for (String id : intersectionIds) {
            Intersection intersection = trafficSystem.getIntersection(id);
            System.out.printf("%d. %s (%s)%n", index++, intersection.getName(), id);
        }
        
        System.out.print("Choose intersection (1-4): ");
        String intersectionId;
        try {
            int intChoice = Integer.parseInt(scanner.nextLine().trim());
            if (intChoice >= 1 && intChoice <= 4) {
                intersectionId = intersectionIds[intChoice - 1];
            } else {
                intersectionId = "INT001";
                System.out.println("Invalid choice, defaulting to INT001");
            }
        } catch (NumberFormatException e) {
            intersectionId = "INT001";
            System.out.println("Invalid input, defaulting to INT001");
        }
        
        System.out.println("\nDirections:");
        System.out.println("1. North  2. South  3. East  4. West");
        System.out.print("Choose approach direction (1-4): ");
        
        Direction direction;
        try {
            int dirChoice = Integer.parseInt(scanner.nextLine().trim());
            direction = switch (dirChoice) {
                case 1 -> Direction.NORTH;
                case 2 -> Direction.SOUTH;
                case 3 -> Direction.EAST;
                case 4 -> Direction.WEST;
                default -> {
                    System.out.println("Invalid choice, defaulting to North");
                    yield Direction.NORTH;
                }
            };
        } catch (NumberFormatException e) {
            direction = Direction.NORTH;
            System.out.println("Invalid input, defaulting to North");
        }
        
        // Create and add emergency vehicle
        String vehicleId = "EMG" + System.currentTimeMillis() % 1000;
        Vehicle emergencyVehicle = new Vehicle(vehicleId, emergencyType, direction, direction.getOpposite());
        
        trafficSystem.addVehicleToIntersection(intersectionId, direction, emergencyVehicle);
        
        System.out.printf("\n🚨 Added %s (%s) approaching %s from %s%n", 
            emergencyType.getDisplayName(), vehicleId, intersectionId, direction);
        System.out.println("⚡ Emergency protocol activated - signals will be adjusted immediately!");
    }
    
    /**
     * Add random traffic to simulate ongoing conditions
     */
    private static void addRandomTraffic() {
        System.out.println("\n🚗 Adding random traffic...");
        
        String[] intersectionIds = {"INT001", "INT002", "INT003", "INT004"};
        Direction[] directions = Direction.values();
        Vehicle.VehicleType[] regularTypes = {
            Vehicle.VehicleType.CAR, Vehicle.VehicleType.CAR, Vehicle.VehicleType.CAR,
            Vehicle.VehicleType.TRUCK, Vehicle.VehicleType.BUS, Vehicle.VehicleType.MOTORCYCLE, 
            Vehicle.VehicleType.BICYCLE
        };
        
        int vehicleCount = 5 + random.nextInt(11); // 5-15 vehicles
        
        for (int i = 0; i < vehicleCount; i++) {
            String intersectionId = intersectionIds[random.nextInt(intersectionIds.length)];
            Direction direction = directions[random.nextInt(directions.length)];
            Direction targetDirection = directions[random.nextInt(directions.length)];
            Vehicle.VehicleType type = regularTypes[random.nextInt(regularTypes.length)];
            
            String vehicleId = "RND" + System.currentTimeMillis() % 10000 + "_" + i;
            Vehicle vehicle = new Vehicle(vehicleId, type, direction, targetDirection);
            trafficSystem.addVehicleToIntersection(intersectionId, direction, vehicle);
        }
        
        System.out.printf("✅ Added %d random vehicles to various intersections%n", vehicleCount);
    }
    
    /**
     * Show current performance metrics
     */
    private static void showPerformanceMetrics() {
        System.out.println("\n📈 PERFORMANCE METRICS:");
        System.out.println("-".repeat(50));
        
        var metrics = trafficSystem.getPerformanceMetrics();
        
        System.out.printf("Total Vehicles in System: %d%n", metrics.get("totalVehiclesInSystem"));
        System.out.printf("Average Wait Time: %.1f seconds%n", (Double) metrics.get("averageWaitTime"));
        System.out.printf("Emergency Vehicles: %d%n", metrics.get("emergencyVehiclesInSystem"));
        System.out.printf("Active Intersections: %d%n", metrics.get("activeIntersections"));
        System.out.printf("System Efficiency: %.2f%%n", (Double) metrics.get("systemEfficiency") * 100);
        
        System.out.println("\n🏢 PER-INTERSECTION METRICS:");
        @SuppressWarnings("unchecked")
        var intersectionMetrics = (java.util.Map<String, Object>) metrics.get("intersections");
        
        for (var entry : intersectionMetrics.entrySet()) {
            String intersectionId = entry.getKey();
            @SuppressWarnings("unchecked")
            var iMetrics = (java.util.Map<String, Object>) entry.getValue();
            Intersection intersection = trafficSystem.getIntersection(intersectionId);
            
            System.out.printf("\n• %s (%s):%n", intersection.getName(), intersectionId);
            System.out.printf("  Vehicles: %d%n", iMetrics.get("vehicleCount"));
            System.out.printf("  Avg Wait: %.1f seconds%n", (Double) iMetrics.get("avgWaitTime"));
            System.out.printf("  Congestion: %s%n", iMetrics.get("congestionLevel"));
            System.out.printf("  Emergency: %s%n", (Boolean) iMetrics.get("hasEmergencyVehicles") ? "🚨 YES" : "No");
        }
    }
    
    /**
     * Generate and display traffic report
     */
    private static void generateTrafficReport() {
        System.out.println("\n📋 GENERATING TRAFFIC REPORT...");
        
        LocalDateTime endTime = LocalDateTime.now();
        LocalDateTime startTime = endTime.minusHours(1); // Last hour
        
        TrafficMonitor.TrafficPerformanceReport report = trafficSystem.getTrafficMonitor()
            .generateReport(startTime, endTime);
        
        System.out.println("-".repeat(60));
        System.out.printf("TRAFFIC PERFORMANCE REPORT%n");
        System.out.printf("Period: %s to %s%n", report.getStartTime(), report.getEndTime());
        System.out.printf("Generated: %s%n", report.getGeneratedAt());
        System.out.println("-".repeat(60));
        
        TrafficMonitor.SystemPerformanceSummary summary = report.getSummary();
        System.out.printf("System Efficiency: %.2f%%%n", summary.getSystemEfficiency() * 100);
        System.out.printf("Average Wait Time: %.1f seconds%n", summary.getAverageWaitTime());
        System.out.printf("Total Events: %d%n", summary.getTotalEvents());
        System.out.printf("Intersections Monitored: %d%n", summary.getTotalIntersections());
        
        System.out.printf("\nEvents in Period: %d%n", report.getEvents().size());
        if (!report.getEvents().isEmpty()) {
            System.out.println("Recent Events:");
            report.getEvents().stream()
                .limit(5)
                .forEach(event -> System.out.printf("• [%s] %s at %s: %s%n", 
                    event.getType(), event.getTimestamp().toLocalTime(), 
                    event.getIntersectionId(), event.getDescription()));
        }
    }
    
    /**
     * Show recent traffic events
     */
    private static void showRecentEvents() {
        System.out.println("\n📝 RECENT TRAFFIC EVENTS:");
        System.out.println("-".repeat(50));
        
        List<TrafficMonitor.TrafficEvent> recentEvents = trafficSystem.getTrafficMonitor()
            .getRecentEvents(10);
        
        if (recentEvents.isEmpty()) {
            System.out.println("No recent events to display.");
            return;
        }
        
        recentEvents.forEach(event -> {
            String typeIcon = switch (event.getType()) {
                case EMERGENCY_VEHICLE -> "🚨";
                case HIGH_CONGESTION -> "🚧";
                case LONG_WAIT_TIME -> "⏰";
                case SENSOR_FAILURE -> "⚠️";
                case SIGNAL_MALFUNCTION -> "🚦";
                case SYSTEM_ALERT -> "🔔";
            };
            
            System.out.printf("%s [%s] %s at %s: %s%n",
                typeIcon,
                event.getType(),
                event.getTimestamp().toLocalTime(),
                event.getIntersectionId(),
                event.getDescription()
            );
        });
    }
    
    /**
     * Simulate passage of time to demonstrate system behavior
     */
    private static void simulateTime() {
        System.out.println("\n⏳ Simulating 30 seconds of system operation...");
        System.out.println("Watch how the AI adapts traffic signals based on current conditions!");
        
        for (int i = 0; i < 6; i++) {
            try {
                Thread.sleep(5000); // Wait 5 seconds
                
                // Process some vehicles through intersections
                for (Intersection intersection : trafficSystem.getAllIntersections()) {
                    for (Direction direction : Direction.values()) {
                        if (intersection.getQueueLength(direction) > 0 && random.nextDouble() < 0.3) {
                            trafficSystem.processVehicleThroughIntersection(intersection.getId(), direction);
                        }
                    }
                }
                
                // Show quick status update
                int totalVehicles = trafficSystem.getAllIntersections().stream()
                    .mapToInt(Intersection::getTotalVehicleCount)
                    .sum();
                System.out.printf("⏰ +%ds - Total vehicles in system: %d%n", (i + 1) * 5, totalVehicles);
                
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        
        System.out.println("✅ Time simulation complete!");
        System.out.println("The AI has been continuously optimizing traffic flow during this period.");
    }
    
    /**
     * Shutdown the system gracefully
     */
    private static void shutdownSystem() {
        if (trafficSystem != null) {
            System.out.println("\n🔄 Shutting down traffic management system...");
            trafficSystem.shutdown();
            System.out.println("✅ System shutdown complete.");
        }
        if (webServer != null) {
            webServer.stop();
        }
        System.out.println("\n👋 Thank you for using the AI Traffic Management System Demo!");
        System.out.println("=".repeat(60));
    }
}
