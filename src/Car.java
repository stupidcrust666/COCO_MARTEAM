/**
 * Concrete subclass representing a standard four-wheeled Car.
 * Demonstrates inheritance and polymorphic rate calculation.
 */
public class Car extends Vehicle {

    public Car(String plateNum) {
        super(plateNum, Vehicle_Type.CAR);
    }

    @Override
    public double getHourlyRate() {
        return Vehicle_Type.CAR.getHourlyRate();
    }

    @Override
    public String getVehicleCategory() {
        return "Four-Wheeled Car";
    }
}