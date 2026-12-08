import javax.swing.*;
import java.awt.*;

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

    public CheckoutPaymentForm(Ticket ticket, Runnable onPaymentSuccess) {
        this.ticket = ticket;
        this.currentPayment = ticket.getPayment();
        this.onPaymentSuccess = onPaymentSuccess;

        cmbPaymentMethod.setModel(new DefaultComboBoxModel<>(Payment_Method.values()));
        populateTicketDetails();

        chkDiscount.setSelected(ticket.isPwdSeniorDiscount());
        chkDiscount.setEnabled(false);

        recalculateTotal();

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
        lblStatus.setText(currentPayment.getPaymentStatus().name());
    }

    private void recalculateTotal() {
        double baseFee = ticket.getBaseFeeAmount();
        FeeComponent decoratedFee = ticket.getDecoratedFee();
        currentPayment.applyDiscount(ticket.getEffectiveDiscountRate());

        if (ticket.isPwdSeniorDiscount()) {
            lblTotalAmount.setText(String.format(
                    "<html><span style='color:#9AA0A6;'><s>PHP %.2f</s></span>   <b>PHP %.2f</b></html>",
                    baseFee,
                    decoratedFee.getAmount()
            ));
        } else {
            lblTotalAmount.setText(String.format("PHP %.2f", decoratedFee.getAmount()));
        }
    }

    private void handleConfirmPayment() {
        Payment_Method method = (Payment_Method) cmbPaymentMethod.getSelectedItem();
        if (method == null) {
            method = Payment_Method.CASH;
        }

        FeeComponent decoratedFee = ticket.getDecoratedFee();
        double effectiveRate = ticket.getEffectiveDiscountRate();

        try {
            boolean success = parkingFacade.completeCheckout(currentPayment, method, effectiveRate);
            if (success) {
                finishCheckout(method, decoratedFee);
            }
        } catch (ParkingException ex) {
            if (currentPayment.getPaymentStatus() == Payment_Status.PAID) {
                // The payment went through; only the history file could not be updated
                JOptionPane.showMessageDialog(
                        mainPanel,
                        ex.getMessage(),
                        "Payment Recorded - History Warning",
                        JOptionPane.WARNING_MESSAGE
                );
                finishCheckout(method, decoratedFee);
            } else {
                JOptionPane.showMessageDialog(
                        mainPanel,
                        ex.getMessage(),
                        "Checkout Error",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        }
    }

    private void finishCheckout(Payment_Method method, FeeComponent decoratedFee) {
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

    public JPanel getMainPanel() {
        return mainPanel;
    }
}
