package rescue.service;

import rescue.enums.PriorityLevel;
import rescue.exception.InvalidPriorityException;
import rescue.model.RescueIncident;

public class PriorityCalculator {
    public static final int CRITICAL_MIN = 18;
    public static final int HIGH_MIN = 14;
    public static final int MEDIUM_MIN = 10;
    private static final int DANGER_POINTS = 5;
    private static final int MAX_COUNTED_ANIMALS = 5;

    public int calculateScore(RescueIncident incident) {
        if (incident == null) {
            throw new IllegalArgumentException("Incident is required");
        }
        int score = incident.getCondition().getWeight() * 2;
        if (incident.isImmediateDanger()) {
            score += DANGER_POINTS;
        }
        score += Math.min(incident.getAnimalCount(), MAX_COUNTED_ANIMALS);
        score += incident.getEnvironmentRisk().getWeight() * 2;
        score += incident.getAnimal().getRiskWeight();
        return score;
    }

    public PriorityLevel classify(int score) throws InvalidPriorityException {
        if (score < 0) {
            throw new InvalidPriorityException("Priority score cannot be negative: " + score);
        }
        if (score >= CRITICAL_MIN) return PriorityLevel.CRITICAL;
        if (score >= HIGH_MIN) return PriorityLevel.HIGH;
        if (score >= MEDIUM_MIN) return PriorityLevel.MEDIUM;
        return PriorityLevel.LOW;
    }
}