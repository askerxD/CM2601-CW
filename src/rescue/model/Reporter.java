package rescue.model;

public abstract class Reporter {
    private final String name;
    private final String contactNumber;
    private final String email;

    public Reporter(String name, String contactNumber, String email) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Reporter name is missing");
        }
        if (contactNumber == null || contactNumber.isBlank()) {
            throw new IllegalArgumentException("Reporter contact number is empty");
        }
        this.name = name.trim();
        this.contactNumber = contactNumber.trim();
        if (email == null) {
            this.email = "";
        } else {
            this.email = email.trim();
        }
    }

    public String getName() {return name; }
    public String getContactNumber() {return contactNumber; }
    public String getEmail() {return email; }

    public abstract String getReporterType();
}