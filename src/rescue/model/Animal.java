package rescue.model;

import rescue.enums.AnimalType;
import rescue.enums.RescueSkill;
import java.util.List;

public abstract class Animal {
    private final AnimalType animalType;

    public Animal(AnimalType animalType){
        this.animalType=animalType;
    }
    public AnimalType getAnimalType(){return animalType;}

    public abstract int getRiskWeight();
    public abstract List<RescueSkill> getRequiredSkills();
}
