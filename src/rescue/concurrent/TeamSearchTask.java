package rescue.concurrent;

import rescue.model.RescueIncident;
import rescue.model.RescueTeam;
import rescue.service.TeamMatcher;

import java.util.List;
import java.util.concurrent.Callable;

public class TeamSearchTask implements Callable<List<RescueTeam>> {
    private final RescueIncident incident;
    private final List<RescueTeam> teams;
    private final TeamMatcher matcher;

    public TeamSearchTask(RescueIncident incident, List<RescueTeam> teams, TeamMatcher matcher) {
        this.incident = incident;
        this.teams = teams;
        this.matcher = matcher;
    }

    @Override
    public List<RescueTeam> call() {
        return matcher.findSuitableTeams(incident, teams);
    }
}