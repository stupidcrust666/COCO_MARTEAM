import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Represents an active or completed parking ticket linking a Vehicle,
 * a Parking_Slot, timestamps, and a 1-to-1 Payment record.
 */
public class Ticket {
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;
    private final Vehicle vehicle;
    private final Parking_Slot slot;
    private Payment payment;

    public Ticket(LocalDateTime entryTime, Vehicle vehicle, Parking_Slot slot) {
        this.entryTime = entryTime;
        this.exitTime = null;
        this.vehicle = vehicle;
        this.slot = slot;
    }

    public double getDuration() {
        LocalDateTime endTime = (exitTime == null) ? LocalDateTime.now() : exitTime;
        return Duration.between(entryTime, endTime).toMinutes() / 60.0;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Parking_Slot getSlot() {
        return slot;
    }

    public void setExitTime(LocalDateTime exitTime) {
        this.exitTime = exitTime;
    }

    public Payment getPayment() {
        return payment;
    }

    public void setPayment(Payment payment) {
        this.payment = payment;
    }
}