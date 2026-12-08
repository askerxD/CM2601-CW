package rescue.ui;

import rescue.concurrent.ReportProcessor;
import rescue.enums.*;
import rescue.exception.*;
import rescue.factory.ReporterFactory;
import rescue.model.*;
import rescue.service.*;
import rescue.util.AppLogger;

import java.util.*;
import java.util.concurrent.*;

public class ConsoleMenu {

    private static class CancelledException extends RuntimeException {
    }

    private static class InputClosedException extends RuntimeException {
    }

    @FunctionalInterface
    private interface Action {
        void run() throws Exception;
    }

    private final Scanner in = new Scanner(System.in);
    private final IncidentManager incidentManager;
    private final TeamManager teamManager;
    private final RescueCoordinator coordinator;

    public ConsoleMenu(IncidentManager incidentManager, TeamManager teamManager,
                       RescueCoordinator coordinator) {
        this.incidentManager = incidentManager;
        this.teamManager = teamManager;
        this.coordinator = coordinator;
    }



    public void start() {
        System.out.println("  URBAN WILDLIFE RESCUE COORDINATION SYSTEM");
        System.out.println();
        System.out.println("Tip: type 'cancel' at any prompt to go back.");
        try {
            boolean running = true;
            while (running) {
                System.out.println("\nMAIN MENU");
                System.out.println("  1) Report an incident");
                System.out.println("  2) Check an incident's status");
                System.out.println("  3) Rescue coordinator menu");
                System.out.println("  4) Rescue team menu");
                System.out.println("  5) Simulate incoming reports (concurrency demo)");
                System.out.println("  0) Exit");
                switch (readRaw("Choose an option: ")) {
                    case "1": run(this::reportIncident); break;
                    case "2": run(() -> viewIncident(false)); break;
                    case "3": coordinatorMenu(); break;
                    case "4": rescueTeamMenu(); break;
                    case "5": run(this::simulateReports); break;
                    case "0": running = false; break;
                    default:
                        System.out.println("Invalid option. Enter a number from the menu.");
                }
            }
            System.out.println("Goodbye.");
            AppLogger.info("Application closed by user");
        } catch (InputClosedException e) {
            System.out.println("\nInput closed. Exiting.");
            AppLogger.info("Application closed: input stream ended");
        }
    }
    private void coordinatorMenu() {
        while (true) {
            System.out.println("\nRESCUE COORDINATOR MENU");
            System.out.println("  1) View pending incidents (highest priority first)");
            System.out.println("  2) Assign a rescue team");
            System.out.println("  3) Register a rescue team");
            System.out.println("  4) Update an incident's status");
            System.out.println("  5) View an incident (full details)");
            System.out.println("  6) View all rescue teams");
            System.out.println("  7) Recalculate priorities (concurrent)");
            System.out.println("  8) Find teams for all pending incidents (concurrent)");
            System.out.println("  9) Generate rescue report");
            System.out.println("  0) Back");
            switch (readRaw("Choose an option: ")) {
                case "1": run(this::viewPendingIncidents); break;
                case "2": run(this::assignTeam); break;
                case "3": run(this::registerTeam); break;
                case "4": run(this::updateIncidentStatus); break;
                case "5": run(() -> viewIncident(true)); break;
                case "6": run(this::viewAllTeams); break;
                case "7": run(this::recalculatePriorities); break;
                case "8": run(this::findTeamsForPending); break;
                case "9": run(this::generateReport); break;
                case "0": return;
                default: System.out.println("Invalid option. Enter a number from the menu.");
            }
        }
    }
    private void rescueTeamMenu() {
        RescueTeam team;
        try {
            team = teamManager.findTeam(askRequired("Enter your team ID: ").toUpperCase());
        } catch (CancelledException e) {
            return;
        } catch (InvalidTeamException e) {
            System.out.println(e.getMessage());
            return;
        }
        teamLoop(team);
    }

