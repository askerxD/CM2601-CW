
package rescue.service;

import rescue.enums.*;
import rescue.exception.*;
import rescue.factory.AnimalFactory;
import rescue.io.FileManager;
import rescue.model.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class IncidentManager {

    private final Map<String, RescueIncident> incidents = new ConcurrentHashMap<>();
    private final AtomicInteger idCounter = new AtomicInteger(0);
    private final Object saveLock = new Object();

    private final FileManager fileManager;
    private final TeamManager teamManager;
    private final PriorityCalculator priorityCalculator;
    private final TeamMatcher teamMatcher;

    private final AnimalFactory animalFactory = new AnimalFactory();

    public IncidentManager(FileManager fileManager, TeamManager teamManager,
                           PriorityCalculator priorityCalculator, TeamMatcher teamMatcher) {

        this.fileManager = fileManager;
        this.teamManager = teamManager;
        this.priorityCalculator = priorityCalculator;
        this.teamMatcher = teamMatcher;
    }


}
