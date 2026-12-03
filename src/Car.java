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