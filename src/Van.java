/**
 * Concrete subclass representing a large passenger or cargo Van.
 * Demonstrates inheritance and polymorphic rate calculation.
 */
public class Van extends Vehicle {

    public Van(String plateNum) {
        super(plateNum, Vehicle_Type.VAN);
    }

    @Override
    public double getHourlyRate() {
        return Vehicle_Type.VAN.getHourlyRate();
    }

    @Override
    public String getVehicleCategory() {
        return "Large Van";
    }
}