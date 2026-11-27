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

/**
 * Main dashboard for the COCO MARTEAM Smart Parking Management System.
 * Manages slot allocation by Vehicle_Type, delegates check-in operations to ParkingFacade,
 * catches ParkingException errors, and launches CheckoutPaymentForm and RecordsHistoryForm.
 */
public class SmartParking {
    // Swing UI components automatically bound to SmartParking.form via their field names
    private JPanel mainPanel;
    private JTextField txtPlateNumber;
    private JComboBox<Vehicle_Type> cmbVehicleType;
    private JButton btnCheckIn;
    private JTable tblParkingSlots;
    private JLabel lblSlotSummary;
    private JButton btnHistory;
    private JButton btnCheckOut;
    private JButton btnLogout;

    // Facade coordinating VehicleFactory, Ticket, Payment, and CSV persistence
    private final ParkingFacade parkingFacade = new ParkingFacade();

    // In-memory parking slots, active tickets, metadata, and pending payments keyed by slotID
    private final List<Parking_Slot> parkingSlots = new ArrayList<>();
    private final Map<String, Ticket> activeTickets = new HashMap<>();
    private final Map<String, String> activeTicketIds = new HashMap<>();
    private final Map<String, LocalDateTime> activeEntryTimes = new HashMap<>();
    private final Map<String, Payment> activePayments = new HashMap<>();

    // Table model backing tblParkingSlots
    private DefaultTableModel tableModel;

    // Formatter for displaying readable entry timestamps in the table
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("hh:mm a");

    /**
     * Initializes the dashboard, cleans up orphaned PENDING records from prior runs,
     * sets up 10 typed parking slots, configures the read-only slot table, and attaches listeners.
     */
    public SmartParking() {
        // Purge unfinished PENDING records from previous closed sessions since slots reset on startup
        RecordsHistoryForm.clearPendingRecords();

        // Populate vehicle type dropdown directly from the Vehicle_Type enum
        cmbVehicleType.setModel(new DefaultComboBoxModel<>(Vehicle_Type.values()));

        // Initialize 10 parking slots grouped by Vehicle_Type (4 Cars, 4 Motorcycles, 2 Vans)
        initializeSlots();

        // Set up read-only table columns so users cannot manually edit slot cells
        String[] columns = {"Slot ID", "Allowed Type", "Status", "Plate Number", "Entry Time"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Prevents accidental editing during live testing
            }
        };
        tblParkingSlots.setModel(tableModel);
        tblParkingSlots.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblParkingSlots.getTableHeader().setReorderingAllowed(false);
        tblParkingSlots.setRowHeight(24);
        configureStatusRenderer();

        // Render initial slot state and availability counter
        refreshSlotTable();

        // Listener 1: Park / Check In vehicle into an available slot of matching Vehicle_Type
        btnCheckIn.addActionListener(e -> handleCheckIn());
        txtPlateNumber.addActionListener(e -> handleCheckIn()); // Allow pressing Enter to park

        // Listener 2: Check Out selected occupied slot and launch CheckoutPaymentForm
        btnCheckOut.addActionListener(e -> handleCheckOut());

        // Listener 3: Open RecordsHistoryForm in a secondary window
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

        // Listener 4: Logout and return cleanly to LoginForm
        btnLogout.addActionListener(e -> handleLogout());

