/**
 * Custom checked exception for domain and business-rule validation errors
 * within the Smart Parking Management System (e.g., invalid plate input,
 * occupied slots, vehicle type mismatches, or duplicate payment settlements).
 */
public class ParkingException extends Exception {

    /**
     * Constructs a new ParkingException with a descriptive error message
     * suitable for displaying in UI alert dialogs.
     *
     * @param message The detail message explaining the parking rule violation
     */
    public ParkingException(String message) {
        super(message);
    }
}