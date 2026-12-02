import javax.swing.*;
import java.awt.*;

/**
 * Handles parking fee calculation via the Decorator Pattern (FeeComponent),
 * payment confirmation via ParkingFacade, and exception handling via ParkingException.
 * Everything it needs (ticket ID, slot, hours, payment) comes from the Ticket itself.
 */
public class CheckoutPaymentForm {
    // Swing UI components bound to CheckoutPaymentForm.form
    private JPanel mainPanel;
    private JLabel lblTicketId;
    private JLabel lblSlotId;
    private JLabel lblDuration;
    private JCheckBox chkDiscount;
    private JLabel lblTotalAmount;
    private JComboBox<Payment_Method> cmbPaymentMethod;
    private JLabel lblStatus;
    private JButton btnConfirmPayment;
    private JButton btnCancel;

    private final ParkingFacade parkingFacade = new ParkingFacade();
    private final Ticket ticket;
    private final Payment currentPayment;
    private final Runnable onPaymentSuccess;
    private double baseFee;

    /**
     * Opens the checkout screen for a ticket that already has its exit time set.
     *
     * @param ticket           The ticket being checked out (carries its own Payment)
     * @param onPaymentSuccess Callback run only after payment succeeds (may be null)
     */
    public CheckoutPaymentForm(Ticket ticket, Runnable onPaymentSuccess) {
        this.ticket = ticket;
        this.currentPayment = ticket.getPayment();
        this.onPaymentSuccess = onPaymentSuccess;

        cmbPaymentMethod.setModel(new DefaultComboBoxModel<>(Payment_Method.values()));
        populateTicketDetails();
        recalculateTotal();

        // Recalculate the total through the FeeComponent decorators when the discount box is toggled
        chkDiscount.addActionListener(e -> recalculateTotal());

        // Process payment via ParkingFacade, release the slot, and update the CSV record
        btnConfirmPayment.addActionListener(e -> handleConfirmPayment());

        // Cancel checkout: clear the provisional exit time and keep the slot OCCUPIED
        btnCancel.addActionListener(e -> {
            ticket.setExitTime(null);
            closeWindow();
        });

        BrandTheme.styleHeaders(mainPanel);
    }

    private void closeWindow() {
        Window window = SwingUtilities.getWindowAncestor(mainPanel);
        if (window != null) {
            window.dispose();
        }
    }

    /**
     * Fills in the ticket details and computes the base fee from the ticket's billed hours.
     */
    private void populateTicketDetails() {
        lblTicketId.setText(ticket.getTicketId());
        lblSlotId.setText(ticket.getSlot().getSlotID());
        lblDuration.setText(ticket.getBilledHours() + " hr(s)");

        // Recalculate with the final exit time stamped on the Ticket
        currentPayment.applyDiscount(0.0);
        baseFee = currentPayment.getTotalAmount();

        lblStatus.setText(currentPayment.getPaymentStatus().name());
    }

    /**
     * Wraps BaseParkingFee with PwdSeniorDiscountDecorator when eligible (Decorator Pattern).
     *
     * @return The composed FeeComponent representing the final parking charge
     */
    private FeeComponent buildDecoratedFee() {
        FeeComponent fee = new BaseParkingFee(baseFee);
        if (chkDiscount.isSelected()) {
            fee = new PwdSeniorDiscountDecorator(fee);
        }
        return fee;
    }

    /**
     * Discount rate (0.0 to 1.0) that the decorator chain applied to the base fee.
     */
    private double getEffectiveDiscountRate(FeeComponent decoratedFee) {
        if (baseFee <= 0.0) {
            return 0.0;
        }
        double discount = Math.max(0.0, baseFee - decoratedFee.getAmount());
        return discount / baseFee;
    }

    /**
     * Evaluates the FeeComponent decorator chain and updates the total label.
     */
    private void recalculateTotal() {
        FeeComponent decoratedFee = buildDecoratedFee();
        currentPayment.applyDiscount(getEffectiveDiscountRate(decoratedFee));
        lblTotalAmount.setText(String.format("PHP %.2f", decoratedFee.getAmount()));
    }

    /**
     * Finalizes the Payment through ParkingFacade (marks it PAID, releases the slot,
     * updates the CSV record) and displays a branded receipt.
     */
    private void handleConfirmPayment() {
        Payment_Method method = (Payment_Method) cmbPaymentMethod.getSelectedItem();
        if (method == null) {
            method = Payment_Method.CASH;
        }

        FeeComponent decoratedFee = buildDecoratedFee();
        double effectiveRate = getEffectiveDiscountRate(decoratedFee);

        try {
            boolean success = parkingFacade.completeCheckout(currentPayment, method, effectiveRate);
            if (success) {
                btnConfirmPayment.setEnabled(false);
                lblStatus.setText(currentPayment.getPaymentStatus().name());

                if (onPaymentSuccess != null) {
                    onPaymentSuccess.run();
                }

                JOptionPane.showMessageDialog(
                        mainPanel,
                        "Payment Confirmed!\n"
                                + "Payment ID: " + currentPayment.getPaymentID() + "\n"
                                + "Billing: " + decoratedFee.getDescription() + "\n"
                                + "Method: " + method + "\n"
                                + "Amount Paid: PHP " + String.format("%.2f", currentPayment.getTotalAmount()),
                        BrandTheme.APP_NAME + " - Receipt",
                        JOptionPane.INFORMATION_MESSAGE
                );
                closeWindow();
            }
        } catch (ParkingException ex) {
            // Checkout validation errors thrown by ParkingFacade
            JOptionPane.showMessageDialog(
                    mainPanel,
                    ex.getMessage(),
                    "Checkout Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    /**
     * Exposes the root JPanel so SmartParking can launch this screen.
     */
    public JPanel getMainPanel() {
        return mainPanel;
    }

    /**
     * Standalone entry point for testing CheckoutPaymentForm independently.
     */
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        SwingUtilities.invokeLater(() -> {
            Vehicle sampleVehicle = VehicleFactory.createVehicle(Vehicle_Type.CAR, "ABC 1234");
            Parking_Slot sampleSlot = new Parking_Slot("C-01", Vehicle_Type.CAR);
            sampleSlot.assignVehicle(sampleVehicle);

            Ticket sampleTicket = new Ticket(java.time.LocalDateTime.now().minusHours(2), sampleVehicle, sampleSlot);
            sampleTicket.setExitTime(java.time.LocalDateTime.now());
            sampleTicket.setPayment(new Payment("PAY-TEST01", sampleTicket, sampleVehicle.getHourlyRate(), Payment_Method.CASH));

            JFrame frame = new JFrame();
            BrandTheme.apply(frame, "Checkout");
            frame.setContentPane(new CheckoutPaymentForm(sampleTicket, null).getMainPanel());
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.pack();
            frame.setSize(520, 360);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
