package rescue.enums;

public enum RescueSkill {
    CLIMBING, TRAPPING, FIRST_AID, WATER_RESCUE;

    public static RescueSkill fromString(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Rescue skill is empty");
        }
        String key = text.trim().toUpperCase().replace(' ', '_');
        for (RescueSkill s : values()) {
            if (s.name().equals(key)) {
                return s;
            }
        }
        throw new IllegalArgumentException("Invalid rescue skill: " + text);
    }
}