import java.time.LocalDateTime;

public class ParkingFacade {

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

Vehicle vehicle = VehicleFactory.createVehicle(selectedType, rawPlate);
        if (!targetSlot.assignVehicle(vehicle)) {
            throw new ParkingException("Failed to assign vehicle " + vehicle.getPlateNum() + " to slot " + targetSlot.getSlotID() + ".");
        }

Ticket ticket = new Ticket(entryTime, vehicle, targetSlot);
        Payment pendingPayment = new Payment(Payment.generateId(), ticket, vehicle.getHourlyRate(), Payment_Method.CASH);
        ticket.setPayment(pendingPayment);

targetSlot.setCurrentTicket(ticket);

RecordRepository.addPaymentRecord(pendingPayment, targetSlot.getSlotID());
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

RecordRepository.updatePaymentRecord(payment);
        if (payment.getTicket() != null && payment.getTicket().getSlot() != null) {
            payment.getTicket().getSlot().releaseSlot();
        }
        return true;
    }
}