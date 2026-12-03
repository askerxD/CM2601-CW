
package rescue.service;

import rescue.model.RescueIncident;
import rescue.model.RescueTeam;

import java.util.*;

public class TeamMatcher {

    public List<RescueTeam> findSuitableTeams(
            RescueIncident incident, List<RescueTeam> teams) {

        List<RescueTeam> suitable = new ArrayList<>();

        for (RescueTeam team : teams) {

            if (isCompatible(team, incident)) {
                suitable.add(team);
            }
        }

        suitable.sort(Comparator
                .comparingInt(RescueTeam::getCurrentWorkload)
                .thenComparing(RescueTeam::getTeamId));

        return suitable;
    }

    public boolean isCompatible(RescueTeam team, RescueIncident incident) {

        if (!team.canHandle(incident.getAnimal().getAnimalType())) {
            return false;
        }

        if (!team.hasSkills(incident.getAnimal().getRequiredSkills())) {
            return false;
        }

        if (!team.hasEquipment(incident.getRequiredEquipment())) {
            return false;
        }

        if (!team.isAvailable()) {
            return false;
        }

        return true;
    }
}
