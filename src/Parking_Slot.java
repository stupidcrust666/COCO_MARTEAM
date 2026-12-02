/**
 * Represents a single typed parking slot in the facility.
 * The slot remembers its own vehicle and active Ticket, so no outside lookup table is needed.
 */
public class Parking_Slot {
    private final String slotID;
    private final Vehicle_Type allowedType;
    private boolean isOccupied;
    private Vehicle parkedVehicle;
    private Ticket currentTicket;

    public Parking_Slot(String slotID, Vehicle_Type allowedType) {
        this.slotID = slotID;
        this.allowedType = allowedType;
        this.isOccupied = false;
        this.parkedVehicle = null;
        this.currentTicket = null;
    }

    public boolean assignVehicle(Vehicle vehicle) {
        if (isOccupied || vehicle == null) {
            return false;
        }
        this.parkedVehicle = vehicle;
        this.isOccupied = true;
        return true;
    }

    public void releaseSlot() {
        this.parkedVehicle = null;
        this.currentTicket = null;
        this.isOccupied = false;
    }

    public String getSlotID() {
        return slotID;
    }

    public Vehicle_Type getAllowedType() {
        return allowedType;
    }

    public boolean isOccupied() {
        return isOccupied;
    }

    public Vehicle getParkedVehicle() {
        return parkedVehicle;
    }

    public Ticket getCurrentTicket() {
        return currentTicket;
    }

    public void setCurrentTicket(Ticket currentTicket) {
        this.currentTicket = currentTicket;
    }
}
