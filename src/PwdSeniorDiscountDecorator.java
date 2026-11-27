/**
 * Structural Design Pattern (Decorator Pattern - Concrete Decorator).
 * Dynamically wraps a FeeComponent to deduct the 20% PWD/Senior Citizen discount.
 */
public class PwdSeniorDiscountDecorator implements FeeComponent {
    public static final double PWD_SENIOR_DISCOUNT_RATE = 0.20;
    private final FeeComponent wrappedFee;

    public PwdSeniorDiscountDecorator(FeeComponent wrappedFee) {
        this.wrappedFee = wrappedFee;
    }

    @Override
    public double getAmount() {
        return Math.max(0.0, wrappedFee.getAmount() * (1.0 - PWD_SENIOR_DISCOUNT_RATE));
    }

    @Override
    public String getDescription() {
        return wrappedFee.getDescription() + " + 20% PWD/Senior Discount";
    }
}