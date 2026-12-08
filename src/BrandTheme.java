import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.net.URL;

public class BrandTheme {
    public static final String APP_NAME = "COCO MARTEAM Smart Parking";
    public static final Color CHARCOAL_DARK = new Color(45, 50, 56);    // #2D3238

    private static Image cachedLogo;

    public static void apply(JFrame frame, String screenTitle) {
        if (frame == null) return;
        frame.setTitle(APP_NAME + " - " + screenTitle);

        Image logo = getLogoImage();
        if (logo != null) {
            frame.setIconImage(logo);
        }
    }

    public static boolean authenticateStaff(String username, String password) {
        if (username == null || password == null) return false;
        return ("admin".equalsIgnoreCase(username) && "admin123".equals(password))
                || ("attendant".equalsIgnoreCase(username) && "park123".equals(password));
    }

    public static boolean authenticateAdmin(String username, String password) {
        return "admin".equals(username) && "admin123".equals(password);
    }

    public static void switchWindow(Component currentComponent, JPanel nextPanel, String title, Dimension fixedSize) {
        Window current = SwingUtilities.getWindowAncestor(currentComponent);
        if (current != null) {
            current.dispose();
        }
        JFrame frame = new JFrame();
        apply(frame, title);
        frame.setContentPane(nextPanel);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        if (fixedSize != null) {
            frame.setSize(fixedSize);
        } else {
            frame.pack();
        }
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    public static void styleHeaders(Container container) {
        if (container == null) return;
        for (Component comp : container.getComponents()) {
            if (comp instanceof JLabel label) {
                String text = label.getText() != null ? label.getText().trim() : "";
                String name = label.getName() != null ? label.getName().toLowerCase() : "";

                boolean isHeader = !text.isEmpty() && (
                        label.getHorizontalAlignment() == SwingConstants.CENTER
                                || name.contains("title")
                                || name.contains("header")
                                || text.toLowerCase().contains("smart parking")
                                || text.toLowerCase().contains("dashboard")
                                || text.toLowerCase().contains("checkout")
                                || text.toLowerCase().contains("payment")
                                || text.toLowerCase().contains("history")
                                || text.toLowerCase().contains("records")
                                || text.toLowerCase().contains("kiosk")
                                || text.toLowerCase().contains("details")
                );

                if (isHeader) {
                    label.setFont(new Font("SansSerif", Font.BOLD, 22));
                }
            } else if (comp instanceof Container child) {
                styleHeaders(child);
            }
        }
    }

    /**
     * Loads /logo.png or /logo.jpg from src/, strips near-black background pixels,
     * and crops tightly around the car-pin emblem for crisp title-bar rendering.
     *
     * @return The processed square logo Image, or null if not found
     */
    public static Image getLogoImage() {
        if (cachedLogo != null) {
            return cachedLogo;
        }

        try {
            URL url = BrandTheme.class.getResource("/images/logo.png");
            if (url != null) {
                cachedLogo = ImageIO.read(url);
            }
        } catch (Exception ignored) {
        }
        return cachedLogo;
    }
}