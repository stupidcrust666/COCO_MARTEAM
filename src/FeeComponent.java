/**
 * Structural Design Pattern (Decorator Pattern - Component Interface).
 * Defines the contract for calculating parking fees and describing applied adjustments.
 */
public interface FeeComponent {
    double getAmount();
    String getDescription();
}