import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Structural Design Pattern (Facade Pattern).
 * Provides a simplified interface over VehicleFactory, Parking_Slot, Ticket,
 * Payment, and CSV persistence so Swing UI forms stay decoupled from backend logic.
 * Also validates business rules and throws ParkingException on invalid operations.
 */
public class ParkingFacade {

    /**
     * Coordinates vehicle creation, slot assignment, ticket issuance, pending payment
     * initialization, and CSV logging in a single subsystem call.
     *
     * @param targetSlot   The available Parking_Slot to occupy
     * @param selectedType The Vehicle_Type selected on the dashboard
     * @param rawPlate     The vehicle's plate number
     * @param entryTime    The check-in timestamp
     * @return The generated Ticket if successful
     * @throws ParkingException If the plate is empty, the slot is occupied, or the vehicle type mismatches
     */
    public Ticket checkInVehicle(Parking_Slot targetSlot, Vehicle_Type selectedType, String rawPlate, LocalDateTime entryTime) throws ParkingException {
        if (rawPlate == null || rawPlate.trim().isEmpty()) {
            throw new ParkingException("Plate number cannot be empty.");
        }
        if (targetSlot == null || selectedType == null) {
            throw new ParkingException("Invalid parking slot or vehicle type selected.");
        }
        if (targetSlot.isOccupied()) {
            throw new ParkingException("Slot " + targetSlot.getSlotID() + " is already occupied.");
        }
        if (targetSlot.getAllowedType() != selectedType) {
            throw new ParkingException("Slot " + targetSlot.getSlotID() + " only accepts " + targetSlot.getAllowedType() + ".");
        }

        // Delegate concrete subclass instantiation (Car, Motorcycle, Van) to VehicleFactory
        Vehicle vehicle = VehicleFactory.createVehicle(selectedType, rawPlate);
        if (!targetSlot.assignVehicle(vehicle)) {
            throw new ParkingException("Failed to assign vehicle " + vehicle.getPlateNum() + " to slot " + targetSlot.getSlotID() + ".");
        }

        // Initialize the Ticket domain object
        Ticket ticket = new Ticket(entryTime, vehicle, targetSlot);

        // Initialize a PENDING Payment record using polymorphic vehicle.getHourlyRate()
        String paymentId = "PAY-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        Payment pendingPayment = new Payment(paymentId, ticket, vehicle.getHourlyRate(), Payment_Method.CASH);
        ticket.setPayment(pendingPayment);

        // Persist initial PENDING transaction to parking_records.csv
        RecordsHistoryForm.addPaymentRecord(pendingPayment, targetSlot.getSlotID());
        return ticket;
    }

    /**
     * Finalizes payment processing, updates the persistent CSV history record,
     * and releases the occupied parking slot.
     *
     * @param payment           The Payment transaction to process
     * @param method            The selected Payment_Method
     * @param effectiveDiscount The discount rate derived from the FeeComponent decorator chain
     * @return true if payment succeeded
     * @throws ParkingException If the payment is missing or already settled
     */
    public boolean completeCheckout(Payment payment, Payment_Method method, double effectiveDiscount) throws ParkingException {
        if (payment == null) {
            throw new ParkingException("No active payment record found for checkout.");
        }
        if (payment.getPaymentStatus() == Payment_Status.PAID) {
            throw new ParkingException("Payment " + payment.getPaymentID() + " has already been settled.");
        }

        // Apply chosen payment method and decorator-computed discount rate
        payment.setPaymentMethod(method != null ? method : Payment_Method.CASH);
        payment.applyDiscount(effectiveDiscount);
        payment.processPayment();

        // Update CSV record status to PAID and free the occupied parking slot
        RecordsHistoryForm.updatePaymentRecord(payment);
        if (payment.getTicket() != null && payment.getTicket().getSlot() != null) {
            payment.getTicket().getSlot().releaseSlot();
        }
        return true;
    }
}