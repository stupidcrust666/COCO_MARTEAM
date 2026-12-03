import javax.swing.*;
import java.awt.*;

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
    private final Payment currentPayment;
    private final Runnable onPaymentSuccess;
    private double baseFee;

public CheckoutPaymentForm(Ticket ticket, Runnable onPaymentSuccess) {
        this.ticket = ticket;
        this.currentPayment = ticket.getPayment();
        this.onPaymentSuccess = onPaymentSuccess;

        cmbPaymentMethod.setModel(new DefaultComboBoxModel<>(Payment_Method.values()));
        populateTicketDetails();
        recalculateTotal();

chkDiscount.addActionListener(e -> recalculateTotal());

btnConfirmPayment.addActionListener(e -> handleConfirmPayment());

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

private void populateTicketDetails() {
        lblTicketId.setText(ticket.getTicketId());
        lblSlotId.setText(ticket.getSlot().getSlotID());
        lblDuration.setText(ticket.getBilledHours() + " hr(s)");

currentPayment.applyDiscount(0.0);
        baseFee = currentPayment.getTotalAmount();

        lblStatus.setText(currentPayment.getPaymentStatus().name());
    }

private FeeComponent buildDecoratedFee() {
        FeeComponent fee = new BaseParkingFee(baseFee);
        if (chkDiscount.isSelected()) {
            fee = new PwdSeniorDiscountDecorator(fee);
        }
        return fee;
    }

private double getEffectiveDiscountRate(FeeComponent decoratedFee) {
        if (baseFee <= 0.0) {
            return 0.0;
        }
        double discount = Math.max(0.0, baseFee - decoratedFee.getAmount());
        return discount / baseFee;
    }

private void recalculateTotal() {
        FeeComponent decoratedFee = buildDecoratedFee();
        currentPayment.applyDiscount(getEffectiveDiscountRate(decoratedFee));
        lblTotalAmount.setText(String.format("PHP %.2f", decoratedFee.getAmount()));
    }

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