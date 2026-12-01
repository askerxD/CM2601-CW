package rescue.model;

public class TeamMember {
    private final String memberId;
    private final String name;
    private final String role;

    public TeamMember(String memberId, String name, String role) {
        if (name==null||name.isBlank()){
            throw new IllegalArgumentException("Team member name is empty");
        }
        this.memberId = memberId;
        this.name = name;
        this.role = role;
    }
    public String getMemberId(){return memberId;}
    public String getName(){return name;}
    public String getRole(){return role;}

    @Override
    public String toString(){return name+"("+role+"0)";}

}
