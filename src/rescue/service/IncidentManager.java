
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

import rescue.concurrent.PriorityTask;
import rescue.concurrent.TeamSearchTask;
import rescue.util.AppLogger;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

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

    public int recalculatePriorities(ExecutorService executor)
            throws InterruptedException, FileOperationException {
        List<RescueIncident> pending = getPendingIncidents();
        List<PriorityTask> tasks = new ArrayList<>();
        for (RescueIncident incident : pending) {
            tasks.add(new PriorityTask(incident, priorityCalculator));
        }
        List<Future<Integer>> results = executor.invokeAll(tasks);   // waits for all tasks

        int changed = 0;
        for (int i = 0; i < pending.size(); i++) {
            RescueIncident incident = pending.get(i);
            try {
                int score = results.get(i).get();
                PriorityLevel level = priorityCalculator.classify(score);
                if (score != incident.getPriorityScore() || level != incident.getPriorityLevel()) {
                    incident.setPriority(score, level);
                    changed++;
                }
            } catch (ExecutionException | InvalidPriorityException e) {
                AppLogger.warn("Priority recalculation failed for "
                        + incident.getIncidentId() + ": " + e.getMessage());
            }
        }
        if (changed > 0) {
            synchronized (saveLock) {
                fileManager.saveAssignments(getAllIncidents());
            }
        }
        AppLogger.info("Priority recalculation finished: " + changed + " changed");
        return changed;
    }

    public  Map<String, List<RescueTeam>> findTeamsForPendingIncidents(ExecutorService executor)
            throws InterruptedException {
        List<RescueIncident> pending = getPendingIncidents();
        List<RescueTeam> teams = teamManager.getAllTeams();
        List<TeamSearchTask> tasks = new ArrayList<>();
        for (RescueIncident incident : pending) {
            tasks.add(new TeamSearchTask(incident, teams, teamMatcher));
        }
        List<Future<List<RescueTeam>>> results = executor.invokeAll(tasks);

        Map<String, List<RescueTeam>> matches = new LinkedHashMap<>();
        for (int i = 0; i < pending.size(); i++) {
            String id = pending.get(i).getIncidentId();
            try {
                matches.put(id, results.get(i).get());
            } catch (ExecutionException e) {
                AppLogger.warn("Team search failed for " + id + ": " + e.getMessage());
                matches.put(id, new ArrayList<>());
            }
        }
        return matches;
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

    public void updateStatus(String id, IncidentStatus newStatus)
            throws FileOperationException {

        if (newStatus == IncidentStatus.ASSIGNED) {
            throw new IllegalArgumentException(
                    "Use assignTeam() to assign an incident");
        }

        synchronized (saveLock) {

            RescueIncident incident = findIncident(id);

            IncidentStatus oldStatus = incident.getStatus();

            RescueTeam team = incident.getAssignedTeam();

            if (newStatus == oldStatus) {
                return;
            }

            if (team != null) {
                team.releaseIncident(incident);
            }

            if (newStatus == IncidentStatus.PENDING_ASSIGNMENT) {
                incident.setAssignedTeam(null);
            }

            incident.setStatus(newStatus);

            try {
                fileManager.saveAssignments(getAllIncidents());

            } catch (FileOperationException e) {

                incident.setStatus(oldStatus);

                incident.setAssignedTeam(team);

                if (oldStatus == IncidentStatus.ASSIGNED && team != null) {
                    team.restoreIncident(incident);
                }

                throw e;
            }
        }
    }

    public String generateReport() throws FileOperationException {

        List<RescueIncident> all = getAllIncidents();

        List<RescueIncident> completed = new ArrayList<>();
        List<RescueIncident> assigned = new ArrayList<>();

        List<RescueIncident> pending = getPendingIncidents();

        for (RescueIncident i : all) {

            if (i.getStatus() == IncidentStatus.COMPLETED) {
                completed.add(i);

            } else if (i.getStatus() == IncidentStatus.ASSIGNED) {
                assigned.add(i);
            }
        }

        StringBuilder sb = new StringBuilder();

        sb.append("URBAN WILDLIFE RESCUE REPORT\n");
        sb.append("Generated: ").append(LocalDateTime.now()).append("\n");
        sb.append("Total incidents: ").append(all.size()).append("\n\n");

        appendSection(sb, "COMPLETED INCIDENTS", completed);

        appendSection(sb, "ASSIGNED (IN PROGRESS) INCIDENTS", assigned);

        appendSection(sb, "PENDING INCIDENTS (highest priority first)", pending);

        String report = sb.toString();

        fileManager.writeReport(report);

        return report;
    }

    private void appendSection(
            StringBuilder sb, String title, List<RescueIncident> list) {

        sb.append("--- ")
                .append(title)
                .append(" (")
                .append(list.size())
                .append(") ---\n");

        if (list.isEmpty()) {
            sb.append("None\n");
        }

        for (RescueIncident i : list) {

            sb.append(i);

            if (i.getAssignedTeam() != null) {
                sb.append(" | Team ")
                        .append(i.getAssignedTeam().getTeamId());
            }

            sb.append("\n");
        }

        sb.append("\n");
    }

    private int numericPart(String id) {

        if (id.startsWith("INC-")) {

            try {
                return Integer.parseInt(id.substring(4));

            } catch (NumberFormatException e) {
                return 0;
            }
        }

        return 0;
    }

    public TeamManager getTeamManager() {
        return teamManager;
    }

    public PriorityCalculator getPriorityCalculator() {
        return priorityCalculator;
    }

    public TeamMatcher getTeamMatcher() {
        return teamMatcher;
    }

    public List<RescueIncident> getAssignedIncidents(RescueTeam team) {
        return getAllIncidents().stream()
                .filter(i -> i.getStatus() == IncidentStatus.ASSIGNED && i.getAssignedTeam() == team)
                .sorted()
                .collect(Collectors.toList());
    }
}
