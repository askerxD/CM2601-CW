
package rescue.service;

import rescue.exception.*;
import rescue.io.FileManager;
import rescue.model.RescueIncident;
import rescue.model.RescueTeam;
import rescue.enums.IncidentStatus;

import java.util.*;

public class TeamManager {

    private final Map<String, RescueTeam> teams = new HashMap<>();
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
            throw new InvalidTeamException(
                    "Team ID already exists: " + team.getTeamId());
        }

        if (team.getMembers().isEmpty()) {
            throw new InvalidTeamException(
                    "Team " + team.getTeamId() + " must have at least one member");
        }

        fileManager.saveTeam(team);

        teams.put(team.getTeamId(), team);
    }


}
