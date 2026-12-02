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

    /**
     * Hours parked so far (entry until exit, or until now if the vehicle has not exited).
     */
    public double getDuration() {
        LocalDateTime endTime = (exitTime == null) ? LocalDateTime.now() : exitTime;
        return Duration.between(entryTime, endTime).toMinutes() / 60.0;
    }

    /**
     * Hours that are actually charged: rounded up, with a minimum of 1 hour.
     */
    public long getBilledHours() {
        return (long) Math.max(1.0, Math.ceil(getDuration()));
    }

    /**
     * Ticket ID shown to the attendant, derived from the linked Payment ID (PAY-XXXXXX -> TKT-XXXXXX).
     */
    public String getTicketId() {
        if (payment == null || payment.getPaymentID() == null) {
            return "TKT-ACTIVE";
        }
        return payment.getPaymentID().replace("PAY-", "TKT-");
    }

    public LocalDateTime getEntryTime() {
        return entryTime;
    }

    public LocalDateTime getExitTime() {
        return exitTime;
    }

    public void setExitTime(LocalDateTime exitTime) {
        this.exitTime = exitTime;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Parking_Slot getSlot() {
        return slot;
    }

    public Payment getPayment() {
        return payment;
    }

    public void setPayment(Payment payment) {
        this.payment = payment;
    }
}
