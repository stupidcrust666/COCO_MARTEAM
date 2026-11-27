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
    public static final Color LIME_GREEN = new Color(142, 214, 67);     // #8ED643
    public static final Color FOREST_GREEN = new Color(43, 94, 44);     // #2B5E2C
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
            if (url == null) {
                url = BrandTheme.class.getResource("/logo.jpg");
            }
            if (url == null) {
                return null;
            }

            BufferedImage raw = ImageIO.read(url);
            if (raw == null) return null;

            int w = raw.getWidth();
            int h = raw.getHeight();
            BufferedImage transparent = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);

            int minX = w, minY = h, maxX = 0, maxY = 0;
            boolean foundPixel = false;

            // Strip black background pixels and locate the emblem's bounding box
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int rgb = raw.getRGB(x, y);
                    int r = (rgb >> 16) & 0xFF;
                    int g = (rgb >> 8) & 0xFF;
                    int b = rgb & 0xFF;

                    if (r < 18 && g < 18 && b < 18) {
                        transparent.setRGB(x, y, 0x00000000); // Transparent
                    } else {
                        transparent.setRGB(x, y, (0xFF << 24) | (rgb & 0x00FFFFFF));
                        if (x < minX) minX = x;
                        if (x > maxX) maxX = x;
                        if (y < minY) minY = y;
                        if (y > maxY) maxY = y;
                        foundPixel = true;
                    }
                }
            }

            // Crop tightly to a square around the car-pin icon so it isn't tiny in the title bar
            if (foundPixel && maxX > minX && maxY > minY) {
                int cropW = maxX - minX + 1;
                int cropH = maxY - minY + 1;
                int size = Math.max(cropW, cropH);

                BufferedImage squareIcon = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = squareIcon.createGraphics();
                int offsetX = (size - cropW) / 2;
                int offsetY = (size - cropH) / 2;
                g2.drawImage(transparent.getSubimage(minX, minY, cropW, cropH), offsetX, offsetY, null);
                g2.dispose();
                cachedLogo = squareIcon;
            } else {
                cachedLogo = transparent;
            }
        } catch (Exception ignored) {
        }
        return cachedLogo;
    }
}