import javax.swing.*;
import java.awt.*;
import java.time.LocalDateTime;
import java.util.UUID;

public class CheckoutPaymentForm {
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
    private Payment currentPayment;
    private final String ticketId;
    private final Runnable onPaymentSuccess;
    private double baseFee;

    public CheckoutPaymentForm(Ticket ticket) {
        this(ticket, ticket != null ? ticket.getPayment() : null, "TKT-SESSION", LocalDateTime.now(), LocalDateTime.now(), null);
    }

    public CheckoutPaymentForm(Ticket ticket, Payment existingPayment) {
        this(ticket, existingPayment, "TKT-SESSION", LocalDateTime.now(), LocalDateTime.now(), null);
    }

    public CheckoutPaymentForm(
            Ticket ticket,
            Payment existingPayment,
            String ticketId,
            LocalDateTime entryTime,
            LocalDateTime exitTime
    ) {
        this(ticket, existingPayment, ticketId, entryTime, exitTime, null);
    }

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
        this.onPaymentSuccess = onPaymentSuccess;

        if (cmbPaymentMethod != null) {
            cmbPaymentMethod.setModel(new DefaultComboBoxModel<>(Payment_Method.values()));
        }
        populateTicketDetails();
        recalculateTotal();

        if (chkDiscount != null) {
            chkDiscount.addActionListener(e -> recalculateTotal());
        }

        if (btnConfirmPayment != null) {
            btnConfirmPayment.addActionListener(e -> handleConfirmPayment());
        }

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

        BrandTheme.styleHeaders(mainPanel);
    }

    private void setLabelText(JLabel label, String text) {
        if (label != null) {
            label.setText(text);
        }
    }

    private void populateTicketDetails() {
        if (ticket == null) return;

        String slotText = ticket.getSlot() != null ? ticket.getSlot().getSlotID() : "-";

        setLabelText(lblTicketId, ticketId);
        setLabelText(lblSlotId, slotText);

        long hours = (long) Math.max(1.0, Math.ceil(ticket.getDuration()));
        setLabelText(lblDuration, hours + " hr(s)");

        double hourlyRate = (ticket.getVehicle() != null)
                ? ticket.getVehicle().getHourlyRate()
                : Vehicle_Type.CAR.getHourlyRate();

        if (currentPayment == null) {
            String paymentId = "PAY-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            currentPayment = new Payment(paymentId, ticket, hourlyRate, Payment_Method.CASH);
        }

        currentPayment.applyDiscount(0.0);
        baseFee = currentPayment.getTotalAmount();

        setLabelText(lblStatus, currentPayment.getPaymentStatus().name());
    }

    private FeeComponent buildDecoratedFee() {
        FeeComponent fee = new BaseParkingFee(baseFee);
        if (chkDiscount != null && chkDiscount.isSelected()) {
            fee = new PwdSeniorDiscountDecorator(fee);
        }
        return fee;
    }

    private void recalculateTotal() {
        if (currentPayment == null) return;

        FeeComponent decoratedFee = buildDecoratedFee();
        double finalTotal = decoratedFee.getAmount();
        double discount = Math.max(0.0, baseFee - finalTotal);
        double effectiveRate = (baseFee > 0.0) ? (discount / baseFee) : 0.0;

        currentPayment.applyDiscount(effectiveRate);

        setLabelText(lblTotalAmount, String.format("PHP %.2f", finalTotal));
    }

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
            JOptionPane.showMessageDialog(
                    mainPanel,
                    ex.getMessage(),
                    "Checkout Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public JPanel getMainPanel() {
        return mainPanel;
    }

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