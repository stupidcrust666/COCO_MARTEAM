import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class SmartParking {
    // Swing UI components bound to SmartParking.form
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

    private DefaultTableModel tableModel;
    private ParkingLotAnimatorPanel mapPanel;
    private boolean isSyncingSelection = false;

    private JFrame historyFrame;
    private RecordsHistoryForm historyForm;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("hh:mm a");

    static {
        try {
            RecordRepository.clearPendingRecords();
        } catch (ParkingException ex) {
            JOptionPane.showMessageDialog(null, ex.getMessage(), "History File Error", JOptionPane.ERROR_MESSAGE);
        }
        initializeSlots();
    }

    public SmartParking() {
        cmbVehicleType.setModel(new DefaultComboBoxModel<>(Vehicle_Type.values()));

        String[] columns = {"Slot ID", "Allowed Type", "Status", "Plate Number", "Entry Time", "Discount"};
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
        configureTableRenderers();

        mapPanel = new ParkingLotAnimatorPanel(parkingSlots);
        attachSideBySideMap();
        setupTwoWaySelectionSync();

        refreshSlotTable();

        btnCheckIn.addActionListener(e -> handleCheckIn());
        txtPlateNumber.addActionListener(e -> handleCheckIn());
        btnCheckOut.addActionListener(e -> handleCheckOut());
        btnHistory.addActionListener(e -> openHistory());
        btnLogout.addActionListener(e -> handleLogout());

        BrandTheme.styleHeaders(mainPanel);
    }

    private void attachSideBySideMap() {
        Container scrollContainer = SwingUtilities.getAncestorOfClass(JScrollPane.class, tblParkingSlots);
        if (!(scrollContainer instanceof JScrollPane scrollPane)) return;
        Container parent = scrollPane.getParent();
        if (parent == null) return;

        Object constraints = null;
        LayoutManager lm = parent.getLayout();
        if (lm != null && lm.getClass().getName().contains("GridLayoutManager")) {
            try {
                constraints = lm.getClass()
                        .getMethod("getConstraintsForComponent", Component.class)
                        .invoke(lm, scrollPane);
            } catch (Exception ignored) {
            }
        }

        int zIndex = parent.getComponentZOrder(scrollPane);
        parent.remove(scrollPane);

        scrollPane.setMinimumSize(new Dimension(470, 420));
        mapPanel.setMinimumSize(new Dimension(540, 420));

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, scrollPane, mapPanel);
        splitPane.setResizeWeight(0.45);
        splitPane.setDividerLocation(510);
        splitPane.setOneTouchExpandable(true);
        splitPane.setBorder(BorderFactory.createEmptyBorder());

        if (constraints != null) {
            parent.add(splitPane, constraints, zIndex);
        } else {
            parent.add(splitPane, zIndex);
        }
    }

    private void setupTwoWaySelectionSync() {
        tblParkingSlots.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || isSyncingSelection) return;
            int row = tblParkingSlots.getSelectedRow();
            isSyncingSelection = true;
            try {
                if (row >= 0) {
                    String slotId = String.valueOf(tableModel.getValueAt(row, 0));
                    mapPanel.setSelectedSlotId(slotId);
                    Parking_Slot slot = findSlotById(slotId);
                    if (slot != null) {
                        if (!slot.isOccupied()) {
                            cmbVehicleType.setSelectedItem(slot.getAllowedType());
                        }
                        updateSlotStatusBanner(slot);
                    }
                } else {
                    mapPanel.clearSelection();
                    refreshSlotSummaryOnly(null);
                }
            } finally {
                isSyncingSelection = false;
            }
        });

        mapPanel.setOnSlotSelected(slot -> {
            if (isSyncingSelection || slot == null) return;
            isSyncingSelection = true;
            try {
                for (int r = 0; r < tableModel.getRowCount(); r++) {
                    if (slot.getSlotID().equals(String.valueOf(tableModel.getValueAt(r, 0)))) {
                        tblParkingSlots.setRowSelectionInterval(r, r);
                        tblParkingSlots.scrollRectToVisible(tblParkingSlots.getCellRect(r, 0, true));
                        break;
                    }
                }
                if (!slot.isOccupied()) {
                    cmbVehicleType.setSelectedItem(slot.getAllowedType());
                }
                updateSlotStatusBanner(slot);
            } finally {
                isSyncingSelection = false;
            }
        });
    }

    private void updateSlotStatusBanner(Parking_Slot slot) {
        if (!slot.isOccupied()) {
            refreshSlotSummaryOnly("Selected Available Slot: " + slot.getSlotID()
                    + " (" + slot.getAllowedType() + ") • Ticket: None");
        } else {
            Ticket t = slot.getCurrentTicket();
            String ticketCode = (t != null) ? t.getTicketId() : "-";
            String plate = slot.getParkedVehicle().getPlateNum();
            String entry = (t != null) ? t.getEntryTime().format(TIME_FORMATTER) : "-";
            String disc = (t != null && t.isPwdSeniorDiscount()) ? " | 20% OFF" : "";
            refreshSlotSummaryOnly("Selected Occupied Slot: " + slot.getSlotID()
                    + " (" + slot.getAllowedType() + ") • Ticket: " + ticketCode
                    + " | " + plate + " | In: " + entry + disc);
        }
    }

    private void configureTableRenderers() {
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

        tblParkingSlots.getColumnModel().getColumn(5).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.CENTER);

                if (value != null && value.toString().startsWith("20%")) {
                    c.setFont(c.getFont().deriveFont(Font.BOLD));
                    if (!isSelected) {
                        c.setForeground(new Color(245, 195, 25));
                    }
                } else {
                    c.setFont(table.getFont());
                    if (!isSelected) {
                        c.setForeground(table.getForeground());
                    }
                }
                return c;
            }
        });
    }

    private static void initializeSlots() {
        for (int i = 1; i <= 5; i++) parkingSlots.add(new Parking_Slot("C-0" + i, Vehicle_Type.CAR));
        for (int i = 1; i <= 5; i++) parkingSlots.add(new Parking_Slot("M-0" + i, Vehicle_Type.MOTORCYCLE));
        for (int i = 1; i <= 5; i++) parkingSlots.add(new Parking_Slot("V-0" + i, Vehicle_Type.VAN));
    }

    private static Parking_Slot findSlotById(String slotId) {
        if (slotId == null) return null;
        for (Parking_Slot slot : parkingSlots) {
            if (slot.getSlotID().equals(slotId)) return slot;
        }
        return null;
    }

    private String getActiveSelectedSlotId() {
        int row = tblParkingSlots.getSelectedRow();
        if (row >= 0) {
            return String.valueOf(tableModel.getValueAt(row, 0));
        }
        return mapPanel.getSelectedSlotId();
    }

    private void showMessage(String message, String title, int messageType) {
        JOptionPane.showMessageDialog(mainPanel, message, title, messageType);
    }

    private static String normalizePlate(String text) {
        if (text == null) return "";

        String cleaned = text.trim().toUpperCase().replace("-", " ");
        StringBuilder result = new StringBuilder();
        boolean previousWasSpace = false;

        for (int i = 0; i < cleaned.length(); i++) {
            char c = cleaned.charAt(i);
            if (Character.isWhitespace(c)) {
                if (!previousWasSpace) {
                    result.append(' ');
                }
                previousWasSpace = true;
            } else {
                result.append(c);
                previousWasSpace = false;
            }
        }
        return result.toString();
    }

    private static boolean hasOnlyPlateCharacters(String plate) {
        for (int i = 0; i < plate.length(); i++) {
            char c = plate.charAt(i);
            boolean allowed = (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == ' ';
            if (!allowed) {
                return false;
            }
        }
        return true;
    }

    private void handleCheckIn() {
        if (mapPanel.isAnimating()) {
            showMessage("Please wait for the current vehicle animation to finish.", "Busy", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        String rawPlate = normalizePlate(txtPlateNumber.getText());

        if (rawPlate.isEmpty()) {
            showMessage("Please enter a vehicle plate number.", "Missing Plate Number", JOptionPane.WARNING_MESSAGE);
            txtPlateNumber.requestFocus();
            return;
        }

        if (rawPlate.length() < 3 || rawPlate.length() > 8 || !hasOnlyPlateCharacters(rawPlate)) {
            showMessage("Plate number must be 3 to 8 characters (letters, numbers, spaces, or hyphens only).",
                    "Invalid Plate Format", JOptionPane.WARNING_MESSAGE);
            txtPlateNumber.requestFocus();
            return;
        }

        for (Parking_Slot slot : parkingSlots) {
            if (slot.isOccupied() && slot.getParkedVehicle() != null
                    && rawPlate.equalsIgnoreCase(slot.getParkedVehicle().getPlateNum())) {
                showMessage("Vehicle " + rawPlate + " is already parked in slot " + slot.getSlotID() + ".",
                        "Duplicate Vehicle", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        Vehicle_Type selectedType = (Vehicle_Type) cmbVehicleType.getSelectedItem();
        if (selectedType == null) {
            selectedType = Vehicle_Type.CAR;
        }

        // Only honor the selected slot if it is actually available
        Parking_Slot selected = findSlotById(getActiveSelectedSlotId());
        Parking_Slot targetSlot = (selected != null && !selected.isOccupied()) ? selected : null;

        if (targetSlot == null) {
            for (Parking_Slot slot : parkingSlots) {
                if (!slot.isOccupied() && slot.getAllowedType() == selectedType) {
                    targetSlot = slot;
                    break;
                }
            }
            if (targetSlot == null) {
                showMessage("No available slots left for " + selectedType + ".", "Zone Full", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        try {
            Ticket ticket = parkingFacade.checkInVehicle(targetSlot, selectedType, rawPlate, LocalDateTime.now());

            int discountChoice = JOptionPane.showConfirmDialog(
                    mainPanel,
                    "Apply 20% PWD / Senior Citizen discount for " + rawPlate + "?",
                    "Apply 20% Discount",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE
            );
            boolean hasDiscount = (discountChoice == JOptionPane.YES_OPTION);
            ticket.setPwdSeniorDiscount(hasDiscount);

            txtPlateNumber.setText("");
            clearBothSelections();
            txtPlateNumber.requestFocus();
            refreshSlotTable();
            refreshHistory();
            refreshSlotSummaryOnly("Driving " + rawPlate + " to slot " + targetSlot.getSlotID() + "...");

            final Parking_Slot parkedSlot = targetSlot;
            final String discountNote = hasDiscount ? "\nDiscount: 20% PWD / Senior Applied" : "\nDiscount: None";

            mapPanel.startDriveInAnimation(ticket, () -> {
                mapPanel.repaint();
                refreshSlotSummaryOnly(null);
                showMessage("Vehicle " + rawPlate + " (" + ticket.getVehicle().getVehicleCategory() + ") parked in slot "
                                + parkedSlot.getSlotID() + "." + discountNote + "\nIssued Ticket Number: " + ticket.getTicketId(),
                        "Check-In Successful", JOptionPane.INFORMATION_MESSAGE);
            });
        } catch (ParkingException ex) {
            showMessage(ex.getMessage(), "Check-In Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleCheckOut() {
        if (mapPanel.isAnimating()) {
            showMessage("Please wait for the current vehicle animation to finish.", "Busy", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        String slotId = getActiveSelectedSlotId();
        if (slotId == null) {
            showMessage("Please select an occupied slot in the table or on the 3D map first.",
                    "No Slot Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Parking_Slot selectedSlot = findSlotById(slotId);
        if (selectedSlot == null || !selectedSlot.isOccupied()) {
            showMessage("Slot " + slotId + " is currently empty. Select an OCCUPIED slot to check out.",
                    "Slot Empty", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Ticket ticket = selectedSlot.getCurrentTicket();
        if (ticket == null) {
            showMessage("Slot " + slotId + " has no active ticket.", "No Active Ticket", JOptionPane.WARNING_MESSAGE);
            return;
        }
        ticket.setExitTime(LocalDateTime.now());

        final Vehicle departingVehicle = selectedSlot.getParkedVehicle();

        Runnable onPaymentSuccess = () -> {
            clearBothSelections();
            refreshSlotTable();
            refreshHistory();
            refreshSlotSummaryOnly("Beaming up " + departingVehicle.getPlateNum() + " from " + selectedSlot.getSlotID() + "...");

            mapPanel.startCheckoutUfoAnimation(selectedSlot, departingVehicle, () -> {
                mapPanel.repaint();
                refreshSlotSummaryOnly(null);
            });
        };

        JFrame checkoutFrame = new JFrame();
        BrandTheme.apply(checkoutFrame, "Checkout");
        checkoutFrame.setContentPane(new CheckoutPaymentForm(ticket, onPaymentSuccess).getMainPanel());
        checkoutFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        checkoutFrame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                // If the payment was not completed (Cancel button or the X), the car is still parked
                Payment payment = ticket.getPayment();
                if (payment == null || payment.getPaymentStatus() != Payment_Status.PAID) {
                    ticket.setExitTime(null);
                }
            }
        });
        checkoutFrame.setSize(520, 360);
        checkoutFrame.setLocationRelativeTo(mainPanel);
        checkoutFrame.setVisible(true);
    }

    private void clearBothSelections() {
        isSyncingSelection = true;
        try {
            tblParkingSlots.clearSelection();
            mapPanel.clearSelection();
        } finally {
            isSyncingSelection = false;
        }
    }

    private void openHistory() {
        if (historyFrame != null && historyFrame.isDisplayable()) {
            if ((historyFrame.getExtendedState() & JFrame.ICONIFIED) != 0) {
                historyFrame.setExtendedState(JFrame.NORMAL);
            }
            historyFrame.toFront();
            return;
        }

        historyForm = new RecordsHistoryForm();
        historyFrame = new JFrame();
        BrandTheme.apply(historyFrame, "Parking & Payment History");
        historyFrame.setContentPane(historyForm.getMainPanel());
        historyFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        historyFrame.setMinimumSize(new Dimension(740, 440));
        historyFrame.pack();
        historyFrame.setLocationRelativeTo(mainPanel);
        historyFrame.setVisible(true);
    }

    private void refreshHistory() {
        if (historyForm != null && historyFrame != null && historyFrame.isDisplayable()) {
            historyForm.refreshTable();
        }
    }

    private void handleLogout() {
        int activeCount = 0;
        for (Parking_Slot slot : parkingSlots) {
            if (slot.isOccupied()) activeCount++;
        }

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
            BrandTheme.switchWindow(mainPanel, new LoginForm().getMainPanel(), "Login", null);
        }
    }

    private void refreshSlotTable() {
        String previousSelection = getActiveSelectedSlotId();
        isSyncingSelection = true;
        try {
            tableModel.setRowCount(0);
            int rowToRestore = -1;

            for (int i = 0; i < parkingSlots.size(); i++) {
                Parking_Slot slot = parkingSlots.get(i);
                if (!slot.isOccupied()) {
                    tableModel.addRow(new Object[]{
                            slot.getSlotID(), slot.getAllowedType().name(), "AVAILABLE", "-", "-", "-"
                    });
                } else {
                    String plate = slot.getParkedVehicle().getPlateNum();
                    Ticket ticket = slot.getCurrentTicket();
                    String timeText = (ticket != null) ? ticket.getEntryTime().format(TIME_FORMATTER) : "-";
                    String discountText = (ticket != null && ticket.isPwdSeniorDiscount()) ? "20% OFF" : "-";
                    tableModel.addRow(new Object[]{
                            slot.getSlotID(), slot.getAllowedType().name(), "OCCUPIED", plate, timeText, discountText
                    });
                }

                if (previousSelection != null && previousSelection.equals(slot.getSlotID())) {
                    rowToRestore = i;
                }
            }

            if (rowToRestore >= 0) {
                tblParkingSlots.setRowSelectionInterval(rowToRestore, rowToRestore);
            }
        } finally {
            isSyncingSelection = false;
        }

        refreshSlotSummaryOnly(null);
        mapPanel.repaint();
    }

    private void refreshSlotSummaryOnly(String extraStatus) {
        int availableCount = 0;
        for (Parking_Slot slot : parkingSlots) {
            if (!slot.isOccupied()) availableCount++;
        }
        String base = "Available Slots: " + availableCount + " / " + parkingSlots.size();
        lblSlotSummary.setText(extraStatus != null ? base + "   •   " + extraStatus : base);
    }

    public JPanel getMainPanel() {
        return mainPanel;
    }

    public static Ticket findActiveTicketById(String ticketId) {
        if (ticketId == null || ticketId.trim().isEmpty()) return null;
        String target = ticketId.trim();
        for (Parking_Slot slot : parkingSlots) {
            if (slot.isOccupied() && slot.getCurrentTicket() != null) {
                Ticket ticket = slot.getCurrentTicket();
                if (target.equalsIgnoreCase(ticket.getTicketId())) {
                    return ticket;
                }
            }
        }
        return null;
    }
}
