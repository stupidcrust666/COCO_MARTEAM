import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/**
 * Displays persistent parking and payment transaction history. The records themselves are
 * read and written by RecordRepository (parking_records.csv); this class only shows them.
 * Supports live search by Payment ID, Slot, Plate Number, Timeframe, or Method, status filtering
 * (ALL/PAID/PENDING), and requires admin authorization to clear records.
 */
public class RecordsHistoryForm {
    // Swing UI components bound to RecordsHistoryForm.form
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

    /**
     * Initializes the history table, status filter, search bar, and action buttons.
     */
    public RecordsHistoryForm() {
        cmbStatusFilter.setModel(new DefaultComboBoxModel<>(new String[]{"ALL", "PAID", "PENDING"}));
        cmbStatusFilter.addActionListener(e -> refreshTable());

        // 7 read-only columns, including the Timeframe (hours parked) column
        String[] columns = {"Payment ID", "Slot", "Plate Number", "Timeframe", "Method", "Amount (PHP)", "Status"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tblRecords.setModel(tableModel);
        tblRecords.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblRecords.getTableHeader().setReorderingAllowed(false);
        tblRecords.setRowHeight(24);
        configureStatusRenderer();

        // Live search filtering as the user types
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

        // Reset search input and status filter to ALL, then reload records from the CSV
        btnRefresh.addActionListener(e -> {
            txtSearch.setText("");
            cmbStatusFilter.setSelectedItem("ALL");
            refreshTable();
        });

        btnClear.addActionListener(e -> handleClearHistory());

        btnClose.addActionListener(e -> {
            Window window = SwingUtilities.getWindowAncestor(mainPanel);
            if (window != null) {
                window.dispose();
            }
        });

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
     * Reloads the records, applies the search and status filters,
     * and updates the Total Records and Total Revenue counters.
     */
    public void refreshTable() {
        String query = txtSearch.getText() != null ? txtSearch.getText().trim().toLowerCase() : "";
        String statusFilter = cmbStatusFilter.getSelectedItem() != null
                ? cmbStatusFilter.getSelectedItem().toString()
                : "ALL";

        List<String[]> records = RecordRepository.readAllRecords();
        tableModel.setRowCount(0);

        int visibleCount = 0;
        double paidRevenue = 0.0;

        for (String[] row : records) {
            String paymentId = row[0];
            String slot = row[1];
            String plate = row[2];
            String timeframe = row[3];
            String method = row[4];
            String amountText = row[5];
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

            tableModel.addRow(new Object[]{paymentId, slot, plate, timeframe, method, amountText, status});
            visibleCount++;

            if ("PAID".equalsIgnoreCase(status)) {
                try {
                    // Amount may carry a label such as "96.00 (20% Off)", so read only the number
                    String numericPart = amountText.split("\\s+")[0];
                    paidRevenue += Double.parseDouble(numericPart);
                } catch (NumberFormatException ignored) {
                }
            }
        }

        lblTotalRecords.setText("Total Records: " + visibleCount);
        lblTotalRevenue.setText(String.format("Total Revenue: PHP %.2f", paidRevenue));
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
            RecordRepository.clearPaidRecords();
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
