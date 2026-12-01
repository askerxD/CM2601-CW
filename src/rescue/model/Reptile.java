package rescue.model;

import rescue.enums.AnimalType;
import rescue.enums.RescueSkill;
import java.util.List;

public class Reptile extends Animal {
    public Reptile() { super(AnimalType.REPTILE); }

    @Override
    public int getRiskWeight() { return 3; }

    @Override
    public List<RescueSkill> getRequiredSkills() {
        return List.of(RescueSkill.TRAPPING);
    }
}