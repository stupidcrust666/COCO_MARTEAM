public class VehicleFactory {

public static Vehicle createVehicle(Vehicle_Type type, String plateNum) {
        Vehicle_Type resolvedType = (type != null) ? type : Vehicle_Type.CAR;
        String cleanPlate = (plateNum != null) ? plateNum.trim().toUpperCase() : "UNKNOWN";

        switch (resolvedType) {
            case MOTORCYCLE:
                return new Motorcycle(cleanPlate);
            case VAN:
                return new Van(cleanPlate);
            case CAR:
            default:
                return new Car(cleanPlate);
        }
    }
}