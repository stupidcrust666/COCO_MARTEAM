/**
 * Concrete subclass representing a two-wheeled Motorcycle.
 * Demonstrates inheritance and polymorphic rate calculation.
 */
public class Motorcycle extends Vehicle {

    public Motorcycle(String plateNum) {
        super(plateNum, Vehicle_Type.MOTORCYCLE);
    }

    @Override
    public double getHourlyRate() {
        return Vehicle_Type.MOTORCYCLE.getHourlyRate();
    }

    @Override
    public String getVehicleCategory() {
        return "Two-Wheeled Motorcycle";
    }
}