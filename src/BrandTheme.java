import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.net.URL;

public class BrandTheme {
    public static final String APP_NAME = "COCO MARTEAM Smart Parking";
    public static final Color CHARCOAL_DARK = new Color(45, 50, 56);    

    private static Image cachedLogo;

    public static void apply(JFrame frame, String screenTitle) {
        if (frame == null) return;
        frame.setTitle(APP_NAME + " - " + screenTitle);

        Image logo = getLogoImage();
        if (logo != null) {
            frame.setIconImage(logo);
        }
    }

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