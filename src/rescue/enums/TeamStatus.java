package rescue.enums;

public enum TeamStatus {
    AVAILABLE, ASSIGNED, UNAVAILABLE;

    public static TeamStatus fromString(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Team status is empty");
        }
        String key = text.trim().toUpperCase().replace(' ', '_');
        for (TeamStatus s : values()) {
            if (s.name().equals(key)) {
                return s;
            }
        }
        throw new IllegalArgumentException("Invalid team status: " + text);
    }
}