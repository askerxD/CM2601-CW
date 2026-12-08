package rescue.enums;

import rescue.exception.InvalidAnimalTypeException;

public enum AnimalType {
    BIRD, REPTILE, MAMMAL;

    public static AnimalType fromString(String text) throws InvalidAnimalTypeException {
        if (text == null || text.isBlank()) {
            throw new InvalidAnimalTypeException("Animal type is empty");
        }
        String key = text.trim().toUpperCase().replace(' ', '_');
        for (AnimalType t : values()) {
            if (t.name().equals(key)) {
                return t;
            }
        }
        throw new InvalidAnimalTypeException("Invalid animal type: " + text);
    }
}