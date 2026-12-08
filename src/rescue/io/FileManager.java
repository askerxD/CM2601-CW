
package rescue.io;

import rescue.enums.*;
import rescue.exception.*;
import rescue.factory.AnimalFactory;
import rescue.model.*;
import rescue.factory.ReporterFactory;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.*;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class FileManager {

    private static final String INCIDENT_HEADER =
            "incidentId,animalType,condition,location,animalCount,immediateDanger,"
                    + "environmentRisk,reportedAt,priorityScore,priorityLevel,status,assignedTeamId,"
                    + "reporterType,reporterName,reporterContact,reporterEmail,requiredEquipment";

    private static final String TEAM_HEADER =
            "teamId,animalCategories,skills,equipment,maxIncidents,status,members";

    private static final int INCIDENT_COLUMNS = 17;
    private static final int TEAM_COLUMNS = 7;
    private static final String REPORT_DIR = "data/reports";

    private final String incidentFile;
    private final String teamFile;

    private final AnimalFactory animalFactory = new AnimalFactory();

    public FileManager(String incidentFile, String teamFile) {
        this.incidentFile = incidentFile;
        this.teamFile = teamFile;
    }

    public synchronized List<RescueTeam> loadTeams()
            throws FileOperationException, InvalidCsvDataException {

        Path path = Paths.get(teamFile);

        if (!Files.exists(path)) {
            throw new FileOperationException("Team file not found: " + teamFile);
        }

        List<String> lines = readLines(path);
        List<RescueTeam> teams = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();

        for (int i = 0; i < lines.size(); i++) {

            String line = lines.get(i);

            if (isSkippable(line, "teamId")) {
                continue;
            }

            RescueTeam team;

            try {
                team = parseTeam(line);
            } catch (RescueSystemException | IllegalArgumentException | DateTimeException e) {
                throw rowError(teamFile, i + 1, e);
            }

            if (seenIds.contains(team.getTeamId())) {
                throw new InvalidCsvDataException(
                        location(teamFile, i + 1) + "duplicate team ID " + team.getTeamId());
            }

            seenIds.add(team.getTeamId());
            teams.add(team);
        }

        return teams;
    }

    public synchronized List<RescueIncident> loadIncidents(Map<String, RescueTeam> teams)
            throws FileOperationException, InvalidCsvDataException, DuplicateIncidentException {

        Path path = Paths.get(incidentFile);
        List<RescueIncident> incidents = new ArrayList<>();

        if (!Files.exists(path)) {
            return incidents;
        }

        List<String> lines = readLines(path);
        Set<String> seenIds = new HashSet<>();

        for (int i = 0; i < lines.size(); i++) {

            String line = lines.get(i);

            if (isSkippable(line, "incidentId")) {
                continue;
            }

            RescueIncident incident;

            try {
                incident = parseIncident(line, teams);
            } catch (RescueSystemException | IllegalArgumentException | DateTimeException e) {
                throw rowError(incidentFile, i + 1, e);
            }

            if (seenIds.contains(incident.getIncidentId())) {
                throw new DuplicateIncidentException(
                        location(incidentFile, i + 1)
                                + "duplicate incident ID " + incident.getIncidentId());
            }

            seenIds.add(incident.getIncidentId());
            incidents.add(incident);
        }

        return incidents;
    }

    public synchronized void saveIncident(RescueIncident incident)
            throws FileOperationException {

        appendLine(
                Paths.get(incidentFile),
                INCIDENT_HEADER,
                incident.toCsvRow(),
                "Could not save incident " + incident.getIncidentId()
        );
    }

    public synchronized void saveAssignments(List<RescueIncident> incidents)
            throws FileOperationException {

        Path path = Paths.get(incidentFile);
        Path temp = Paths.get(incidentFile + ".tmp");

        try {
            createParentDirectories(path);

            try (BufferedWriter w = Files.newBufferedWriter(temp)) {

                w.write(INCIDENT_HEADER);
                w.newLine();

                for (RescueIncident i : incidents) {
                    w.write(i.toCsvRow());
                    w.newLine();
                }
            }

            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);

        } catch (IOException e) {
            throw new FileOperationException(
                    "Could not save incident assignments", e);
        }
    }

    public synchronized void saveTeam(RescueTeam team)
            throws FileOperationException {

        appendLine(
                Paths.get(teamFile),
                TEAM_HEADER,
                teamToCsvRow(team),
                "Could not save team " + team.getTeamId()
        );
    }

    public synchronized void writeReport(String text)
            throws FileOperationException {

        String stamp = LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));

        Path path = Paths.get(REPORT_DIR, "rescue_report_" + stamp + ".txt");

        try {
            createParentDirectories(path);
            Files.writeString(path, text);

        } catch (IOException e) {
            throw new FileOperationException(
                    "Could not write report to " + path, e);
        }
    }

    private RescueTeam parseTeam(String line) throws RescueSystemException {

        String[] c = line.split(",", -1);

        if (c.length != TEAM_COLUMNS) {
            throw new InvalidCsvDataException(
                    "expected " + TEAM_COLUMNS + " columns but found " + c.length);
        }

        List<AnimalType> categories = new ArrayList<>();

        for (String s : splitList(c[1])) {
            categories.add(AnimalType.fromString(s));
        }

        List<RescueSkill> skills = new ArrayList<>();

        for (String s : splitList(c[2])) {
            skills.add(RescueSkill.fromString(s));
        }

        int max = Integer.parseInt(c[4].trim());

        RescueTeam team = new RescueTeam(c[0], categories, skills, max);

        for (String name : splitList(c[3])) {
            team.addEquipment(toEquipment(name));
        }

        List<String> members = splitList(c[6]);

        if (members.isEmpty()) {
            throw new InvalidTeamException(
                    "Team " + c[0].trim() + " has no members");
        }

        for (String m : members) {

            String[] parts = m.split(":");

            if (parts.length != 3) {
                throw new InvalidTeamException(
                        "Invalid member '" + m + "' (expected id:name:role)");
            }

            team.addMember(new TeamMember(
                    parts[0].trim(),
                    parts[1],
                    parts[2].trim()
            ));
        }

        if (TeamStatus.fromString(c[5]) == TeamStatus.UNAVAILABLE) {
            team.setStatus(TeamStatus.UNAVAILABLE);
        }

        return team;
    }

    private RescueIncident parseIncident(String line, Map<String, RescueTeam> teams)
            throws RescueSystemException {

        String[] c = line.split(",", -1);

        if (c.length != INCIDENT_COLUMNS) {
            throw new InvalidCsvDataException(
                    "expected " + INCIDENT_COLUMNS + " columns but found " + c.length);
        }

        Animal animal = animalFactory.createAnimal(c[1]);

        IncidentCondition condition = IncidentCondition.fromString(c[2]);

        int count = Integer.parseInt(c[4].trim());

        boolean danger = parseBoolean(c[5]);

        Reporter reporter = ReporterFactory.create(c[12], c[13], c[14], c[15]);

        RescueIncident incident = new RescueIncident(
                c[0], animal, condition, c[3], count, danger, reporter);

        incident.setEnvironmentRisk(RiskLevel.fromString(c[6]));

        incident.setReportedAt(LocalDateTime.parse(c[7].trim()));

        incident.setPriority(
                Integer.parseInt(c[8].trim()),
                PriorityLevel.fromString(c[9])
        );

        IncidentStatus status = IncidentStatus.fromString(c[10]);

        incident.setStatus(status);

        for (String name : splitList(c[16])) {
            incident.addRequiredEquipment(toEquipment(name));
        }

        String teamId = c[11].trim();

        if (!teamId.isEmpty()) {

            RescueTeam team = teams.get(teamId);

            if (team == null) {
                throw new InvalidCsvDataException(
                        "unknown team ID '" + teamId + "'");
            }

            incident.setAssignedTeam(team);

            if (status == IncidentStatus.ASSIGNED) {
                team.restoreIncident(incident);
            }

        } else if (status == IncidentStatus.ASSIGNED) {

            throw new InvalidCsvDataException(
                    "incident is ASSIGNED but has no team ID");
        }

        return incident;
    }

