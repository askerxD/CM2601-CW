package rescue;

import rescue.exception.RescueSystemException;
import rescue.io.FileManager;
import rescue.service.*;
import rescue.ui.ConsoleMenu;
import rescue.util.AppLogger;

public class Main {

    public static void main(String[] args) {
        FileManager fileManager = new FileManager("data/incidents.csv", "data/teams.csv");
        TeamManager teamManager = new TeamManager(fileManager);
        IncidentManager incidentManager = new IncidentManager(
                fileManager, teamManager, new PriorityCalculator(), new TeamMatcher());

        try {
            teamManager.loadTeams();
            incidentManager.loadIncidents();
        } catch (RescueSystemException e) {
            System.out.println("Startup failed: " + e.getMessage());
            System.out.println("Fix the data file and restart. Your files have not been changed.");
            AppLogger.error("Startup failed", e);
            return;
        }

        AppLogger.info("System started: " + teamManager.getAllTeams().size() + " teams, "
                + incidentManager.getAllIncidents().size() + " incidents loaded");

        RescueCoordinator coordinator =
                new RescueCoordinator("C01", "Rescue Coordinator", incidentManager, teamManager);
        new ConsoleMenu(incidentManager, teamManager, coordinator).start();
    }
}