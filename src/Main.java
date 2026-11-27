import javax.swing.*;

/**
 * Application entry point for the COCO MARTEAM Smart Parking Management System.
 * Configures the native system look and feel, initializes the branded Login window,
 * and launches the GUI on the Swing Event Dispatch Thread (EDT).
 */
public class Main {

    /**
     * Main method that starts the Smart Parking GUI application.
     *
     * @param args Command-line arguments (not used)
     */
    public static void main(String[] args) {
        // Apply the operating system's native look and feel for clean Swing rendering
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        // Launch the Login screen safely on the Event Dispatch Thread
        SwingUtilities.invokeLater(() -> {
            JFrame loginFrame = new JFrame();
            BrandTheme.apply(loginFrame, "Login");
            loginFrame.setContentPane(new LoginForm().getMainPanel());
            loginFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            loginFrame.pack();
            loginFrame.setSize(420, 260);
            loginFrame.setLocationRelativeTo(null);
            loginFrame.setVisible(true);
        });
    }
}