/**
 * Creational Design Pattern (Factory Pattern).
 * Instantiates the appropriate concrete Vehicle subclass based on Vehicle_Type.
 */
public class VehicleFactory {

    /**
     * Creates a concrete Car, Motorcycle, or Van instance for the given type and plate number.
     *
     * @param type     The Vehicle_Type enum (CAR, MOTORCYCLE, VAN)
     * @param plateNum The raw plate number entered by the attendant
     * @return A concrete Vehicle subclass instance
     */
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