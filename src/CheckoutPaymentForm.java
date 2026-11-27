import javax.swing.*;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Handles parking fee calculation via the Decorator Pattern (FeeComponent),
 * payment confirmation via ParkingFacade, exception handling via ParkingException,
 * and updating transaction status in RecordsHistoryForm.
 */
public class CheckoutPaymentForm {
    // Swing UI components bound to CheckoutPaymentForm.form
    private JPanel mainPanel;
    private JLabel lblTicketId;
    private JLabel lblPlateNumber;
    private JLabel lblPlate;
    private JLabel lblSlotId;
    private JLabel lblSlot;
    private JLabel lblEntryTime;
    private JLabel lblExitTime;
    private JLabel lblDuration;
    private JLabel lblSubtotal;
    private JCheckBox chkDiscount;
    private JLabel lblDiscount;
    private JLabel lblTotalAmount;
    private JLabel lblTotal;
    private JComboBox<Payment_Method> cmbPaymentMethod;
    private JLabel lblStatus;
    private JButton btnConfirmPayment;
    private JButton btnCancel;

    private final ParkingFacade parkingFacade = new ParkingFacade();
    private final Ticket ticket;
    private Payment currentPayment;
    private final String ticketId;
    private final LocalDateTime entryTime;
    private final LocalDateTime exitTime;
    private final Runnable onPaymentSuccess;
    private double baseFee;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("hh:mm a");

    /**
     * Overloaded constructor for backward compatibility when only a Ticket is passed.
     */
    public CheckoutPaymentForm(Ticket ticket) {
        this(ticket, ticket != null ? ticket.getPayment() : null, "TKT-SESSION", LocalDateTime.now(), LocalDateTime.now(), null);
    }

    /**
     * Overloaded constructor when Ticket and PENDING Payment are passed.
     */
    public CheckoutPaymentForm(Ticket ticket, Payment existingPayment) {
        this(ticket, existingPayment, "TKT-SESSION", LocalDateTime.now(), LocalDateTime.now(), null);
    }

    /**
     * Overloaded constructor without completion callback.
     */
    public CheckoutPaymentForm(
            Ticket ticket,
            Payment existingPayment,
            String ticketId,
            LocalDateTime entryTime,
            LocalDateTime exitTime
    ) {
        this(ticket, existingPayment, ticketId, entryTime, exitTime, null);
    }

    /**
     * Primary constructor invoked by all overloaded constructors.
     * Initializes the checkout screen with the completed Ticket, PENDING Payment,
     * exact display metadata, header styling, and a callback invoked only when payment succeeds.
     */
    public CheckoutPaymentForm(
            Ticket ticket,
            Payment existingPayment,
            String ticketId,
            LocalDateTime entryTime,
            LocalDateTime exitTime,
            Runnable onPaymentSuccess
    ) {
        this.ticket = ticket;
        this.currentPayment = existingPayment;
        this.ticketId = ticketId != null ? ticketId : "TKT-SESSION";
        this.entryTime = entryTime != null ? entryTime : LocalDateTime.now();
        this.exitTime = exitTime != null ? exitTime : LocalDateTime.now();
        this.onPaymentSuccess = onPaymentSuccess;

        if (cmbPaymentMethod != null) {
            cmbPaymentMethod.setModel(new DefaultComboBoxModel<>(Payment_Method.values()));
        }
        populateTicketDetails();
        recalculateTotal();

        // Recalculate total dynamically via FeeComponent decorators when discount checkbox is toggled
        if (chkDiscount != null) {
            chkDiscount.addActionListener(e -> recalculateTotal());
        }

        // Process payment via ParkingFacade, release slot, and update RecordsHistoryForm
        if (btnConfirmPayment != null) {
            btnConfirmPayment.addActionListener(e -> handleConfirmPayment());
        }

        // Cancel checkout: clear provisional exitTime and keep the slot OCCUPIED
        if (btnCancel != null) {
            btnCancel.addActionListener(e -> {
                if (this.ticket != null) {
                    this.ticket.setExitTime(null);
                }
                Window window = SwingUtilities.getWindowAncestor(mainPanel);
                if (window != null) {
                    window.dispose();
                }
            });
        }

        // Enlarge and bold the top Checkout screen header label
        BrandTheme.styleHeaders(mainPanel);
    }

    /**
     * Null-safe helper to update JLabel text without throwing NullPointerException.
     */
    private void setLabelText(JLabel label, String text) {
        if (label != null) {
            label.setText(text);
        }
    }

