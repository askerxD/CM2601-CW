package rescue.model;

public class Equipment{
    private final String equipmentId;
    private final String name;

    public Equipment(String equipmentId, String name){
        if (name==null|| name.isBlank()){
            throw new IllegalArgumentException("Equipment name is empty");

        }
        this.equipmentId = equipmentId;
        this.name = name;

    }
    public String getEquipmentId(){return equipmentId;}
    public String getName(){return name;}

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Equipment)) return false;
        return name.equalsIgnoreCase(((Equipment) o).name);
    }

    @Override
    public int hashCode() {
        return name.toLowerCase().hashCode();
    }

    @Override
    public String toString() { return name; }
}