import javax.swing.*;
import java.awt.*;

/**
 * Entry screen for the self-service Driver Kiosk where drivers enter their
 * 3-character ticket code (e.g., 3F9) to view active parking details.
 */
public class DriverKioskSearchForm {
    // Swing UI components bound to DriverKioskSearchForm.form
    private JPanel mainPanel;
    private JLabel lblTitle;
    private JTextField txtTicketSearch;
    private JButton btnSearch;
    private JButton btnBack;

    public DriverKioskSearchForm() {
        btnSearch.addActionListener(e -> handleSearch());
        txtTicketSearch.addActionListener(e -> handleSearch());
        btnBack.addActionListener(e ->
                BrandTheme.switchWindow(mainPanel, new LoginForm().getMainPanel(), "Login", null)
        );

        BrandTheme.styleHeaders(mainPanel);
    }

    private void handleSearch() {
        String query = txtTicketSearch.getText() != null
                ? txtTicketSearch.getText().trim().toUpperCase().replace("TKT-", "")
                : "";

        if (query.isEmpty()) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Please enter the 3-character ticket code issued upon check-in (e.g., 3F9).",
                    "Missing Ticket Code",
                    JOptionPane.WARNING_MESSAGE
            );
            txtTicketSearch.requestFocus();
            return;
        }

        Ticket found = SmartParking.findActiveTicketById(query);
        if (found == null) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Ticket \"" + query + "\" is not available or has already checked out.",
                    "Ticket Not Found",
                    JOptionPane.ERROR_MESSAGE
            );
            txtTicketSearch.selectAll();
            txtTicketSearch.requestFocus();
            return;
        }

        BrandTheme.switchWindow(
                mainPanel,
                new DriverTicketDetailsForm(found).getMainPanel(),
                "Parking Details - " + found.getTicketId(),
                new Dimension(480, 420)
        );
    }

    public JPanel getMainPanel() {
        return mainPanel;
    }
}