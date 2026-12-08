import javax.swing.*;
import java.awt.*;
import java.time.format.DateTimeFormatter;

/**
 * Displays live parking session details and reads decorated fee totals directly from Ticket.
 */
public class DriverTicketDetailsForm {
    // Swing UI components bound to DriverTicketDetailsForm.form
    private JPanel mainPanel;
    private JLabel lblTitle;
    private JLabel lblTicketId;
    private JLabel lblVehicleType;
    private JLabel lblSlotId;
    private JLabel lblEntryTime;
    private JLabel lblDuration;
    private JLabel lblDiscount;
    private JLabel lblCurrentFee;
    private JButton viewParkingSlotButton;
    private JButton btnBackToSearch;

    private final Ticket ticket;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("hh:mm a");

    public DriverTicketDetailsForm(Ticket ticket) {
        this.ticket = ticket;

        populateTicketDetails();

        viewParkingSlotButton.addActionListener(e -> open3DParkingView());
        btnBackToSearch.addActionListener(e ->
                BrandTheme.switchWindow(mainPanel, new DriverKioskSearchForm().getMainPanel(),
                        "Driver Kiosk", new Dimension(460, 260))
        );

        BrandTheme.styleHeaders(mainPanel);
    }

    private void populateTicketDetails() {
        Vehicle vehicle = ticket.getVehicle();
        Parking_Slot slot = ticket.getSlot();

        lblTicketId.setText(ticket.getTicketId());
        lblVehicleType.setText(vehicle.getVehicleCategory());
        lblSlotId.setText(slot.getSlotID() + " (" + slot.getAllowedType().name() + " Zone)");
        lblEntryTime.setText(ticket.getEntryTime().format(TIME_FORMATTER));
        lblDuration.setText(ticket.getBilledHours() + " hr(s)");

        double regularAmount = ticket.getBaseFeeAmount();
        FeeComponent decoratedFee = ticket.getDecoratedFee();

        if (ticket.isPwdSeniorDiscount()) {
            lblDiscount.setText("20% PWD / Senior Discount");
            lblCurrentFee.setText(String.format(
                    "<html><span style='color:#9AA0A6;'><s>PHP %.2f</s></span>   <b>PHP %.2f</b></html>",
                    regularAmount,
                    decoratedFee.getAmount()
            ));
        } else {
            lblDiscount.setText("None (0%)");
            lblCurrentFee.setText(String.format("PHP %.2f", decoratedFee.getAmount()));
        }
    }

    private void open3DParkingView() {
        Window parentWindow = SwingUtilities.getWindowAncestor(mainPanel);
        JDialog mapDialog = new JDialog(
                parentWindow,
                "3D Parking Slot View - " + ticket.getSlot().getSlotID(),
                Dialog.ModalityType.APPLICATION_MODAL
        );
        mapDialog.setContentPane(new DriverParkingMapForm(ticket).getMainPanel());
        mapDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        mapDialog.pack();
        mapDialog.setLocationRelativeTo(parentWindow);
        mapDialog.setVisible(true);
    }

    public JPanel getMainPanel() {
        return mainPanel;
    }
}