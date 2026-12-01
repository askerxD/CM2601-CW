package rescue.model;

import rescue.enums.AnimalType;
import rescue.enums.RescueSkill;
import java.util.List;

public class Bird extends Animal {
    public Bird() { super(AnimalType.BIRD); }

    @Override
    public int getRiskWeight() { return 1; }

    @Override
    public List<RescueSkill> getRequiredSkills() {
        return List.of(RescueSkill.CLIMBING, RescueSkill.FIRST_AID);
    }
}