
package rescue.service;

import rescue.enums.IncidentStatus;
import rescue.exception.*;
import rescue.model.RescueIncident;
import rescue.model.RescueTeam;

import java.util.List;

public class RescueCoordinator {

    private final String coordinatorId;
    private final String name;
    private final IncidentManager incidentManager;
    private final TeamManager teamManager;

    public RescueCoordinator(String coordinatorId, String name,
                             IncidentManager incidentManager, TeamManager teamManager) {

        this.coordinatorId = coordinatorId;
        this.name = name;
        this.incidentManager = incidentManager;
        this.teamManager = teamManager;
    }

    public void registerTeam(RescueTeam team)
            throws InvalidTeamException, FileOperationException {

        teamManager.registerTeam(team);
    }

    public List<RescueIncident> viewPendingIncidents() {

        return incidentManager.getPendingIncidents();
    }

    public List<RescueTeam> findSuitableTeams(RescueIncident incident) {

        return incidentManager.findSuitableTeams(incident);
    }

    public void assignTeam(RescueIncident incident, RescueTeam team)
            throws TeamUnavailableException, MissingEquipmentException,
            FileOperationException {

        incidentManager.assignTeam(incident, team);
    }

    public void updateIncidentStatus(String incidentId, IncidentStatus status)
            throws FileOperationException {

        incidentManager.updateStatus(incidentId, status);
    }

    public String generateReport() throws FileOperationException {

        return incidentManager.generateReport();
    }

    public String getCoordinatorId() {
        return coordinatorId;
    }

    public String getName() {
        return name;
    }
}
