package rescue.model;

import rescue.enums.*;
import rescue.exception.InvalidPriorityException;
import rescue.exception.MissingLocationException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public class RescueIncident implements Comparable<RescueIncident> {
    private final String incidentId;
    private final Animal animal;
    private final IncidentCondition condition;
    private final String location;
    private final int animalCount;
    private final boolean immediateDanger;
    private final Reporter reporter;
    private final List<Equipment> requiredEquipment = new ArrayList<>();

    private LocalDateTime reportedAt = LocalDateTime.now();
    private volatile RiskLevel environmentRisk = RiskLevel.LOW;
    private volatile int priorityScore = 0;
    private volatile PriorityLevel priorityLevel = PriorityLevel.LOW;
    private volatile IncidentStatus status = IncidentStatus.PENDING_ASSIGNMENT;
    private volatile RescueTeam assignedTeam;

    public RescueIncident(String incidentId, Animal animal, IncidentCondition condition,
                          String location, int animalCount, boolean immediateDanger,
                          Reporter reporter)
            throws MissingLocationException, InvalidPriorityException {
        if (incidentId == null || incidentId.isBlank()) {
            throw new IllegalArgumentException("Incident ID is empty");
        }
        if (animal == null || condition == null || reporter == null) {
            throw new IllegalArgumentException("Animal, condition and reporter are required");
        }
        if (location == null || location.isBlank()) {
            throw new MissingLocationException("Location is required for incident " + incidentId);
        }
        if (animalCount < 1) {
            throw new InvalidPriorityException("Number of animals must be at least 1");
        }
        this.incidentId = incidentId.trim();
        this.animal = animal;
        this.condition = condition;
        this.location = location.trim();
        this.animalCount = animalCount;
        this.immediateDanger = immediateDanger;
        this.reporter = reporter;
    }

    public void setPriority(int score, PriorityLevel level) throws InvalidPriorityException {
        if (score < 0 || level == null) {
            throw new InvalidPriorityException("Invalid priority for incident " + incidentId);
        }
        this.priorityScore = score;
        this.priorityLevel = level;
    }

    public void setStatus(IncidentStatus status) { this.status = status; }
    public void setAssignedTeam(RescueTeam team) { this.assignedTeam = team; }
    public void setEnvironmentRisk(RiskLevel risk) { this.environmentRisk = risk; }
    public void setReportedAt(LocalDateTime reportedAt) { this.reportedAt = reportedAt; }
    public void addRequiredEquipment(Equipment item) { requiredEquipment.add(item); }

    public boolean isPending() {
        return status == IncidentStatus.PENDING_ASSIGNMENT;
    }

    public String getIncidentId() { return incidentId; }
    public Animal getAnimal() { return animal; }
    public IncidentCondition getCondition() { return condition; }
    public String getLocation() { return location; }
    public int getAnimalCount() { return animalCount; }
    public boolean isImmediateDanger() { return immediateDanger; }
    public Reporter getReporter() { return reporter; }
    public RiskLevel getEnvironmentRisk() { return environmentRisk; }
    public LocalDateTime getReportedAt() { return reportedAt; }
    public int getPriorityScore() { return priorityScore; }
    public PriorityLevel getPriorityLevel() { return priorityLevel; }
    public IncidentStatus getStatus() { return status; }
    public RescueTeam getAssignedTeam() { return assignedTeam; }
    public List<Equipment> getRequiredEquipment() {
        return Collections.unmodifiableList(requiredEquipment);
    }

    public String toCsvRow() {
        String equipment = requiredEquipment.stream()
                .map(Equipment::getName)
                .collect(Collectors.joining("|"));
        return String.join(",",
                incidentId,
                animal.getAnimalType().name(),
                condition.name(),
                clean(location),
                String.valueOf(animalCount),
                String.valueOf(immediateDanger),
                environmentRisk.name(),
                reportedAt.toString(),
                String.valueOf(priorityScore),
                priorityLevel.name(),
                status.name(),
                assignedTeam == null ? "" : assignedTeam.getTeamId(),
                reporter.getReporterType(),
                clean(reporter.getName()),
                clean(reporter.getContactNumber()),
                clean(reporter.getEmail()),
                clean(equipment));
    }

    private String clean(String text) {
        return text.replace(",", " ").replace("\n", " ").trim();
    }

    @Override
    public int compareTo(RescueIncident other) {
        int byLevel = this.priorityLevel.compareTo(other.priorityLevel); // CRITICAL has the lowest ordinal
        if (byLevel != 0) return byLevel;
        int byScore = Integer.compare(other.priorityScore, this.priorityScore);
        if (byScore != 0) return byScore;
        return this.reportedAt.compareTo(other.reportedAt);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RescueIncident)) return false;
        return incidentId.equals(((RescueIncident) o).incidentId);
    }

    @Override
    public int hashCode() { return incidentId.hashCode(); }

    @Override
    public String toString() {
        return incidentId + " | " + animal.getAnimalType() + " x" + animalCount + " | "
                + condition + " | " + location + " | " + priorityLevel
                + " (" + priorityScore + ") | " + status;
    }
}