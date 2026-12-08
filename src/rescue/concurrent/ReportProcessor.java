package rescue.concurrent;

import rescue.enums.RiskLevel;
import rescue.exception.RescueSystemException;
import rescue.factory.ReporterFactory;
import rescue.model.RescueIncident;
import rescue.model.Reporter;
import rescue.service.IncidentManager;
import rescue.util.AppLogger;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

public class ReportProcessor implements Runnable {
    public static final String STOP_SIGNAL = "__STOP__";
    private static final int FIELD_COUNT = 11;

    private final BlockingQueue<String> queue;
    private final IncidentManager incidentManager;
    private final AtomicInteger processed = new AtomicInteger();
    private final AtomicInteger failed = new AtomicInteger();

    public ReportProcessor(BlockingQueue<String> queue, IncidentManager incidentManager) {
        this.queue = queue;
        this.incidentManager = incidentManager;
    }

    @Override
    public void run() {
        AppLogger.info("Report processor started");
        try {
            while (true) {
                String raw = queue.take();               // blocks until a report arrives
                if (STOP_SIGNAL.equals(raw)) {
                    break;
                }
                processReport(raw);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();          // keep the interrupt flag set
            AppLogger.info("Report processor interrupted");
        }
        AppLogger.info("Report processor stopped");
    }

    private void processReport(String raw) {
        try {
            String[] f = raw.split(";", -1);
            if (f.length != FIELD_COUNT) {
                throw new IllegalArgumentException(
                        "expected " + FIELD_COUNT + " fields but found " + f.length);
            }
            int count = Integer.parseInt(f[3].trim());
            boolean danger = parseYesNo(f[4]);
            RiskLevel risk = RiskLevel.fromString(f[5]);
            List<String> equipment = new ArrayList<>();
            for (String item : f[6].split("\\|")) {
                if (!item.isBlank()) equipment.add(item.trim());
            }
            Reporter reporter = ReporterFactory.create(f[7], f[8], f[9], f[10]);

            RescueIncident incident = incidentManager.reportIncident(
                    f[0], f[1], f[2], count, danger, risk, equipment, reporter);
            processed.incrementAndGet();
            AppLogger.info("Processed report -> " + incident.getIncidentId());
        } catch (RescueSystemException | RuntimeException e) {
            failed.incrementAndGet();
            AppLogger.warn("Rejected report [" + raw + "]: " + e.getMessage());
        }
    }

    private boolean parseYesNo(String text) {
        String t = text.trim().toLowerCase();
        if (t.equals("yes") || t.equals("true")) return true;
        if (t.equals("no") || t.equals("false")) return false;
        throw new IllegalArgumentException("Invalid yes/no value: " + text);
    }

    public int getProcessedCount() { return processed.get(); }
    public int getFailedCount() { return failed.get(); }
}