// Defines the functions for calculating parking fees and describing applied adjustments

public interface FeeComponent {
    double getAmount();
    String getDescription();
}