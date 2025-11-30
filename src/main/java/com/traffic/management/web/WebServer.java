package com.traffic.management.web;

import com.traffic.management.TrafficManagementSystem;
import com.traffic.management.model.Direction;
import com.traffic.management.model.TrafficLight;
import com.traffic.management.model.Vehicle;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

public class WebServer {
    private final TrafficManagementSystem system;
    private final int port;
    private HttpServer server;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Random random = new Random();

    public WebServer(TrafficManagementSystem system, int port) {
        this.system = system;
        this.port = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", this::handleStatic);
        server.createContext("/api/status", this::handleStatus);
        server.createContext("/api/intersections", this::handleIntersections);
        server.createContext("/api/metrics", this::handleMetrics);
        server.createContext("/api/traffic/random", this::handleTrafficRandom);
        server.createContext("/api/traffic/emergency", this::handleEmergency);
        server.createContext("/api/simulate", this::handleSimulate);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    private void handleStatic(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }
        String path = exchange.getRequestURI().getPath();
        if (path == null || path.equals("/")) path = "/index.html";
        if (path.contains("..")) {
            sendText(exchange, 400, "Bad Request");
            return;
        }
        String resourcePath = "/public" + path;
        try (InputStream is = WebServer.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                sendText(exchange, 404, "Not Found");
                return;
            }
            byte[] bytes = is.readAllBytes();
            exchange.getResponseHeaders().set("Content-Type", contentType(path));
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    private String contentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=utf-8";
        if (path.endsWith(".css")) return "text/css; charset=utf-8";
        if (path.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".json")) return "application/json; charset=utf-8";
        return "application/octet-stream";
    }

    private void handleStatus(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }
        var status = system.getSystemStatus();
        sendJson(exchange, 200, status);
    }

    private void handleMetrics(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }
        var metrics = system.getPerformanceMetrics();
        sendJson(exchange, 200, metrics);
    }

    private void handleIntersections(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }
        List<Map<String, Object>> data = system.getAllIntersections().stream().map(intersection -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", intersection.getId());
            map.put("name", intersection.getName());
            map.put("type", intersection.getType().getDisplayName());
            map.put("priority", intersection.getPriorityLevel());
            map.put("totalVehicles", intersection.getTotalVehicleCount());
            map.put("avgWaitTime", intersection.getAverageWaitingTime());
            map.put("congestion", intersection.getCongestionLevel().getDisplayName());
            Map<String, String> lights = new HashMap<>();
            for (Direction d : Direction.values()) {
                TrafficLight tl = intersection.getTrafficLight(d);
                if (tl != null) {
                    lights.put(d.name(), tl.getCurrentState().getDisplayName());
                }
            }
            map.put("lights", lights);
            return map;
        }).collect(Collectors.toList());
        sendJson(exchange, 200, data);
    }

    private void handleTrafficRandom(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }
        int count = 10;
        try (InputStream is = exchange.getRequestBody()) {
            if (is != null) {
                try {
                    Map<?,?> body = mapper.readValue(is, Map.class);
                    Object c = body.get("count");
                    if (c instanceof Number) count = Math.max(1, Math.min(100, ((Number)c).intValue()));
                } catch (Exception ignored) {}
            }
        }
        var intersections = system.getAllIntersections().stream().toList();
        if (intersections.isEmpty()) {
            sendText(exchange, 400, "No intersections available");
            return;
        }
        Direction[] directions = Direction.values();
        Vehicle.VehicleType[] types = new Vehicle.VehicleType[]{
            Vehicle.VehicleType.CAR, Vehicle.VehicleType.CAR, Vehicle.VehicleType.TRUCK,
            Vehicle.VehicleType.BUS, Vehicle.VehicleType.MOTORCYCLE, Vehicle.VehicleType.BICYCLE
        };
        for (int i = 0; i < count; i++) {
            var intersection = intersections.get(random.nextInt(intersections.size()));
            Direction dir = directions[random.nextInt(directions.length)];
            Direction target = directions[random.nextInt(directions.length)];
            Vehicle.VehicleType type = types[random.nextInt(types.length)];
            String vid = "RND" + System.currentTimeMillis() % 100000 + "_" + i;
            system.addVehicleToIntersection(intersection.getId(), dir, new Vehicle(vid, type, dir, target));
        }
        sendJson(exchange, 200, Map.of("status","ok","added", count));
    }

    private void handleEmergency(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }
        Map<?,?> body;
        try (InputStream is = exchange.getRequestBody()) {
            body = mapper.readValue(is, Map.class);
        }
        Object iid = body.get("intersectionId");
        Object dval = body.get("direction");
        Object tval = body.get("type");
        String intersectionId = (iid == null ? "" : String.valueOf(iid)).toUpperCase();
        String dirStr = (dval == null ? "NORTH" : String.valueOf(dval)).toUpperCase();
        String typeStr = (tval == null ? "AMBULANCE" : String.valueOf(tval)).toUpperCase();
        Direction dir;
        Vehicle.VehicleType vtype;
        try { dir = Direction.valueOf(dirStr); } catch (Exception e) { dir = Direction.NORTH; }
        try { vtype = Vehicle.VehicleType.valueOf(typeStr); } catch (Exception e) { vtype = Vehicle.VehicleType.AMBULANCE; }
        String vid = "EMG" + (System.currentTimeMillis() % 100000);
        system.addVehicleToIntersection(intersectionId, dir, new Vehicle(vid, vtype, dir, dir.getOpposite()));
        sendJson(exchange, 200, Map.of("status","ok","vehicleId", vid));
    }

    private void handleSimulate(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }
        int steps = 6; // ~30s if 5s step conceptually
        try (InputStream is = exchange.getRequestBody()) {
            if (is != null) {
                try {
                    Map<?,?> body = mapper.readValue(is, Map.class);
                    Object s = body.get("steps");
                    if (s instanceof Number) steps = Math.max(1, Math.min(120, ((Number)s).intValue()));
                } catch (Exception ignored) {}
            }
        }
        var intersections = system.getAllIntersections();
        for (int i = 0; i < steps; i++) {
            intersections.forEach(intersection -> {
                for (Direction d : Direction.values()) {
                    if (intersection.getQueueLength(d) > 0 && ThreadLocalRandom.current().nextDouble() < 0.35) {
                        system.processVehicleThroughIntersection(intersection.getId(), d);
                    }
                }
            });
        }
        sendJson(exchange, 200, Map.of("status","ok","steps", steps));
    }

    private void sendJson(HttpExchange exchange, int status, Object obj) throws IOException {
        byte[] bytes = mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(obj);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendText(HttpExchange exchange, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
