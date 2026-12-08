package rescue.concurrent;

import rescue.model.RescueIncident;
import rescue.service.PriorityCalculator;

import java.util.concurrent.Callable;

public class PriorityTask implements Callable<Integer> {
    private final RescueIncident incident;
    private final PriorityCalculator calculator;

    public PriorityTask(RescueIncident incident, PriorityCalculator calculator) {
        this.incident = incident;
        this.calculator = calculator;
    }

    @Override
    public Integer call() {
        return calculator.calculateScore(incident);
    }
}