package rescue.model;

import rescue.enums.AnimalType;
import rescue.enums.RescueSkill;
import java.util.List;

public class Mammal extends Animal {
    public Mammal() { super(AnimalType.MAMMAL); }

    @Override
    public int getRiskWeight() { return 2; }

    @Override
    public List<RescueSkill> getRequiredSkills() {
        return List.of(RescueSkill.TRAPPING, RescueSkill.FIRST_AID);
    }
}