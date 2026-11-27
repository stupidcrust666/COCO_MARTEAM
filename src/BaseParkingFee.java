/**
 * Structural Design Pattern (Decorator Pattern - Concrete Component).
 * Represents the standard unadjusted hourly parking fee before any discounts or surcharges.
 */
public class BaseParkingFee implements FeeComponent {
    private final double baseAmount;

    public BaseParkingFee(double baseAmount) {
        this.baseAmount = Math.max(0.0, baseAmount);
    }

    @Override
    public double getAmount() {
        return baseAmount;
    }

    @Override
    public String getDescription() {
        return "Standard Parking Fee";
    }
}