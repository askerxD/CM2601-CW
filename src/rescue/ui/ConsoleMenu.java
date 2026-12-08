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
import java.util.stream.Collectors;

public class ConsoleMenu {

    private static class CancelledException extends RuntimeException { }
    private static class InputClosedException extends RuntimeException { }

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

    // Central error handling: one place turns every exception into a readable message.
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



    private void reportIncident() throws Exception {
        System.out.println("\n=== Report an incident (type 'cancel' to abandon) ===");
        AnimalType animalType = askAnimalType();
        IncidentCondition condition = askEnum("Condition of the animal(s):", IncidentCondition.values());
        String location = askRequired("Approximate location: ");
        int count = askInt("Number of animals involved (1-999): ", 1, 999);
        boolean danger = askYesNo("Is there immediate danger?");
        RiskLevel risk = askEnum("Environmental risk at the location (e.g. busy road = HIGH):",
                RiskLevel.values());
        List<String> equipment = askList(
                "Special requirements, comma-separated (e.g. climbing gear, animal carrier), or Enter for none: ");
        Reporter reporter = askReporter();

        RescueIncident incident = incidentManager.reportIncident(animalType.name(),
                condition.name(), location, count, danger, risk, equipment, reporter);

        System.out.println("\nIncident reported successfully.");
        System.out.println("  Your incident ID: " + incident.getIncidentId());
        System.out.println("  Priority: " + incident.getPriorityLevel()
                + " (score " + incident.getPriorityScore() + ")");
        System.out.println("  Status: " + incident.getStatus().getLabel());
        AppLogger.info("Incident reported via console: " + incident.getIncidentId());
    }

    private void viewIncident(boolean showReporter) {
        String id = askRequired("Incident ID (e.g. INC-001): ");
        RescueIncident incident = incidentManager.findIncident(id);   // throws if not found
        System.out.println();
        printIncidentDetails(incident, showReporter);
    }



    private void viewPendingIncidents() {
        List<RescueIncident> pending = coordinator.viewPendingIncidents();
        if (pending.isEmpty()) {
            System.out.println("No pending incidents.");
            return;
        }
        System.out.println("\nPending incidents (" + pending.size() + "), highest priority first:");
        pending.forEach(i -> System.out.println("  " + i));
    }

