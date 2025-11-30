package com.traffic.management.ai;

import com.traffic.management.model.*;
import java.util.Map;

/**
 * Interface for traffic optimization algorithms
 */
public interface TrafficOptimizationAlgorithm {
    
    /**
     * Calculate optimal signal timing for an intersection
     * 
     * @param intersection The intersection to optimize
     * @return Map of directions to recommended green light duration in seconds
     */
    Map<Direction, Integer> calculateOptimalTiming(Intersection intersection);
    
    /**
     * Determine the next direction that should have green light
     * 
     * @param intersection The intersection to analyze
     * @return The direction that should get green light next
     */
    Direction getNextGreenDirection(Intersection intersection);
    
    /**
     * Check if emergency vehicle protocol should be activated
     * 
     * @param intersection The intersection to check
     * @return True if emergency protocol should be activated
     */
    boolean shouldActivateEmergencyProtocol(Intersection intersection);
    
    /**
     * Calculate priority score for a direction based on current conditions
     * 
     * @param intersection The intersection
     * @param direction The direction to score
     * @return Priority score (higher = more urgent)
     */
    double calculatePriorityScore(Intersection intersection, Direction direction);
    
    /**
     * Get the algorithm name
     * 
     * @return Name of the algorithm
     */
    String getAlgorithmName();
    
    /**
     * Get algorithm version
     * 
     * @return Version string
     */
    String getVersion();
}
