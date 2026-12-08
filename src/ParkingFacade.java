import java.time.LocalDateTime;
import java.util.List;

public class ParkingFacade {

    private static final int MAX_ID_ATTEMPTS = 200;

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

        // Pick the ticket code first, so nothing needs to be undone if no unique code is available
        String paymentId = generateUniquePaymentId();

        Vehicle vehicle = VehicleFactory.createVehicle(selectedType, rawPlate);
        if (!targetSlot.assignVehicle(vehicle)) {
            throw new ParkingException("Failed to assign vehicle " + vehicle.getPlateNum() + " to slot " + targetSlot.getSlotID() + ".");
        }

        Ticket ticket = new Ticket(entryTime, vehicle, targetSlot);
        Payment pendingPayment = new Payment(paymentId, ticket, vehicle.getHourlyRate(), Payment_Method.CASH);
        ticket.setPayment(pendingPayment);

        targetSlot.setCurrentTicket(ticket);

        try {
            RecordRepository.addPaymentRecord(pendingPayment, targetSlot.getSlotID());
        } catch (ParkingException ex) {
            // The history file could not be saved, so undo the check-in
            targetSlot.releaseSlot();
            throw ex;
        }
        return ticket;
    }

    public boolean completeCheckout(Payment payment, Payment_Method method, double effectiveDiscount) throws ParkingException {
        if (payment == null) {
            throw new ParkingException("No active payment record found for checkout.");
        }
        if (payment.getPaymentStatus() == Payment_Status.PAID) {
            throw new ParkingException("Payment " + payment.getPaymentID() + " has already been settled.");
        }

        payment.setPaymentMethod(method != null ? method : Payment_Method.CASH);
        payment.applyDiscount(effectiveDiscount);
        payment.processPayment();

        // The payment is settled, so free the slot before touching the file
        if (payment.getTicket() != null && payment.getTicket().getSlot() != null) {
            payment.getTicket().getSlot().releaseSlot();
        }

        try {
            RecordRepository.updatePaymentRecord(payment);
        } catch (ParkingException ex) {
            throw new ParkingException("Payment was accepted, but the history file could not be updated. "
                    + ex.getMessage(), ex);
        }
        return true;
    }

    private String generateUniquePaymentId() throws ParkingException {
        List<String[]> records = RecordRepository.readAllRecords();

        for (int attempt = 0; attempt < MAX_ID_ATTEMPTS; attempt++) {
            String candidate = Payment.generateId();
            boolean alreadyUsed = false;
            for (String[] row : records) {
                if (candidate.equalsIgnoreCase(row[0])) {
                    alreadyUsed = true;
                    break;
                }
            }
            if (!alreadyUsed) {
                return candidate;
            }
        }
        throw new ParkingException("Could not generate a unique ticket code. "
                + "Ask an administrator to clear the payment history.");
    }
}
