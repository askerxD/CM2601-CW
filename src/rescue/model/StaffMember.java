package rescue.model;

public class StaffMember extends Reporter {
    private final String staffId;

    public StaffMember(String name, String contactNumber, String email, String staffId) {
        super(name, contactNumber, email);
        this.staffId = staffId;
    }

    public String getStaffId() { return staffId; }

    @Override
    public String getReporterType() { return "STAFF"; }
}