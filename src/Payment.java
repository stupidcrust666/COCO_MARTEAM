import java.util.UUID;

/**
 * Represents a parking payment transaction linked 1-to-1 with a Ticket.
 */
public class Payment {
    private final String paymentID;
    private final Ticket ticket;
    private final double hourlyRate;
    private double discountAmount;
    private double totalAmount;
    private Payment_Method paymentMethod;
    private Payment_Status paymentStatus;

    public Payment(String paymentID, Ticket ticket, double hourlyRate, Payment_Method paymentMethod) {
        this.paymentID = paymentID;
        this.ticket = ticket;
        this.hourlyRate = hourlyRate;
        this.paymentMethod = paymentMethod;
        this.paymentStatus = Payment_Status.PENDING;
        this.discountAmount = 0.0;
        this.totalAmount = calculateTotal();
    }

    /**
     * Generates a short unique Payment ID such as PAY-3F9A2C.
     */
    public static String generateId() {
        return "PAY-" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
    }

    /**
     * Total = billed hours (minimum 1) x hourly rate, minus any discount.
     */
    public double calculateTotal() {
        if (ticket == null) {
            return 0.0;
        }
        double rawAmount = ticket.getBilledHours() * hourlyRate;
        this.totalAmount = Math.max(0.0, rawAmount - discountAmount);
        return this.totalAmount;
    }

    /**
     * Applies a discount rate (for example 0.20 for 20%) to the undiscounted amount.
     */
    public void applyDiscount(double discountRate) {
        if (ticket == null) {
            return;
        }
        double rawAmount = ticket.getBilledHours() * hourlyRate;
        this.discountAmount = rawAmount * discountRate;
        calculateTotal();
    }

    public void processPayment() {
        this.paymentStatus = Payment_Status.PAID;
    }

    public String getPaymentID() {
        return paymentID;
    }

    public Ticket getTicket() {
        return ticket;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public Payment_Method getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(Payment_Method paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public Payment_Status getPaymentStatus() {
        return paymentStatus;
    }

    public double getDiscountAmount() {
        return discountAmount;
    }
}
 