    /**
     * Populates ticket metadata and computes the base fee using Ticket.getDuration().
     */
    private void populateTicketDetails() {
        if (ticket == null) return;

        String plateText = ticket.getVehicle() != null ? ticket.getVehicle().getPlateNum() : "-";
        String slotText = ticket.getSlot() != null ? ticket.getSlot().getSlotID() : "-";

        setLabelText(lblTicketId, ticketId);
        setLabelText(lblPlateNumber, plateText);
        setLabelText(lblPlate, plateText);
        setLabelText(lblSlotId, slotText);
        setLabelText(lblSlot, slotText);

        setLabelText(lblEntryTime, entryTime.format(FORMATTER));
        setLabelText(lblExitTime, exitTime.format(FORMATTER));

        long hours = (long) Math.max(1.0, Math.ceil(ticket.getDuration()));
        setLabelText(lblDuration, hours + " hr(s)");

        double hourlyRate = (ticket.getVehicle() != null)
                ? ticket.getVehicle().getHourlyRate()
                : Vehicle_Type.CAR.getHourlyRate();

        if (currentPayment == null) {
            String paymentId = "PAY-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            currentPayment = new Payment(paymentId, ticket, hourlyRate, Payment_Method.CASH);
        }

        // Ensure Payment recalculates with the final exitTime stamped on Ticket
        currentPayment.applyDiscount(0.0);
        baseFee = currentPayment.getTotalAmount();

        setLabelText(lblStatus, currentPayment.getPaymentStatus().name());
    }

    /**
     * Wraps BaseParkingFee with PwdSeniorDiscountDecorator when eligible (Decorator Pattern).
     *
     * @return The composed FeeComponent representing the final parking charge
     */
    private FeeComponent buildDecoratedFee() {
        FeeComponent fee = new BaseParkingFee(baseFee);
        if (chkDiscount != null && chkDiscount.isSelected()) {
            fee = new PwdSeniorDiscountDecorator(fee);
        }
        return fee;
    }

    /**
     * Evaluates the FeeComponent decorator chain and updates subtotal, discount, and total labels.
     */
    private void recalculateTotal() {
        if (currentPayment == null) return;

        FeeComponent decoratedFee = buildDecoratedFee();
        double finalTotal = decoratedFee.getAmount();
        double discount = Math.max(0.0, baseFee - finalTotal);
        double effectiveRate = (baseFee > 0.0) ? (discount / baseFee) : 0.0;

        currentPayment.applyDiscount(effectiveRate);

        setLabelText(lblSubtotal, String.format("PHP %.2f", baseFee));
        setLabelText(lblDiscount, String.format("- PHP %.2f", discount));
        setLabelText(lblTotalAmount, String.format("PHP %.2f", finalTotal));
        setLabelText(lblTotal, String.format("PHP %.2f", finalTotal));
    }

    /**
     * Finalizes the Payment object through ParkingFacade, marks it PAID, releases the
     * parking slot, updates RecordsHistoryForm, and displays a branded receipt.
     */
    private void handleConfirmPayment() {
        if (currentPayment == null) return;

        Payment_Method method = (cmbPaymentMethod != null && cmbPaymentMethod.getSelectedItem() != null)
                ? (Payment_Method) cmbPaymentMethod.getSelectedItem()
                : Payment_Method.CASH;

        FeeComponent decoratedFee = buildDecoratedFee();
        double finalTotal = decoratedFee.getAmount();
        double effectiveRate = (baseFee > 0.0) ? Math.max(0.0, baseFee - finalTotal) / baseFee : 0.0;

        try {
            boolean success = parkingFacade.completeCheckout(currentPayment, method, effectiveRate);
            if (success) {
                if (btnConfirmPayment != null) {
                    btnConfirmPayment.setEnabled(false);
                }

                setLabelText(lblStatus, currentPayment.getPaymentStatus().name());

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

                Window window = SwingUtilities.getWindowAncestor(mainPanel);
                if (window != null) {
                    window.dispose();
                }
            }
        } catch (ParkingException ex) {
            // Catch checkout validation errors thrown by ParkingFacade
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
            Vehicle sampleVehicle = VehicleFactory.createVehicle(Vehicle_Type.CAR, "ABC-1234");
            Parking_Slot sampleSlot = new Parking_Slot("C-01", Vehicle_Type.CAR);
            sampleSlot.assignVehicle(sampleVehicle);

            LocalDateTime entry = LocalDateTime.now().minusHours(2);
            LocalDateTime exit = LocalDateTime.now();

            Ticket sampleTicket = new Ticket(entry, sampleVehicle, sampleSlot);
            sampleTicket.setExitTime(exit);

            Payment samplePayment = new Payment(
                    "PAY-TEST01",
                    sampleTicket,
                    sampleVehicle.getHourlyRate(),
                    Payment_Method.CASH
            );
            sampleTicket.setPayment(samplePayment);

            JFrame frame = new JFrame();
            BrandTheme.apply(frame, "Checkout");
            frame.setContentPane(
                    new CheckoutPaymentForm(sampleTicket, samplePayment, "TKT-TEST01", entry, exit, null).getMainPanel()
            );
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.pack();
            frame.setSize(520, 360);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}