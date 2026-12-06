import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Represents an active or completed parking ticket linking a Vehicle,
 * a Parking_Slot, timestamps, discount eligibility, and a 1-to-1 Payment record.
 */
public class Ticket {
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;
    private final Vehicle vehicle;
    private final Parking_Slot slot;
    private Payment payment;
    private boolean pwdSeniorDiscount;

    public Ticket(LocalDateTime entryTime, Vehicle vehicle, Parking_Slot slot) {
        this.entryTime = entryTime;
        this.exitTime = null;
        this.vehicle = vehicle;
        this.slot = slot;
        this.pwdSeniorDiscount = false;
    }

    public double getDuration() {
        LocalDateTime endTime = (exitTime == null) ? LocalDateTime.now() : exitTime;
        return Duration.between(entryTime, endTime).toMinutes() / 60.0;
    }

    public long getBilledHours() {
        return (long) Math.max(1.0, Math.ceil(getDuration()));
    }

    public String getTicketId() {
        if (payment == null || payment.getPaymentID() == null) {
            return "---";
        }
        String code = payment.getPaymentID().replace("PAY-", "").trim().toUpperCase();
        return code.length() > 3 ? code.substring(0, 3) : code;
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

    public boolean isPwdSeniorDiscount() {
        return pwdSeniorDiscount;
    }

    public void setPwdSeniorDiscount(boolean pwdSeniorDiscount) {
        this.pwdSeniorDiscount = pwdSeniorDiscount;
    }

    public double getBaseFeeAmount() {
        return getBilledHours() * vehicle.getHourlyRate();
    }

    public FeeComponent getDecoratedFee() {
        FeeComponent fee = new BaseParkingFee(getBaseFeeAmount());
        if (pwdSeniorDiscount) {
            fee = new PwdSeniorDiscountDecorator(fee);
        }
        return fee;
    }

    public double getEffectiveDiscountRate() {
        double base = getBaseFeeAmount();
        if (base <= 0.0) {
            return 0.0;
        }
        double discount = Math.max(0.0, base - getDecoratedFee().getAmount());
        return discount / base;
    }
}