    private void assignTeam() throws Exception {
        List<RescueIncident> pending = coordinator.viewPendingIncidents();
        if (pending.isEmpty()) {
            System.out.println("No pending incidents to assign.");
            return;
        }
        System.out.println("\nPending incidents (highest priority first):");
        for (int i = 0; i < pending.size(); i++) {
            System.out.println("  " + (i + 1) + ") " + pending.get(i));
        }
        RescueIncident incident = pickIncident(pending,
                "Select an incident number, or press Enter for the highest priority: ", true);
        System.out.println();
        printIncidentDetails(incident, false);

        while (true) {
            List<RescueTeam> suitable = coordinator.findSuitableTeams(incident);
            if (suitable.isEmpty()) {
                System.out.println("\nNo suitable team is available. Incident "
                        + incident.getIncidentId() + " remains Pending Assignment.");
                AppLogger.info("No suitable team for " + incident.getIncidentId());
                return;
            }
            System.out.println("\nSuitable teams (least busy first):");
            for (int i = 0; i < suitable.size(); i++) {
                System.out.println("  " + (i + 1) + ") " + describeTeam(suitable.get(i)));
            }
            String input = ask("Select a team number, or type a team ID to choose another team: ");
            RescueTeam team = resolveTeam(input, suitable);
            if (team == null) {
                continue;
            }

            Animal animal = incident.getAnimal();
            if (!team.canHandle(animal.getAnimalType())) {
                System.out.println("  Team " + team.getTeamId() + " does not handle "
                        + animal.getAnimalType() + ". Choose another team.");
                continue;
            }
            if (!team.hasSkills(animal.getRequiredSkills())
                    && !askYesNo("  Warning: team " + team.getTeamId()
                    + " lacks required skills " + animal.getRequiredSkills() + ". Assign anyway?")) {
                continue;
            }

            try {
                coordinator.assignTeam(incident, team);
                System.out.println("\nTeam " + team.getTeamId() + " assigned to incident "
                        + incident.getIncidentId() + ".");
                System.out.println("  " + team);
                AppLogger.info("Assigned " + team.getTeamId() + " to " + incident.getIncidentId());
                return;
            } catch (TeamUnavailableException | MissingEquipmentException e) {
                System.out.println("\nAssignment rejected: " + e.getMessage());
                AppLogger.warn("Assignment rejected: " + e.getMessage());
                if (!askYesNo("Pick another team?")) {
                    System.out.println("Incident " + incident.getIncidentId()
                            + " remains Pending Assignment.");
                    return;
                }
            }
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



    private String readRaw(String prompt) {
        System.out.print(prompt);
        if (!in.hasNextLine()) {
            throw new InputClosedException();
        }
        return in.nextLine().trim();
    }

    private String ask(String prompt) {
        String s = readRaw(prompt);
        if (s.equalsIgnoreCase("cancel")) {
            throw new CancelledException();
        }
        return s;
    }

    private String askRequired(String prompt) {
        while (true) {
            String s = ask(prompt);
            if (!s.isEmpty()) {
                return s;
            }
            System.out.println("  This field is required.");
        }
    }

    private int askInt(String prompt, int min, int max) {
        while (true) {
            String s = ask(prompt);
            try {
                int value = Integer.parseInt(s);
                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException e) {
            }
            System.out.println("  Enter a whole number between " + min + " and " + max + ".");
        }
    }

    private boolean askYesNo(String prompt) {
        while (true) {
            String s = ask(prompt + " (y/n): ").toLowerCase();
            if (s.equals("y") || s.equals("yes")) return true;
            if (s.equals("n") || s.equals("no")) return false;
            System.out.println("  Please answer y or n.");
        }
    }

    private <T extends Enum<T>> T askEnum(String title, T[] options) {
        System.out.println(title);
        for (int i = 0; i < options.length; i++) {
            System.out.println("  " + (i + 1) + ") " + options[i].name());
        }
        while (true) {
            String s = ask("Choose (number or name): ");
            try {
                int n = Integer.parseInt(s);
                if (n >= 1 && n <= options.length) {
                    return options[n - 1];
                }
            } catch (NumberFormatException e) {
                for (T option : options) {
                    if (option.name().equalsIgnoreCase(s.replace(' ', '_'))) {
                        return option;
                    }
                }
            }
            System.out.println("  Invalid choice. Try again.");
        }
    }

    private List<String> askList(String prompt) {
        List<String> items = new ArrayList<>();
        for (String part : ask(prompt).split(",")) {
            String item = part.replace("|", " ").trim();   // '|' is the CSV list separator
            if (!item.isEmpty()) {
                items.add(item);
            }
        }
        return items;
    }

    private AnimalType askAnimalType() {
        while (true) {
            String s = askRequired("Animal type (bird / reptile / mammal): ");
            try {
                return AnimalType.fromString(s);
            } catch (InvalidAnimalTypeException e) {
                System.out.println("  " + e.getMessage() + ". Please enter bird, reptile or mammal.");
            }
        }
    }

    private List<AnimalType> askAnimalTypes() {
        while (true) {
            String s = askRequired("Animal categories, comma-separated (bird, reptile, mammal): ");
            List<AnimalType> result = new ArrayList<>();
            try {
                for (String part : s.split(",")) {
                    if (!part.isBlank()) {
                        AnimalType type = AnimalType.fromString(part);
                        if (!result.contains(type)) {
                            result.add(type);
                        }
                    }
                }
                if (!result.isEmpty()) {
                    return result;
                }
                System.out.println("  Enter at least one category.");
            } catch (InvalidAnimalTypeException e) {
                System.out.println("  " + e.getMessage());
            }
        }
    }

    private List<RescueSkill> askSkills() {
        while (true) {
            String s = askRequired("Rescue skills, comma-separated " + Arrays.toString(RescueSkill.values()) + ": ");
            List<RescueSkill> result = new ArrayList<>();
            try {
                for (String part : s.split(",")) {
                    if (!part.isBlank()) {
                        RescueSkill skill = RescueSkill.fromString(part);
                        if (!result.contains(skill)) {
                            result.add(skill);
                        }
                    }
                }
                if (!result.isEmpty()) {
                    return result;
                }
                System.out.println("  Enter at least one skill.");
            } catch (IllegalArgumentException e) {
                System.out.println("  " + e.getMessage());
            }
        }
    }

    private String askNewTeamId() {
        while (true) {
            String id = askRequired("Team ID (letters, digits, - or _): ").toUpperCase();
            if (!id.matches("[A-Z0-9_-]{1,20}")) {
                System.out.println("  Use only letters, digits, '-' or '_' (max 20 characters).");
                continue;
            }
            try {
                teamManager.findTeam(id);
                System.out.println("  Team ID " + id + " already exists. Choose another.");
            } catch (InvalidTeamException e) {
                return id;      // not found, so the ID is free
            }
        }
    }

    private Reporter askReporter() {
        System.out.println("Your details");
        int type = askInt("  1) Member of the public   2) Organisation staff: ", 1, 2);
        String name = askRequired("  Your name: ");
        String contact = askContact("  Contact number: ");
        String email = askEmail("  Email (optional): ");
        return ReporterFactory.create(type == 1 ? "PUBLIC" : "STAFF", name, contact, email);
    }

    private String askContact(String prompt) {
        while (true) {
            String s = askRequired(prompt);
            if (s.matches("[0-9+() -]{7,15}")) {
                return s;
            }
            System.out.println("  Enter a valid phone number, e.g. 0771234567.");
        }
    }

    private String askEmail(String prompt) {
        while (true) {
            String s = ask(prompt);
            if (s.isEmpty() || s.matches("[^@\\s,;]+@[^@\\s,;]+\\.[^@\\s,;]+")) {
                return s;
            }
            System.out.println("  Enter a valid email address or leave blank.");
        }
    }
}