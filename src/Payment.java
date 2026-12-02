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

    public double calculateTotal() {
        if (ticket == null) {
            return 0.0;
        }
        double hours = Math.max(1.0, Math.ceil(ticket.getDuration())); // Minimum 1-hour charge
        double rawAmount = hours * hourlyRate;
        this.totalAmount = Math.max(0.0, rawAmount - discountAmount);
        return this.totalAmount;
    }

    public void applyDiscount(double discountRate) {
        double hours = Math.max(1.0, Math.ceil(ticket.getDuration()));
        double rawAmount = hours * hourlyRate;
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