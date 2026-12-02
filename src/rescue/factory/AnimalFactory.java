package rescue.factory;

import rescue.enums.AnimalType;
import rescue.exception.InvalidAnimalTypeException;
import rescue.model.Animal;
import rescue.model.Bird;
import rescue.model.Mammal;
import rescue.model.Reptile;

public class AnimalFactory {

    public Animal createAnimal(String type) throws InvalidAnimalTypeException {
        return createAnimal(AnimalType.fromString(type));
    }

    public Animal createAnimal(AnimalType type) {
        switch (type) {
            case BIRD:
                return new Bird();
            case REPTILE:
                return new Reptile();
            case MAMMAL:
                return new Mammal();
            default:
                throw new IllegalStateException("Unhandled animal type: " + type);
        }
    }
}