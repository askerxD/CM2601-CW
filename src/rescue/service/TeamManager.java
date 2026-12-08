package rescue.service;

import rescue.enums.IncidentStatus;
import rescue.enums.TeamStatus;
import rescue.exception.FileOperationException;
import rescue.exception.InvalidCsvDataException;
import rescue.exception.InvalidTeamException;
import rescue.exception.MissingEquipmentException;
import rescue.exception.TeamUnavailableException;
import rescue.io.FileManager;
import rescue.model.RescueIncident;
import rescue.model.RescueTeam;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class TeamManager {
    private final Map<String, RescueTeam> teams = new ConcurrentHashMap<>();
    private final FileManager fileManager;

    public TeamManager(FileManager fileManager) {
        this.fileManager = fileManager;
    }

    public void loadTeams() throws FileOperationException, InvalidCsvDataException {
        List<RescueTeam> loaded = fileManager.loadTeams();
        teams.clear();
        for (RescueTeam team : loaded) {
            teams.put(team.getTeamId(), team);
        }
    }

    public synchronized void registerTeam(RescueTeam team)
            throws InvalidTeamException, FileOperationException {
        if (team == null) {
            throw new InvalidTeamException("Team details are missing");
        }
        if (teams.containsKey(team.getTeamId())) {
            throw new InvalidTeamException("Team ID already exists: " + team.getTeamId());
        }
        if (team.getMembers().isEmpty()) {
            throw new InvalidTeamException("Team " + team.getTeamId() + " must have at least one member");
        }
        fileManager.saveTeam(team);
        teams.put(team.getTeamId(), team);
    }

    public RescueTeam findTeam(String id) throws InvalidTeamException {
        RescueTeam team = (id == null) ? null : teams.get(id.trim());
        if (team == null) {
            throw new InvalidTeamException("No team found with ID: " + id);
        }
        return team;
    }

    public List<RescueTeam> getAvailableTeams() {
        List<RescueTeam> result = new ArrayList<>();
        for (RescueTeam t : teams.values()) {
            if (t.isAvailable()) result.add(t);
        }
        result.sort(Comparator.comparing(RescueTeam::getTeamId));
        return result;
    }

    public List<RescueTeam> getAllTeams() {
        List<RescueTeam> result = new ArrayList<>(teams.values());
        result.sort(Comparator.comparing(RescueTeam::getTeamId));
        return result;
    }

    public Map<String, RescueTeam> getTeamMap() {
        return Collections.unmodifiableMap(teams);
    }

    public synchronized void assign(RescueIncident incident, RescueTeam team)
            throws TeamUnavailableException, MissingEquipmentException {
        if (!incident.isPending()) {
            throw new IllegalStateException(
                    "Incident " + incident.getIncidentId() + " is not pending assignment");
        }
        team.assignIncident(incident);
        incident.setAssignedTeam(team);
        incident.setStatus(IncidentStatus.ASSIGNED);
    }

    public synchronized void updateTeamStatus(String id, TeamStatus status)
            throws InvalidTeamException, FileOperationException {
        if (status != TeamStatus.AVAILABLE && status != TeamStatus.UNAVAILABLE) {
            throw new IllegalArgumentException(
                    "Status can only be set to AVAILABLE or UNAVAILABLE");
        }
        RescueTeam team = findTeam(id);
        TeamStatus old = team.getStatus();
        team.setStatus(status);
        try {
            fileManager.saveTeams(getAllTeams());
        } catch (FileOperationException e) {
            team.setStatus(old);                  // undo so memory matches the file
            throw e;
        }
    }
}