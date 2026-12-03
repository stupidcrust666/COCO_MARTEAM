import javax.swing.*;

public class LoginForm {
    
    private JPanel mainPanel;
    private JTextField txtUsername;
    private JPasswordField txtPassword;
    private JCheckBox chkShowPassword;
    private JButton btnClear;
    private JButton btnLogin;

private final char defaultEchoChar;

public LoginForm() {
        
        defaultEchoChar = txtPassword.getEchoChar();

chkShowPassword.addActionListener(e -> {
            if (chkShowPassword.isSelected()) {
                txtPassword.setEchoChar((char) 0); 
            } else {
                txtPassword.setEchoChar(defaultEchoChar); 
            }

        });

btnClear.addActionListener(e -> {
            txtUsername.setText("");
            txtPassword.setText("");
            chkShowPassword.setSelected(false);
            txtPassword.setEchoChar(defaultEchoChar);
            txtUsername.requestFocus();
        });

btnLogin.addActionListener(e -> handleLogin());

txtPassword.addActionListener(e -> handleLogin());

        BrandTheme.styleHeaders(mainPanel);
    }

private void handleLogin() {
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());

if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Please enter both username and password.",
                    "Missing Credentials",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

boolean isValidAdmin = username.equals("admin") && password.equals("admin123");
        boolean isValidAttendant = username.equals("attendant") && password.equals("park123");

        if (isValidAdmin || isValidAttendant) {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Welcome, " + username + "!",
                    "Login Successful",
                    JOptionPane.INFORMATION_MESSAGE
            );

java.awt.Window loginWindow = SwingUtilities.getWindowAncestor(mainPanel);
            if (loginWindow != null) {
                loginWindow.dispose();
            }

JFrame dashboardFrame = new JFrame();
            BrandTheme.apply(dashboardFrame, "Dashboard");
            dashboardFrame.setContentPane(new SmartParking().getMainPanel());
            dashboardFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            dashboardFrame.pack();
            dashboardFrame.setLocationRelativeTo(null);
            dashboardFrame.setVisible(true);
        } else {
            JOptionPane.showMessageDialog(
                    mainPanel,
                    "Invalid username or password. Please try again.",
                    "Login Failed",
                    JOptionPane.ERROR_MESSAGE
            );
            txtPassword.setText("");
            txtPassword.requestFocus();
        }
    }

public JPanel getMainPanel() {
        return mainPanel;
    }

public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame();
            BrandTheme.apply(frame, "Login");
            frame.setContentPane(new LoginForm().getMainPanel());
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}