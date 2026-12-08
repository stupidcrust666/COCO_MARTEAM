import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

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
    private boolean historyErrorShown = false;

    public RecordsHistoryForm() {
        cmbStatusFilter.setModel(new DefaultComboBoxModel<>(new String[]{"ALL", "PAID", "PENDING"}));
        cmbStatusFilter.addActionListener(e -> refreshTable());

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

        btnRefresh.addActionListener(e -> {
            txtSearch.setText("");
            cmbStatusFilter.setSelectedItem("ALL");
            refreshTable();
        });

        btnClear.addActionListener(e -> handleClearHistory());
        btnClose.addActionListener(e -> {
            Window window = SwingUtilities.getWindowAncestor(mainPanel);
            if (window != null) window.dispose();
        });

        BrandTheme.styleHeaders(mainPanel);
        refreshTable();
    }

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

    public void refreshTable() {
        String query = txtSearch.getText() != null ? txtSearch.getText().trim().toLowerCase() : "";
        String statusFilter = cmbStatusFilter.getSelectedItem() != null
                ? cmbStatusFilter.getSelectedItem().toString()
                : "ALL";

        List<String[]> records;
        try {
            records = RecordRepository.readAllRecords();
            historyErrorShown = false;
        } catch (ParkingException ex) {
            tableModel.setRowCount(0);
            lblTotalRecords.setText("Total Records: 0");
            lblTotalRevenue.setText("Total Revenue: PHP 0.00");
            // Search fires this method on every keystroke, so show the pop-up only once per problem
            if (!historyErrorShown) {
                historyErrorShown = true;
                JOptionPane.showMessageDialog(mainPanel, ex.getMessage(), "History Error", JOptionPane.ERROR_MESSAGE);
            }
            return;
        }

        List<String[]> filteredRecords = new ArrayList<>();
        tableModel.setRowCount(0);

        for (String[] row : records) {
            if (!"ALL".equalsIgnoreCase(statusFilter) && !row[6].equalsIgnoreCase(statusFilter)) {
                continue;
            }
            if (!query.isEmpty()) {
                boolean matches = row[0].toLowerCase().contains(query)
                        || row[1].toLowerCase().contains(query)
                        || row[2].toLowerCase().contains(query)
                        || row[3].toLowerCase().contains(query)
                        || row[4].toLowerCase().contains(query);
                if (!matches) continue;
            }
            filteredRecords.add(row);
            tableModel.addRow(new Object[]{row[0], row[1], row[2], row[3], row[4], row[5], row[6]});
        }

        double paidRevenue = RecordRepository.calculatePaidRevenue(filteredRecords);
        lblTotalRecords.setText("Total Records: " + filteredRecords.size());
        lblTotalRevenue.setText(String.format("Total Revenue: PHP %.2f", paidRevenue));
    }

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

        if (authResult != JOptionPane.OK_OPTION) return;

        String adminUser = txtAdminUser.getText() != null ? txtAdminUser.getText().trim() : "";
        String adminPass = new String(txtAdminPass.getPassword());

        if (!BrandTheme.authenticateAdmin(adminUser, adminPass)) {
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
            try {
                RecordRepository.clearPaidRecords();
            } catch (ParkingException ex) {
                JOptionPane.showMessageDialog(mainPanel, ex.getMessage(), "History Error", JOptionPane.ERROR_MESSAGE);
            }
            refreshTable();
        }
    }

    public JPanel getMainPanel() {
        return mainPanel;
    }
}
