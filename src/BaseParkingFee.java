// standard unadjusted hourly parking fee prior to any discounts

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