        // Enlarge and bold the top Smart Parking Dashboard header label
        BrandTheme.styleHeaders(mainPanel);
    }

    /**
     * Color-codes the Status column (green for AVAILABLE, red for OCCUPIED).
     */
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

    /**
     * Creates 10 default slots across CAR, MOTORCYCLE, and VAN zones.
     */
    private void initializeSlots() {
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

    /**
     * Validates plate input, checks for duplicate active plates, delegates
     * check-in creation and persistence to ParkingFacade, and catches ParkingException.
     */
    private void handleCheckIn() {
        String rawPlate = txtPlateNumber.getText() != null ? txtPlateNumber.getText().trim().toUpperCase() : "";

        // Guard 1: Empty plate number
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

        // Guard 2: Basic format check
        if (rawPlate.length() < 3 || !rawPlate.matches("[A-Z0-9 -]+")) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Plate number must be at least 3 characters (letters, numbers, spaces, or hyphens only).",
                    "Invalid Plate Format",
                    JOptionPane.WARNING_MESSAGE
            );
            txtPlateNumber.requestFocus();
            return;
        }

        // Guard 3: Prevent duplicate active plate numbers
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
            // User clicked a specific row in the table: resolve that exact slot
            String chosenSlotId = String.valueOf(tableModel.getValueAt(selectedRow, 0));
            for (Parking_Slot slot : parkingSlots) {
                if (slot.getSlotID().equals(chosenSlotId)) {
                    targetSlot = slot;
                    break;
                }
            }
        } else {
            // No row selected: auto-assign the first unoccupied slot matching selectedType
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

        // Delegate Vehicle creation (VehicleFactory), Ticket, Payment, and CSV logging to ParkingFacade
        LocalDateTime now = LocalDateTime.now();
        try {
            Ticket ticket = parkingFacade.checkInVehicle(targetSlot, selectedType, rawPlate, now);

            Payment pendingPayment = ticket.getPayment();
            String ticketId = pendingPayment != null && pendingPayment.getPaymentID() != null
                    ? pendingPayment.getPaymentID().replace("PAY-", "TKT-")
                    : "TKT-ACTIVE";

            // Store active session references keyed by slotID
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
            // Catch business-rule validation errors thrown by ParkingFacade
            JOptionPane.showMessageDialog(
                    mainPanel,
                    ex.getMessage(),
                    "Check-In Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    /**
     * Validates row selection and opens CheckoutPaymentForm.
     * The slot remains OCCUPIED until payment is actually confirmed; if the user
     * clicks Cancel or closes the checkout dialog, the vehicle stays parked.
     */
    private void handleCheckOut() {
        int selectedRow = tblParkingSlots.getSelectedRow();

        // Guard 1: No row selected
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

        // Guard 2: Selected slot is currently available (not occupied)
        if (selectedSlot == null || !selectedSlot.isOccupied()) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Slot " + slotId + " is currently empty. Select an OCCUPIED slot to check out.",
                    "Slot Empty",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        // Peek at active ticket, metadata, and pending payment without removing them yet
        LocalDateTime exitTime = LocalDateTime.now();
        String ticketId = activeTicketIds.getOrDefault(slotId, "TKT-FALLBACK");
        LocalDateTime entryTime = activeEntryTimes.getOrDefault(slotId, exitTime);

        Ticket ticket = activeTickets.get(slotId);
        if (ticket == null) {
            ticket = new Ticket(entryTime, selectedSlot.getParkedVehicle(), selectedSlot);
        }
        Payment pendingPayment = activePayments.get(slotId);

        // Stamp provisional exitTime for fee calculation (overwritten if payment is confirmed later)
        ticket.setExitTime(exitTime);

        // Callback that runs ONLY after Confirm Payment succeeds via ParkingFacade
        Runnable onPaymentSuccess = () -> {
            activeTickets.remove(slotId);
            activeTicketIds.remove(slotId);
            activeEntryTimes.remove(slotId);
            activePayments.remove(slotId);
            refreshSlotTable();
        };

        // Open CheckoutPaymentForm sized wide enough so the full branded title displays cleanly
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

    /**
     * Confirms logout and switches back to the LoginForm window.
     */
    private void handleLogout() {
        int confirm = JOptionPane.showConfirmDialog(
                mainPanel,
                "Are you sure you want to log out?",
                "Confirm Logout",
                JOptionPane.YES_NO_OPTION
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

    /**
     * Rebuilds the slot table rows and updates the "Available Slots: X / 10" counter.
     */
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

    /**
     * Exposes the root JPanel so LoginForm can launch the dashboard.
     *
     * @return The root JPanel of SmartParking
     */
    public JPanel getMainPanel() {
        return mainPanel;
    }

    /**
     * Standalone entry point for testing SmartParking independently.
     */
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