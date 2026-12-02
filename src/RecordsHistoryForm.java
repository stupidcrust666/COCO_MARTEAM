import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Displays persistent parking and payment transaction history backed by parking_records.csv.
 * Supports live search by Payment ID, Slot, or Plate Number, status filtering (ALL/PAID/PENDING),
 * tracks parking duration in the Timeframe column, and requires admin authorization to clear records.
 */
public class RecordsHistoryForm {
    // Swing UI components automatically bound to RecordsHistoryForm.form
    private JPanel mainPanel;
    private JTextField txtSearch;
    private JComboBox<String> cmbStatusFilter;
    private JButton btnRefresh;
    private JButton btnClear;
    private JTable tblRecords;
    private JLabel lblTotalRecords;
    private JLabel lblTotalRevenue;
    private JButton btnClose;

    private DefaultTableModel tableModel;
    private static final Path CSV_PATH = Paths.get("parking_records.csv");
    private static final String CSV_HEADER = "PaymentID,Slot,PlateNumber,Timeframe,Method,Amount,Status";

    // Keeps active form instances synced when new check-ins or checkouts occur
    private static final List<RecordsHistoryForm> ACTIVE_INSTANCES = new ArrayList<>();

    /**
     * Initializes the history table, status filter, search bar, and action buttons.
     */
    public RecordsHistoryForm() {
        ACTIVE_INSTANCES.add(this);

        if (cmbStatusFilter != null) {
            cmbStatusFilter.setModel(new DefaultComboBoxModel<>(new String[]{"ALL", "PAID", "PENDING"}));
            cmbStatusFilter.addActionListener(e -> refreshTable());
        }

        // Set up 7 read-only columns including the Timeframe (hours parked) column
        String[] columns = {"Payment ID", "Slot", "Plate Number", "Timeframe", "Method", "Amount (PHP)", "Status"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        if (tblRecords != null) {
            tblRecords.setModel(tableModel);
            tblRecords.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            tblRecords.getTableHeader().setReorderingAllowed(false);
            tblRecords.setRowHeight(24);
            configureStatusRenderer();
        }

        // Live search filtering as the user types
        if (txtSearch != null) {
            txtSearch.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    refreshTable();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    refreshTable();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    refreshTable();
                }
            });
        }

        // Reset search input and status filter to ALL, then reload records from CSV
        if (btnRefresh != null) {
            btnRefresh.addActionListener(e -> {
                if (txtSearch != null) {
                    txtSearch.setText("");
                }
                if (cmbStatusFilter != null) {
                    cmbStatusFilter.setSelectedItem("ALL");
                }
                refreshTable();
            });
        }

        if (btnClear != null) {
            btnClear.addActionListener(e -> handleClearHistory());
        }

        if (btnClose != null) {
            btnClose.addActionListener(e -> {
                ACTIVE_INSTANCES.remove(this);
                Window window = SwingUtilities.getWindowAncestor(mainPanel);
                if (window != null) {
                    window.dispose();
                }
            });
        }

        // Enlarge and bold the top Parking and Payment History header label
        BrandTheme.styleHeaders(mainPanel);

        refreshTable();
    }

    /**
     * Color-codes the Status column (index 6: green for PAID, amber-orange for PENDING).
     */
    private void configureStatusRenderer() {
        tblRecords.getColumnModel().getColumn(6).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.CENTER);
                c.setFont(c.getFont().deriveFont(Font.BOLD));

                if (!isSelected && value != null) {
                    String status = value.toString();
                    if ("PAID".equalsIgnoreCase(status)) {
                        c.setForeground(new Color(22, 130, 58));
                    } else if ("PENDING".equalsIgnoreCase(status)) {
                        c.setForeground(new Color(200, 115, 10));
                    } else {
                        c.setForeground(table.getForeground());
                    }
                }
                return c;
            }
        });
    }

    /**
     * Appends a new PENDING payment record to parking_records.csv at check-in.
     *
     * @param payment The newly initialized Payment object
     * @param slotId  The assigned parking slot ID
     */
    public static synchronized void addPaymentRecord(Payment payment, String slotId) {
        if (payment == null) return;

        List<String[]> records = readAllRecords();
        String paymentId = sanitize(payment.getPaymentID());
        String slot = sanitize(slotId != null ? slotId : "-");
        String plate = (payment.getTicket() != null && payment.getTicket().getVehicle() != null)
                ? sanitize(payment.getTicket().getVehicle().getPlateNum())
                : "-";
        String timeframe = "-"; // Updated with exact hours parked upon checkout
        String method = "-"; // Updated with chosen payment method upon checkout
        String amount = String.format("%.2f", payment.getTotalAmount());
        String status = payment.getPaymentStatus() != null ? payment.getPaymentStatus().name() : "PENDING";

        records.add(new String[]{paymentId, slot, plate, timeframe, method, amount, status});
        writeAllRecords(records);
        notifyOpenForms();
    }

    /**
     * Updates an existing payment row in parking_records.csv once checkout is confirmed,
     * recording the total hours parked in the Timeframe column.
     *
     * @param payment The settled Payment object
     */
    public static synchronized void updatePaymentRecord(Payment payment) {
        if (payment == null || payment.getPaymentID() == null) return;

        List<String[]> records = readAllRecords();
        String targetId = payment.getPaymentID().trim();

        // Compute billed parking duration in hours (minimum 1 hr)
        String timeframe = "1 hr(s)";
        if (payment.getTicket() != null) {
            long hours = (long) Math.max(1.0, Math.ceil(payment.getTicket().getDuration()));
            timeframe = hours + " hr(s)";
        }

        String method = payment.getPaymentMethod() != null ? payment.getPaymentMethod().name() : "CASH";
        String amount = (payment.getDiscountAmount() > 0)
                ? String.format("%.2f (20%% Off)", payment.getTotalAmount())
                : String.format("%.2f", payment.getTotalAmount());
        String status = payment.getPaymentStatus() != null ? payment.getPaymentStatus().name() : "PAID";

        boolean updated = false;
        for (String[] row : records) {
            if (row.length >= 7 && targetId.equalsIgnoreCase(row[0].trim())) {
                row[3] = timeframe;
                row[4] = method;
                row[5] = amount;
                row[6] = status;
                updated = true;
                break;
            }
        }

        // Fallback: append if the record was not present yet
        if (!updated) {
            String slot = (payment.getTicket() != null && payment.getTicket().getSlot() != null)
                    ? sanitize(payment.getTicket().getSlot().getSlotID())
                    : "-";
            String plate = (payment.getTicket() != null && payment.getTicket().getVehicle() != null)
                    ? sanitize(payment.getTicket().getVehicle().getPlateNum())
                    : "-";
            records.add(new String[]{sanitize(targetId), slot, plate, timeframe, method, amount, status});
        }

        writeAllRecords(records);
        notifyOpenForms();
    }

    /**
     * Removes unfinished PENDING records left over from previous app sessions
     * when in-memory parking slots reset to AVAILABLE on startup.
     */
    public static synchronized void clearPendingRecords() {
        List<String[]> records = readAllRecords();
        boolean removed = records.removeIf(row -> row.length >= 7 && "PENDING".equalsIgnoreCase(row[6].trim()));
        if (removed) {
            writeAllRecords(records);
            notifyOpenForms();
        }
    }

    /**
     * Reads all transaction rows from parking_records.csv, normalizing any legacy 6-column
     * rows to the 7-column format that includes Timeframe.
     */
    private static synchronized List<String[]> readAllRecords() {
        List<String[]> rows = new ArrayList<>();
        if (!Files.exists(CSV_PATH)) {
            return rows;
        }

        try (BufferedReader reader = Files.newBufferedReader(CSV_PATH, StandardCharsets.UTF_8)) {
            String line;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                if (firstLine && line.startsWith("PaymentID,")) {
                    firstLine = false;
                    continue;
                }
                firstLine = false;

                String[] parts = line.split(",", -1);
                if (parts.length >= 7) {
                    rows.add(new String[]{
                            parts[0].trim(),
                            parts[1].trim(),
                            parts[2].trim(),
                            parts[3].trim(),
                            parts[4].trim(),
                            parts[5].trim(),
                            parts[6].trim()
                    });
                } else if (parts.length == 6) {
                    // Backward compatibility for earlier 6-column CSV rows without Timeframe
                    String legacyStatus = parts[5].trim();
                    String inferredTimeframe = "PAID".equalsIgnoreCase(legacyStatus) ? "1 hr(s)" : "-";
                    rows.add(new String[]{
                            parts[0].trim(),
                            parts[1].trim(),
                            parts[2].trim(),
                            inferredTimeframe,
                            parts[3].trim(),
                            parts[4].trim(),
                            legacyStatus
                    });
                }
            }
        } catch (IOException ignored) {
        }
        return rows;
    }

    /**
     * Persists all transaction rows back to parking_records.csv.
     */
    private static synchronized void writeAllRecords(List<String[]> records) {
        try (BufferedWriter writer = Files.newBufferedWriter(
                CSV_PATH,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING
        )) {
            writer.write(CSV_HEADER);
            writer.newLine();
            for (String[] row : records) {
                writer.write(String.join(",", row));
                writer.newLine();
            }
        } catch (IOException ignored) {
        }
    }

    /**
     * Prevents commas in text fields from corrupting CSV column alignment.
     */
    private static String sanitize(String value) {
        if (value == null || value.trim().isEmpty()) return "-";
        return value.trim().replace(",", " ");
    }

    /**
     * Refreshes any currently open RecordsHistoryForm windows on the Swing EDT.
     */
    private static void notifyOpenForms() {
        SwingUtilities.invokeLater(() -> {
            for (RecordsHistoryForm form : new ArrayList<>(ACTIVE_INSTANCES)) {
                form.refreshTable();
            }
        });
    }

    /**
     * Reloads parking_records.csv, applies search and status filters,
     * and updates the Total Records and Total Revenue counters.
     */
    public void refreshTable() {
        if (tableModel == null) return;

        String query = (txtSearch != null && txtSearch.getText() != null)
                ? txtSearch.getText().trim().toLowerCase()
                : "";
        String statusFilter = (cmbStatusFilter != null && cmbStatusFilter.getSelectedItem() != null)
                ? cmbStatusFilter.getSelectedItem().toString()
                : "ALL";

        List<String[]> records = readAllRecords();
        tableModel.setRowCount(0);

        int visibleCount = 0;
        double paidRevenue = 0.0;

        for (String[] row : records) {
            String paymentId = row[0];
            String slot = row[1];
            String plate = row[2];
            String timeframe = row[3];
            String method = row[4];
            String amountStr = row[5];
            String status = row[6];

            if (!"ALL".equalsIgnoreCase(statusFilter) && !status.equalsIgnoreCase(statusFilter)) {
                continue;
            }

            if (!query.isEmpty()) {
                boolean matches = paymentId.toLowerCase().contains(query)
                        || slot.toLowerCase().contains(query)
                        || plate.toLowerCase().contains(query)
                        || timeframe.toLowerCase().contains(query)
                        || method.toLowerCase().contains(query);
                if (!matches) continue;
            }

            tableModel.addRow(new Object[]{paymentId, slot, plate, timeframe, method, amountStr, status});
            visibleCount++;

            if ("PAID".equalsIgnoreCase(status)) {
                try {
                    String numericPart = amountStr.split("\\s+")[0];
                    paidRevenue += Double.parseDouble(numericPart);
                } catch (NumberFormatException ignored) {
                }
            }
        }

        if (lblTotalRecords != null) {
            lblTotalRecords.setText("Total Records: " + visibleCount);
        }
        if (lblTotalRevenue != null) {
            lblTotalRevenue.setText(String.format("Total Revenue: PHP %.2f", paidRevenue));
        }
    }


    /**
     * Prompts for admin username and password authorization before confirming
     * and clearing settled (PAID) records while preserving active PENDING sessions.
     */
    private void handleClearHistory() {
        JTextField txtAdminUser = new JTextField(15);
        JPasswordField txtAdminPass = new JPasswordField(15);

        JPanel authPanel = new JPanel(new GridLayout(0, 1, 4, 4));
        authPanel.add(new JLabel("Enter administrator credentials to clear history:"));
        authPanel.add(new JLabel("Admin Username:"));
        authPanel.add(txtAdminUser);
        authPanel.add(new JLabel("Admin Password:"));
        authPanel.add(txtAdminPass);

        int authResult = JOptionPane.showConfirmDialog(
                mainPanel,
                authPanel,
                "Admin Authorization Required",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (authResult != JOptionPane.OK_OPTION) {
            return;
        }

        String adminUser = txtAdminUser.getText() != null ? txtAdminUser.getText().trim() : "";
        String adminPass = new String(txtAdminPass.getPassword());

        if (!adminUser.equals("admin") || !adminPass.equals("admin123")) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Invalid admin username or password. Clear history cancelled.",
                    "Authorization Failed",
                    JOptionPane.ERROR_MESSAGE
            );
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(
                mainPanel,
                "Admin verified. Clear all completed (PAID) parking and payment records?\n(Active PENDING vehicles will remain untouched.)",
                "Confirm Clear History",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (confirm == JOptionPane.YES_OPTION) {
            List<String[]> records = readAllRecords();
            records.removeIf(row -> row.length >= 7 && "PAID".equalsIgnoreCase(row[6].trim()));
            writeAllRecords(records);
            refreshTable();
        }
    }

    /**
     * Exposes the root JPanel so SmartParking can launch this window.
     *
     * @return The root JPanel of RecordsHistoryForm
     */
    public JPanel getMainPanel() {
        return mainPanel;
    }

    /**
     * Standalone entry point for testing RecordsHistoryForm independently.
     */
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame();
            BrandTheme.apply(frame, "Parking & Payment History");
            frame.setContentPane(new RecordsHistoryForm().getMainPanel());
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setMinimumSize(new Dimension(740, 440));
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}