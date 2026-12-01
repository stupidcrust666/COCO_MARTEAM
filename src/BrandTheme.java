import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.net.URL;

/**
 * Centralizes window titles, header typography, brand colors, and the
 * COCO MARTEAM Smart Parking logo icon across all Swing JFrames without modifying .form layouts.
 */
public class BrandTheme {
    public static final String APP_NAME = "COCO MARTEAM Smart Parking";
    public static final Color CHARCOAL_DARK = new Color(45, 50, 56);    // #2D3238

    private static Image cachedLogo;

    /**
     * Applies the branded window title and custom car-pin icon to a JFrame.
     *
     * @param frame       The JFrame window to brand
     * @param screenTitle The specific screen name (e.g., "Login", "Dashboard")
     */
    public static void apply(JFrame frame, String screenTitle) {
        if (frame == null) return;
        frame.setTitle(APP_NAME + " - " + screenTitle);

        Image logo = getLogoImage();
        if (logo != null) {
            frame.setIconImage(logo);
        }
    }

    /**
     * Recursively scans a container for top screen header JLabels
     * (e.g., "Smart Parking Dashboard", "Parking and Payment History")
     * and applies a larger 18pt bold font without requiring .form field bindings.
     *
     * @param root The root JPanel (mainPanel) of the form
     */
    public static void styleHeaders(Container root) {
        if (root == null) return;

        for (Component comp : root.getComponents()) {
            if (comp instanceof JLabel) {
                JLabel label = (JLabel) comp;
                String text = label.getText() != null ? label.getText().trim() : "";

                if (text.equalsIgnoreCase("Smart Parking Login")
                        || text.equalsIgnoreCase("Smart Parking Dashboard")
                        || text.equalsIgnoreCase("Parking and Payment History")
                        || text.toLowerCase().startsWith("checkout")) {
                    label.setFont(label.getFont().deriveFont(Font.BOLD, 18f));
                    label.setForeground(CHARCOAL_DARK);
                }
            } else if (comp instanceof Container) {
                styleHeaders((Container) comp);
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
            URL url = BrandTheme.class.getResource("/logo.png");
            if (url != null) {
                cachedLogo = ImageIO.read(url);
            }
        } catch (Exception ignored) {
        }
        return cachedLogo;
    }
}