//    private Reporter buildReporter(
//            String type, String name, String contact, String email) {
//
//        switch (type.trim().toUpperCase()) {
//
//            case "PUBLIC":
//                return new PublicMember(name, contact, email);
//
//            case "STAFF":
//                return new StaffMember(name, contact, email, "UNKNOWN");
//
//            default:
//                throw new IllegalArgumentException(
//                        "Invalid reporter type: " + type);
//        }
//    }

    private boolean parseBoolean(String text) {

        String t = text.trim().toLowerCase();

        if (t.equals("true")) {
            return true;
        }

        if (t.equals("false")) {
            return false;
        }

        throw new IllegalArgumentException(
                "Invalid yes/no value: " + text);
    }

    private String teamToCsvRow(RescueTeam t) {

        StringJoiner categories = new StringJoiner("|");

        t.getAnimalCategories().forEach(a -> categories.add(a.name()));

        StringJoiner skills = new StringJoiner("|");

        t.getSkills().forEach(s -> skills.add(s.name()));

        StringJoiner equipment = new StringJoiner("|");

        t.getEquipment().forEach(e -> equipment.add(clean(e.getName())));

        StringJoiner members = new StringJoiner("|");

        t.getMembers().forEach(m -> members.add(
                clean(m.getMemberId()) + ":"
                        + clean(m.getName()) + ":"
                        + clean(m.getRole())
        ));

        return String.join(",",
                t.getTeamId(),
                categories.toString(),
                skills.toString(),
                equipment.toString(),
                String.valueOf(t.getMaxIncidents()),
                t.getStatus().name(),
                members.toString()
        );
    }

    private Equipment toEquipment(String name) {

        String id = "EQ-" + name.trim().toUpperCase().replace(' ', '_');

        return new Equipment(id, name);
    }

    private List<String> splitList(String cell) {

        List<String> result = new ArrayList<>();

        if (cell == null || cell.isBlank()) {
            return result;
        }

        String[] parts = cell.split("\\|");

        for (String part : parts) {
            if (!part.isBlank()) {
                result.add(part.trim());
            }
        }

        return result;
    }

    private boolean isSkippable(String line, String headerStart) {

        String t = line.trim();

        return t.isEmpty() || t.startsWith("#") || t.startsWith(headerStart);
    }

    private List<String> readLines(Path path) throws FileOperationException {

        try {
            return Files.readAllLines(path);

        } catch (IOException e) {
            throw new FileOperationException(
                    "Could not read file " + path, e);
        }
    }

    private void appendLine(
            Path path, String header, String row, String errorMessage)
            throws FileOperationException {

        try {
            createParentDirectories(path);

            boolean isNew = !Files.exists(path) || Files.size(path) == 0;

            try (BufferedWriter w = Files.newBufferedWriter(
                    path,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND)) {

                if (isNew) {
                    w.write(header);
                    w.newLine();
                }

                w.write(row);
                w.newLine();
            }

        } catch (IOException e) {
            throw new FileOperationException(errorMessage, e);
        }
    }

    private void createParentDirectories(Path path) throws IOException {

        Path parent = path.getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }
    }

    private String clean(String text) {

        return text.replace(",", " ")
                .replace("|", " ")
                .replace(":", " ")
                .trim();
    }

    private String location(String file, int lineNumber) {

        return file + ", line " + lineNumber + ": ";
    }

    private InvalidCsvDataException rowError(
            String file, int lineNumber, Exception cause) {

        return new InvalidCsvDataException(
                location(file, lineNumber) + cause.getMessage(), cause);
    }
    public synchronized void saveTeams(List<RescueTeam> teams) throws FileOperationException {
        Path path = Paths.get(teamFile);
        Path temp = Paths.get(teamFile + ".tmp");
        try {
            createParentDirectories(path);
            try (BufferedWriter w = Files.newBufferedWriter(temp)) {
                w.write(TEAM_HEADER);
                w.newLine();
                for (RescueTeam t : teams) {
                    w.write(teamToCsvRow(t));
                    w.newLine();
                }
            }
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new FileOperationException("Could not save team data", e);
        }
    }
}
