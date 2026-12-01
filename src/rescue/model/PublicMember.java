package rescue.model;

public class PublicMember extends Reporter {
    public PublicMember(String name, String contactNumber, String email) {
        super(name, contactNumber, email);
    }

    @Override
    public String getReporterType() { return "PUBLIC"; }
}