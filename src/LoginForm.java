import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;

/**
 * Staff & Driver entry screen for COCO_MARTEAM Smart Parking.
 * Renders /images/poster.jpg as a full-bleed background behind a semi-transparent login card,
 * delegates credential validation to BrandTheme, and routes to SmartParking or DriverKioskSearchForm.
 */
public class LoginForm {
    // Swing UI components bound to LoginForm.form
    private JPanel mainPanel;
    private JTextField txtUsername;
    private JPasswordField txtPassword;
    private JCheckBox chkShowPassword;
    private JButton btnClear;
    private JButton btnLogin;
    private JButton btnDriverLogin;

    private JPanel rootWrapper;
    private final char defaultEchoChar;

    public LoginForm() {
        defaultEchoChar = txtPassword.getEchoChar();

        chkShowPassword.addActionListener(e ->
                txtPassword.setEchoChar(chkShowPassword.isSelected() ? (char) 0 : defaultEchoChar)
        );

        btnClear.addActionListener(e -> {
            txtUsername.setText("");
            txtPassword.setText("");
            chkShowPassword.setSelected(false);
            txtPassword.setEchoChar(defaultEchoChar);
            txtUsername.requestFocus();
        });

        btnLogin.addActionListener(e -> handleLogin());
        txtPassword.addActionListener(e -> handleLogin());
        btnDriverLogin.addActionListener(e ->
                BrandTheme.switchWindow(getMainPanel(), new DriverKioskSearchForm().getMainPanel(),
                        "Driver Kiosk", new Dimension(460, 260))
        );

        BrandTheme.styleHeaders(mainPanel);
        setupPosterBackground();
    }

    private void handleLogin() {
        String username = txtUsername.getText() != null ? txtUsername.getText().trim() : "";
        String password = new String(txtPassword.getPassword()).trim();

        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(
                    getMainPanel(),
                    "Please enter both username and password.",
                    "Missing Credentials",
                    JOptionPane.WARNING_MESSAGE
            );
            (username.isEmpty() ? txtUsername : txtPassword).requestFocus();
            return;
        }

        if (BrandTheme.authenticateStaff(username, password)) {
            BrandTheme.switchWindow(getMainPanel(), new SmartParking().getMainPanel(),
                    "Dashboard", new Dimension(1280, 720));
        } else {
            JOptionPane.showMessageDialog(
                    getMainPanel(),
                    "Invalid username or password. Please try again.",
                    "Login Failed",
                    JOptionPane.ERROR_MESSAGE
            );
            txtPassword.setText("");
            txtPassword.requestFocus();
        }
    }

    private void setupPosterBackground() {
        mainPanel.setOpaque(false);
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));

        for (Component comp : mainPanel.getComponents()) {
            if (comp instanceof JLabel label) {
                label.setForeground(new Color(240, 244, 248));
            } else if (comp instanceof JCheckBox checkBox) {
                checkBox.setOpaque(false);
                checkBox.setForeground(new Color(230, 235, 240));
            }
        }

        JPanel cardPanel = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(18, 22, 26, 215));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 20, 20);
                g2.setColor(new Color(255, 255, 255, 45));
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 20, 20);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        cardPanel.setOpaque(false);
        cardPanel.add(mainPanel, BorderLayout.CENTER);

        rootWrapper = new PosterBackgroundPanel();
        rootWrapper.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.insets = new Insets(125, 24, 16, 24);
        rootWrapper.add(cardPanel, gbc);
    }

    public JPanel getMainPanel() {
        return rootWrapper != null ? rootWrapper : mainPanel;
    }

    private static class PosterBackgroundPanel extends JPanel {
        private BufferedImage posterImage;

        public PosterBackgroundPanel() {
            setPreferredSize(new Dimension(760, 570));
            posterImage = loadImage("/images/poster.jpg");
            if (posterImage == null) {
                posterImage = loadImage("/images/poster.png");
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (posterImage == null) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.drawImage(posterImage, 0, 0, getWidth(), getHeight(), null);
            g2.dispose();
        }

        private static BufferedImage loadImage(String path) {
            URL url = PosterBackgroundPanel.class.getResource(path);
            if (url == null) return null;
            try {
                return ImageIO.read(url);
            } catch (IOException e) {
                return null;
            }
        }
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