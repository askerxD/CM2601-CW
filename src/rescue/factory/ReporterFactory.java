package rescue.factory;

import rescue.model.PublicMember;
import rescue.model.Reporter;
import rescue.model.StaffMember;

public class ReporterFactory {

    public static Reporter create(String type, String name, String contact, String email) {
        if (type == null) {
            throw new IllegalArgumentException("Reporter type is empty");
        }
        switch (type.trim().toUpperCase()) {
            case "PUBLIC":
                return new PublicMember(name, contact, email);
            case "STAFF":
                return new StaffMember(name, contact, email, "UNKNOWN");
            default:
                throw new IllegalArgumentException("Invalid reporter type: " + type);
        }
    }
}