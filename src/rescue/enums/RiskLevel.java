package rescue.enums;

public enum RiskLevel {
    LOW(1),
    MEDIUM(2),
    HIGH(3);

    private final int weight;

    RiskLevel(int weight) {
        this.weight = weight;
    }

    public int getWeight() {
        return weight;
    }

    public static RiskLevel fromString(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Risk level is empty");
        }
        String key = text.trim().toUpperCase().replace(' ', '_');
        for (RiskLevel r : values()) {
            if (r.name().equals(key)) {
                return r;
            }
        }
        throw new IllegalArgumentException("Invalid risk level: " + text);
    }
}