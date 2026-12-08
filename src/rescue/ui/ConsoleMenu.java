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
}