    private void teamLoop(RescueTeam team) {
        while (true) {
            System.out.println("\nRESCUE TEAM MENU - " + team);
            System.out.println("  1) View my assigned incidents");
            System.out.println("  2) Mark an incident as completed");
            System.out.println("  3) Set my team's availability");
            System.out.println("  0) Back");
            switch (readRaw("Choose an option: ")) {
                case "1": run(() -> viewAssigned(team)); break;
                case "2": run(() -> completeIncident(team)); break;
                case "3": run(() -> setAvailability(team)); break;
                case "0": return;
                default: System.out.println("Invalid option. Enter a number from the menu.");
            }
        }
    }
    private void run(Action action) {
        try {
            action.run();
        } catch (CancelledException e) {
            System.out.println("Cancelled. Returning to menu.");
        } catch (InputClosedException e) {
            throw e;
        } catch (RescueSystemException e) {
            System.out.println("Error: " + e.getMessage());
            AppLogger.warn(e.getClass().getSimpleName() + ": " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Operation interrupted.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Error: " + e.getMessage());
        } catch (Exception e) {
            System.out.println("Unexpected error: " + e);
            AppLogger.error("Unexpected error in menu action", e);
        }
    }
    private void registerTeam() throws Exception {
        System.out.println("\n=== Register a rescue team (type 'cancel' to abandon) ===");
        String id = askNewTeamId();
        List<AnimalType> categories = askAnimalTypes();
        List<RescueSkill> skills = askSkills();
        List<String> equipment = askList("Equipment, comma-separated (or Enter for none): ");
        int max = askInt("Maximum simultaneous incidents (1-10): ", 1, 10);

        RescueTeam team = new RescueTeam(id, categories, skills, max);
        int n = 1;
        do {
            String name = askRequired("Member " + n + " name: ");
            String role = askRequired("Member " + n + " role: ");
            team.addMember(new TeamMember(id + "-M" + n, name, role));
            n++;
        } while (askYesNo("Add another member?"));
        for (String item : equipment) {
            team.addEquipment(Equipment.fromName(item));
        }

        coordinator.registerTeam(team);
        System.out.println("\nTeam " + id + " registered and set to AVAILABLE.");
        AppLogger.info("Team registered via console: " + id);
    }
    private void updateIncidentStatus() throws Exception {
        String id = askRequired("Incident ID: ");
        RescueIncident incident = incidentManager.findIncident(id);
        System.out.println("  " + incident);
        System.out.println("  1) Completed");
        System.out.println("  2) Back to Pending Assignment (releases the team)");
        IncidentStatus status = askInt("New status: ", 1, 2) == 1
                ? IncidentStatus.COMPLETED : IncidentStatus.PENDING_ASSIGNMENT;
        if (incident.getStatus() == status) {
            System.out.println("Incident is already " + status.getLabel() + ".");
            return;
        }
        coordinator.updateIncidentStatus(incident.getIncidentId(), status);
        System.out.println("Incident " + incident.getIncidentId() + " is now " + status.getLabel() + ".");
    }

    private void viewAllTeams() {
        List<RescueTeam> teams = teamManager.getAllTeams();
        if (teams.isEmpty()) {
            System.out.println("No teams registered.");
            return;
        }
        System.out.println();
        for (RescueTeam t : teams) {
            System.out.println("  " + describeTeam(t));
            System.out.println("      members: " + t.getMembers());
        }
    }
    private void recalculatePriorities() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            int changed = incidentManager.recalculatePriorities(pool);
            System.out.println("Priorities recalculated concurrently. Changed: " + changed);
        } finally {
            pool.shutdown();
        }
        viewPendingIncidents();
    }

    private void findTeamsForPending() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        Map<String, List<RescueTeam>> matches;
        try {
            matches = incidentManager.findTeamsForPendingIncidents(pool);
        } finally {
            pool.shutdown();
        }
        if (matches.isEmpty()) {
            System.out.println("No pending incidents.");
            return;
        }
        System.out.println("\nSuggested teams (these are suggestions; availability is re-checked on assignment):");
        matches.forEach((id, teams) -> System.out.println("  " + id + " -> "
                + (teams.isEmpty() ? "no suitable team (stays Pending Assignment)" : teams)));
    }

    private void generateReport() throws Exception {
        String report = coordinator.generateReport();
        System.out.println("\n" + report);
        System.out.println("(A copy was saved in data/reports/)");
    }
    private void viewAssigned(RescueTeam team) {
        List<RescueIncident> assigned = incidentManager.getAssignedIncidents(team);
        if (assigned.isEmpty()) {
            System.out.println("No incidents currently assigned to " + team.getTeamId() + ".");
            return;
        }
        for (RescueIncident incident : assigned) {
            System.out.println();
            printIncidentDetails(incident, true);
        }
    }

    private void completeIncident(RescueTeam team) throws Exception {
        List<RescueIncident> assigned = incidentManager.getAssignedIncidents(team);
        if (assigned.isEmpty()) {
            System.out.println("No incidents currently assigned to " + team.getTeamId() + ".");
            return;
        }
        for (int i = 0; i < assigned.size(); i++) {
            System.out.println("  " + (i + 1) + ") " + assigned.get(i));
        }
        RescueIncident incident = pickIncident(assigned, "Incident number to mark completed: ", false);
        coordinator.updateIncidentStatus(incident.getIncidentId(), IncidentStatus.COMPLETED);
        System.out.println("Incident " + incident.getIncidentId() + " marked Completed. "
                + team);
    }

    private void setAvailability(RescueTeam team) throws Exception {
        System.out.println("  Current: " + team);
        System.out.println("  1) Available");
        System.out.println("  2) Unavailable");
        TeamStatus status = askInt("New status: ", 1, 2) == 1
                ? TeamStatus.AVAILABLE : TeamStatus.UNAVAILABLE;
        teamManager.updateTeamStatus(team.getTeamId(), status);
        System.out.println("Updated: " + team);
    }
    private void simulateReports() throws Exception {
        int n = askInt("How many reports to simulate (1-50): ", 1, 50);
        int consumers = 3;
        int before = incidentManager.getAllIncidents().size();

        BlockingQueue<String> queue = new LinkedBlockingQueue<>();
        ExecutorService pool = Executors.newFixedThreadPool(consumers);
        List<ReportProcessor> processors = new ArrayList<>();
        try {
            for (int i = 0; i < consumers; i++) {
                ReportProcessor p = new ReportProcessor(queue, incidentManager);
                processors.add(p);
                pool.execute(p);
            }

            String[] animals = {"bird", "reptile", "mammal"};
            String[] conditions = {"injured", "trapped", "displaced", "abandoned"};
            String[] risks = {"LOW", "MEDIUM", "HIGH"};
            Random random = new Random();
            for (int i = 1; i <= n; i++) {
                queue.put(animals[random.nextInt(3)] + ";" + conditions[random.nextInt(4)]
                        + ";Simulated Street " + i + ";" + (1 + random.nextInt(4)) + ";"
                        + (random.nextBoolean() ? "yes" : "no") + ";" + risks[random.nextInt(3)]
                        + ";Animal Carrier;PUBLIC;Simulated Reporter " + i + ";"
                        + String.format("077%07d", i) + ";");
            }
            // two deliberately invalid reports to show errors are handled without stopping threads
            queue.put("dragon;injured;Nowhere;1;no;LOW;;PUBLIC;Invalid Animal;0770000001;");
            queue.put("bird;injured;;1;no;LOW;;PUBLIC;Missing Location;0770000002;");
            for (int i = 0; i < consumers; i++) {
                queue.put(ReportProcessor.STOP_SIGNAL);
            }

            pool.shutdown();
            if (!pool.awaitTermination(30, TimeUnit.SECONDS)) {
                System.out.println("Warning: processing did not finish within 30 seconds.");
            }
        } finally {
            pool.shutdownNow();     // no-op if already finished; interrupts stragglers
        }

        int ok = 0;
        int bad = 0;
        for (ReportProcessor p : processors) {
            ok += p.getProcessedCount();
            bad += p.getFailedCount();
        }
        System.out.println("\nSimulation finished with " + consumers + " consumer threads.");
        System.out.println("  Reports submitted: " + (n + 2) + " (including 2 invalid)");
        System.out.println("  Processed: " + ok + "   Rejected: " + bad);
        System.out.println("  New incidents: " + (incidentManager.getAllIncidents().size() - before));
        System.out.println("  See logs/rescue.log for the thread-by-thread activity.");
    }
    private void printIncidentDetails(RescueIncident i, boolean showReporter) {
        String equipment = i.getRequiredEquipment().stream()
                .map(Equipment::getName).collect(Collectors.joining(", "));
        System.out.println("  Incident ID:      " + i.getIncidentId());
        System.out.println("  Animal:           " + i.getAnimal().getAnimalType() + " x" + i.getAnimalCount());
        System.out.println("  Condition:        " + i.getCondition());
        System.out.println("  Location:         " + i.getLocation());
        System.out.println("  Immediate danger: " + (i.isImmediateDanger() ? "Yes" : "No"));
        System.out.println("  Environment risk: " + i.getEnvironmentRisk());
        System.out.println("  Requirements:     " + (equipment.isEmpty() ? "None" : equipment));
        System.out.println("  Priority:         " + i.getPriorityLevel() + " (score " + i.getPriorityScore() + ")");
        System.out.println("  Status:           " + i.getStatus().getLabel());
        System.out.println("  Assigned team:    "
                + (i.getAssignedTeam() == null ? "None" : i.getAssignedTeam().getTeamId()));
        System.out.println("  Reported at:      " + i.getReportedAt());
        if (showReporter) {
            Reporter r = i.getReporter();
            System.out.println("  Reporter:         " + r.getName() + " (" + r.getReporterType() + "), "
                    + r.getContactNumber() + (r.getEmail().isEmpty() ? "" : ", " + r.getEmail()));
        }
    }

    private String describeTeam(RescueTeam t) {
        return t + " | handles " + t.getAnimalCategories() + " | skills " + t.getSkills()
                + " | equipment " + t.getEquipment();
    }

    private RescueIncident pickIncident(List<RescueIncident> list, String prompt, boolean enterPicksFirst) {
        while (true) {
            String s = ask(prompt);
            if (s.isEmpty() && enterPicksFirst) {
                return list.get(0);
            }
            try {
                int n = Integer.parseInt(s);
                if (n >= 1 && n <= list.size()) {
                    return list.get(n - 1);
                }
            } catch (NumberFormatException e) {
                // not a number: fall through to the error message
            }
            System.out.println("  Enter a number from the list.");
        }
    }

    // Accepts a list number or a team ID. Returns null (after printing why) if neither matches.
    private RescueTeam resolveTeam(String input, List<RescueTeam> suitable) {
        try {
            int n = Integer.parseInt(input);
            if (n >= 1 && n <= suitable.size()) {
                return suitable.get(n - 1);
            }
            System.out.println("  There is no team number " + n + " in the list.");
            return null;
        } catch (NumberFormatException e) {
            // not a number, so treat it as a team ID
        }
        try {
            return teamManager.findTeam(input.toUpperCase());
        } catch (InvalidTeamException e) {
            System.out.println("  " + e.getMessage());
            return null;
        }
    }
}