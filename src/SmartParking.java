import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SmartParking {
    private JPanel mainPanel;
    private JTextField txtPlateNumber;
    private JComboBox<Vehicle_Type> cmbVehicleType;
    private JButton btnCheckIn;
    private JTable tblParkingSlots;
    private JLabel lblSlotSummary;
    private JButton btnHistory;
    private JButton btnCheckOut;
    private JButton btnLogout;

    private final ParkingFacade parkingFacade = new ParkingFacade();

    private static final List<Parking_Slot> parkingSlots = new ArrayList<>();
    private static final Map<String, Ticket> activeTickets = new HashMap<>();
    private static final Map<String, String> activeTicketIds = new HashMap<>();
    private static final Map<String, LocalDateTime> activeEntryTimes = new HashMap<>();
    private static final Map<String, Payment> activePayments = new HashMap<>();

    private DefaultTableModel tableModel;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("hh:mm a");

    static {
        RecordsHistoryForm.clearPendingRecords();
        initializeSlots();
    }

    public SmartParking() {
        cmbVehicleType.setModel(new DefaultComboBoxModel<>(Vehicle_Type.values()));

        String[] columns = {"Slot ID", "Allowed Type", "Status", "Plate Number", "Entry Time"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        tblParkingSlots.setModel(tableModel);
        tblParkingSlots.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblParkingSlots.getTableHeader().setReorderingAllowed(false);
        tblParkingSlots.setRowHeight(24);
        configureStatusRenderer();

        refreshSlotTable();

        btnCheckIn.addActionListener(e -> handleCheckIn());
        txtPlateNumber.addActionListener(e -> handleCheckIn());

        btnCheckOut.addActionListener(e -> handleCheckOut());

        btnHistory.addActionListener(e -> {
            JFrame historyFrame = new JFrame();
            BrandTheme.apply(historyFrame, "Parking & Payment History");
            historyFrame.setContentPane(new RecordsHistoryForm().getMainPanel());
            historyFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            historyFrame.setMinimumSize(new Dimension(740, 440));
            historyFrame.pack();
            historyFrame.setLocationRelativeTo(mainPanel);
            historyFrame.setVisible(true);
        });

        btnLogout.addActionListener(e -> handleLogout());

        BrandTheme.styleHeaders(mainPanel);
    }

    private void configureStatusRenderer() {
        tblParkingSlots.getColumnModel().getColumn(2).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.CENTER);
                c.setFont(c.getFont().deriveFont(Font.BOLD));

                if (!isSelected && value != null) {
                    String status = value.toString();
                    if ("AVAILABLE".equalsIgnoreCase(status)) {
                        c.setForeground(new Color(22, 130, 58));
                    } else if ("OCCUPIED".equalsIgnoreCase(status)) {
                        c.setForeground(new Color(190, 35, 35));
                    } else {
                        c.setForeground(table.getForeground());
                    }
                }
                return c;
            }
        });
    }

    private static void initializeSlots() {
        parkingSlots.add(new Parking_Slot("C-01", Vehicle_Type.CAR));
        parkingSlots.add(new Parking_Slot("C-02", Vehicle_Type.CAR));
        parkingSlots.add(new Parking_Slot("C-03", Vehicle_Type.CAR));
        parkingSlots.add(new Parking_Slot("C-04", Vehicle_Type.CAR));

        parkingSlots.add(new Parking_Slot("M-01", Vehicle_Type.MOTORCYCLE));
        parkingSlots.add(new Parking_Slot("M-02", Vehicle_Type.MOTORCYCLE));
        parkingSlots.add(new Parking_Slot("M-03", Vehicle_Type.MOTORCYCLE));
        parkingSlots.add(new Parking_Slot("M-04", Vehicle_Type.MOTORCYCLE));

        parkingSlots.add(new Parking_Slot("V-01", Vehicle_Type.VAN));
        parkingSlots.add(new Parking_Slot("V-02", Vehicle_Type.VAN));
    }

    private void handleCheckIn() {
        String rawPlate = txtPlateNumber.getText() != null
                ? txtPlateNumber.getText().trim().toUpperCase().replace("-", " ").replaceAll("\\s+", " ")
                : "";

        if (rawPlate.isEmpty()) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Please enter a vehicle plate number.",
                    "Missing Plate Number",
                    JOptionPane.WARNING_MESSAGE
            );
            txtPlateNumber.requestFocus();
            return;
        }

        if (rawPlate.length() < 3 || rawPlate.length() > 8 || !rawPlate.matches("[A-Z0-9 -]+")) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Plate number must be 3 to 8 characters (letters, numbers, spaces, or hyphens only).",
                    "Invalid Plate Format",
                    JOptionPane.WARNING_MESSAGE
            );
            txtPlateNumber.requestFocus();
            return;
        }

        for (Parking_Slot slot : parkingSlots) {
            if (slot.isOccupied() && slot.getParkedVehicle() != null
                    && rawPlate.equalsIgnoreCase(slot.getParkedVehicle().getPlateNum())) {
                JOptionPane.showMessageDialog(
                        mainPanel,
                        "Vehicle " + rawPlate + " is already parked in slot " + slot.getSlotID() + ".",
                        "Duplicate Vehicle",
                        JOptionPane.WARNING_MESSAGE
                );
                return;
            }
        }

        Vehicle_Type selectedType = (Vehicle_Type) cmbVehicleType.getSelectedItem();
        if (selectedType == null) {
            selectedType = Vehicle_Type.CAR;
        }

        Parking_Slot targetSlot = null;
        int selectedRow = tblParkingSlots.getSelectedRow();

        if (selectedRow >= 0) {
            String chosenSlotId = String.valueOf(tableModel.getValueAt(selectedRow, 0));
            for (Parking_Slot slot : parkingSlots) {
                if (slot.getSlotID().equals(chosenSlotId)) {
                    targetSlot = slot;
                    break;
                }
            }
        } else {
            for (Parking_Slot slot : parkingSlots) {
                if (!slot.isOccupied() && slot.getAllowedType() == selectedType) {
                    targetSlot = slot;
                    break;
                }
            }

            if (targetSlot == null) {
                JOptionPane.showMessageDialog(
                        mainPanel,
                        "No available slots left for " + selectedType + ".",
                        "Zone Full",
                        JOptionPane.WARNING_MESSAGE
                );
                return;
            }
        }

        LocalDateTime now = LocalDateTime.now();
        try {
            Ticket ticket = parkingFacade.checkInVehicle(targetSlot, selectedType, rawPlate, now);

            Payment pendingPayment = ticket.getPayment();
            String ticketId = pendingPayment != null && pendingPayment.getPaymentID() != null
                    ? pendingPayment.getPaymentID().replace("PAY-", "TKT-")
                    : "TKT-ACTIVE";

            activeTickets.put(targetSlot.getSlotID(), ticket);
            activeTicketIds.put(targetSlot.getSlotID(), ticketId);
            activeEntryTimes.put(targetSlot.getSlotID(), now);
            activePayments.put(targetSlot.getSlotID(), pendingPayment);

            txtPlateNumber.setText("");
            tblParkingSlots.clearSelection();
            txtPlateNumber.requestFocus();
            refreshSlotTable();

            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Vehicle " + rawPlate + " (" + ticket.getVehicle().getVehicleCategory() + ") parked in slot " + targetSlot.getSlotID() + ".",
                    "Check-In Successful",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } catch (ParkingException ex) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    ex.getMessage(),
                    "Check-In Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void handleCheckOut() {
        int selectedRow = tblParkingSlots.getSelectedRow();

        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Please select an occupied parking slot row first.",
                    "No Slot Selected",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        String slotId = String.valueOf(tableModel.getValueAt(selectedRow, 0));
        Parking_Slot selectedSlot = null;
        for (Parking_Slot slot : parkingSlots) {
            if (slot.getSlotID().equals(slotId)) {
                selectedSlot = slot;
                break;
            }
        }

        if (selectedSlot == null || !selectedSlot.isOccupied()) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Slot " + slotId + " is currently empty. Select an OCCUPIED slot to check out.",
                    "Slot Empty",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        LocalDateTime exitTime = LocalDateTime.now();
        String ticketId = activeTicketIds.getOrDefault(slotId, "TKT-FALLBACK");
        LocalDateTime entryTime = activeEntryTimes.getOrDefault(slotId, exitTime);

        Ticket ticket = activeTickets.get(slotId);
        if (ticket == null) {
            ticket = new Ticket(entryTime, selectedSlot.getParkedVehicle(), selectedSlot);
        }
        Payment pendingPayment = activePayments.get(slotId);

        ticket.setExitTime(exitTime);

        Runnable onPaymentSuccess = () -> {
            activeTickets.remove(slotId);
            activeTicketIds.remove(slotId);
            activeEntryTimes.remove(slotId);
            activePayments.remove(slotId);
            refreshSlotTable();
        };

        JFrame checkoutFrame = new JFrame();
        BrandTheme.apply(checkoutFrame, "Checkout");
        checkoutFrame.setContentPane(
                new CheckoutPaymentForm(ticket, pendingPayment, ticketId, entryTime, exitTime, onPaymentSuccess).getMainPanel()
        );
        checkoutFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        checkoutFrame.pack();
        checkoutFrame.setSize(520, 360);
        checkoutFrame.setLocationRelativeTo(mainPanel);
        checkoutFrame.setVisible(true);
    }

    private void handleLogout() {
        int activeCount = activeTickets.size();
        String message = (activeCount > 0)
                ? "There are currently " + activeCount + " active unpaid vehicle(s) that will remain parked for the next shift.\nAre you sure you want to log out?"
                : "Are you sure you want to log out?";

        int confirm = JOptionPane.showConfirmDialog(
                mainPanel,
                message,
                "Confirm Logout",
                JOptionPane.YES_NO_OPTION,
                activeCount > 0 ? JOptionPane.WARNING_MESSAGE : JOptionPane.QUESTION_MESSAGE
        );

        if (confirm == JOptionPane.YES_OPTION) {
            java.awt.Window currentWindow = SwingUtilities.getWindowAncestor(mainPanel);
            if (currentWindow != null) {
                currentWindow.dispose();
            }

            JFrame loginFrame = new JFrame();
            BrandTheme.apply(loginFrame, "Login");
            loginFrame.setContentPane(new LoginForm().getMainPanel());
            loginFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            loginFrame.pack();
            loginFrame.setSize(420, 260);
            loginFrame.setLocationRelativeTo(null);
            loginFrame.setVisible(true);
        }
    }

    private void refreshSlotTable() {
        tableModel.setRowCount(0);
        int availableCount = 0;

        for (Parking_Slot slot : parkingSlots) {
            if (!slot.isOccupied()) {
                availableCount++;
                tableModel.addRow(new Object[]{
                        slot.getSlotID(),
                        slot.getAllowedType().name(),
                        "AVAILABLE",
                        "-",
                        "-"
                });
            } else {
                Vehicle v = slot.getParkedVehicle();
                String plate = (v != null && v.getPlateNum() != null) ? v.getPlateNum() : "UNKNOWN";
                LocalDateTime recordedEntry = activeEntryTimes.get(slot.getSlotID());
                String timeText = (recordedEntry != null)
                        ? recordedEntry.format(TIME_FORMATTER)
                        : LocalDateTime.now().format(TIME_FORMATTER);
                tableModel.addRow(new Object[]{
                        slot.getSlotID(),
                        slot.getAllowedType().name(),
                        "OCCUPIED",
                        plate,
                        timeText
                });
            }
        }

        lblSlotSummary.setText("Available Slots: " + availableCount + " / " + parkingSlots.size());
    }

    public JPanel getMainPanel() {
        return mainPanel;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame();
            BrandTheme.apply(frame, "Dashboard");
            frame.setContentPane(new SmartParking().getMainPanel());
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}