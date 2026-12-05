
package rescue.service;

import rescue.enums.*;
import rescue.exception.*;
import rescue.factory.AnimalFactory;
import rescue.io.FileManager;
import rescue.model.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class IncidentManager {

    private final Map<String, RescueIncident> incidents = new ConcurrentHashMap<>();
    private final AtomicInteger idCounter = new AtomicInteger(0);
    private final Object saveLock = new Object();

    private final FileManager fileManager;
    private final TeamManager teamManager;
    private final PriorityCalculator priorityCalculator;
    private final TeamMatcher teamMatcher;

    private final AnimalFactory animalFactory = new AnimalFactory();

    public IncidentManager(FileManager fileManager, TeamManager teamManager,
                           PriorityCalculator priorityCalculator, TeamMatcher teamMatcher) {

        this.fileManager = fileManager;
        this.teamManager = teamManager;
        this.priorityCalculator = priorityCalculator;
        this.teamMatcher = teamMatcher;
    }

    public void loadIncidents()
            throws FileOperationException, InvalidCsvDataException, DuplicateIncidentException {

        List<RescueIncident> loaded =
                fileManager.loadIncidents(teamManager.getTeamMap());

        incidents.clear();

        int highest = 0;

        for (RescueIncident incident : loaded) {

            incidents.put(incident.getIncidentId(), incident);

            int number = numericPart(incident.getIncidentId());

            if (number > highest) {
                highest = number;
            }
        }

        idCounter.set(highest);
    }

    public String generateIncidentId() {

        String id;

        do {
            id = String.format("INC-%03d", idCounter.incrementAndGet());

        } while (incidents.containsKey(id));

        return id;
    }

    public RescueIncident reportIncident(
            String animalType, String condition, String location,
            int count, boolean danger, RiskLevel risk,
            List<String> requiredEquipment, Reporter reporter)
            throws InvalidAnimalTypeException, MissingLocationException,
            InvalidPriorityException, DuplicateIncidentException,
            FileOperationException {

        Animal animal = animalFactory.createAnimal(animalType);

        IncidentCondition cond;

        try {
            cond = IncidentCondition.fromString(condition);
        } catch (IllegalArgumentException e) {
            throw new InvalidPriorityException(e.getMessage());
        }

        if (location == null || location.isBlank()) {
            throw new MissingLocationException("Location is required");
        }

        if (count < 1) {
            throw new InvalidPriorityException(
                    "Number of animals must be at least 1");
        }

        RescueIncident incident = new RescueIncident(
                generateIncidentId(),
                animal,
                cond,
                location,
                count,
                danger,
                reporter
        );

        if (risk == null) {
            incident.setEnvironmentRisk(RiskLevel.LOW);
        } else {
            incident.setEnvironmentRisk(risk);
        }

        incident.setReportedAt(LocalDateTime.now());

        if (requiredEquipment != null) {

            for (String name : requiredEquipment) {

                if (name != null && !name.isBlank()) {
                    incident.addRequiredEquipment(Equipment.fromName(name));
                }
            }
        }

        int score = priorityCalculator.calculateScore(incident);

        PriorityLevel level = priorityCalculator.classify(score);

        incident.setPriority(score, level);

        synchronized (saveLock) {

            if (incidents.putIfAbsent(
                    incident.getIncidentId(), incident) != null) {

                throw new DuplicateIncidentException(
                        "Incident ID already exists: "
                                + incident.getIncidentId());
            }

            try {
                fileManager.saveIncident(incident);

            } catch (FileOperationException e) {

                incidents.remove(incident.getIncidentId());

                throw e;
            }
        }

        return incident;
    }

    public List<RescueIncident> getPendingIncidents() {

        List<RescueIncident> pending = new ArrayList<>();

        for (RescueIncident incident : incidents.values()) {

            if (incident.isPending()) {
                pending.add(incident);
            }
        }

        Collections.sort(pending);

        return pending;
    }

    public List<RescueIncident> getAllIncidents() {

        List<RescueIncident> all = new ArrayList<>(incidents.values());

        all.sort(Comparator.comparing(RescueIncident::getIncidentId));

        return all;
    }

    public RescueIncident findIncident(String id) {

        RescueIncident incident = null;

        if (id != null) {
            incident = incidents.get(id.trim().toUpperCase());
        }

        if (incident == null) {
            throw new IllegalArgumentException(
                    "No incident found with ID: " + id);
        }

        return incident;
    }

    public List<RescueTeam> findSuitableTeams(RescueIncident incident) {

        return teamMatcher.findSuitableTeams(
                incident, teamManager.getAllTeams());
    }

    public void assignTeam(RescueIncident incident, RescueTeam team)
            throws TeamUnavailableException, MissingEquipmentException,
            FileOperationException {

        teamManager.assign(incident, team);

        synchronized (saveLock) {

            try {
                fileManager.saveAssignments(getAllIncidents());

            } catch (FileOperationException e) {

                team.releaseIncident(incident);

                incident.setAssignedTeam(null);

                incident.setStatus(IncidentStatus.PENDING_ASSIGNMENT);

                throw e;
            }
        }
    }

}
