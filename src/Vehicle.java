public abstract class Vehicle {
    private final String plateNum;
    private final Vehicle_Type vehicleType;

    public Vehicle(String plateNum, Vehicle_Type vehicleType) {
        this.plateNum = plateNum;
        this.vehicleType = vehicleType;
    }

    public String getPlateNum() {
        return plateNum;
    }

    public Vehicle_Type getVehicleType() {
        return vehicleType;
    }

    public abstract double getHourlyRate();

    public abstract String getVehicleCategory();
}