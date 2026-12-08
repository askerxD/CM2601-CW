package rescue.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.logging.*;

public final class AppLogger {
    private static final Logger LOGGER = Logger.getLogger("rescue");

    static {
        LOGGER.setUseParentHandlers(false);
        LOGGER.setLevel(Level.INFO);
        Handler handler;
        try {
            Files.createDirectories(Paths.get("logs"));
            handler = new FileHandler("logs/rescue.log", true);   // append mode
        } catch (IOException | SecurityException e) {
            handler = new ConsoleHandler();
        }
        handler.setFormatter(new Formatter() {
            @Override
            public String format(LogRecord record) {
                return String.format("%s [%s] %-7s %s%n", LocalDateTime.now(),
                        Thread.currentThread().getName(), record.getLevel(),
                        record.getMessage());
            }
        });
        LOGGER.addHandler(handler);
    }

    private AppLogger() { }

    public static void info(String message) { LOGGER.info(message); }
    public static void warn(String message) { LOGGER.warning(message); }
    public static void error(String message, Throwable cause) {
        LOGGER.severe(message + " (" + cause + ")");
    }
}