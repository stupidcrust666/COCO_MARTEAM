import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * Displays an overhead 3D parking lot map with a visual highlight and matching
 * vehicle sprite placed in the driver's assigned parking bay.
 */
public class DriverParkingMapForm {
    private JPanel mainPanel;
    private JLabel lblHeader;
    private JPanel mapContainerPanel;
    private JButton btnClose;

    private final Ticket ticket;

    public DriverParkingMapForm(Ticket ticket) {
        this.ticket = ticket;

        Parking_Slot slot = ticket.getSlot();
        lblHeader.setText("Ticket " + ticket.getTicketId()
                + "  •  " + ticket.getVehicle().getVehicleCategory()
                + "  •  Assigned Slot: " + slot.getSlotID());

        ParkingMapCanvas canvas = new ParkingMapCanvas(ticket);
        mapContainerPanel.setLayout(new BorderLayout());
        mapContainerPanel.add(canvas, BorderLayout.CENTER);

        btnClose.addActionListener(e -> {
            Window window = SwingUtilities.getWindowAncestor(mainPanel);
            if (window != null) {
                window.dispose();
            }
        });

        BrandTheme.styleHeaders(mainPanel);
    }

    public JPanel getMainPanel() {
        return mainPanel;
    }

    private static class ParkingMapCanvas extends JPanel {
        private final Ticket ticket;

        public ParkingMapCanvas(Ticket ticket) {
            this.ticket = ticket;
            setPreferredSize(new Dimension(760, 570));
            setBackground(new Color(28, 30, 34));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            BufferedImage lotImage = VehicleSpriteManager.getLotImage();
            if (lotImage == null) {
                g2.setColor(Color.WHITE);
                g2.drawString("Missing /images/parking_slot.png in src/images/", 30, 40);
                g2.dispose();
                return;
            }

            double imgAspect = (double) lotImage.getWidth() / lotImage.getHeight();
            int drawW = getWidth();
            int drawH = (int) (drawW / imgAspect);
            if (drawH > getHeight()) {
                drawH = getHeight();
                drawW = (int) (drawH * imgAspect);
            }
            int offsetX = (getWidth() - drawW) / 2;
            int offsetY = (getHeight() - drawH) / 2;

            g2.drawImage(lotImage, offsetX, offsetY, drawW, drawH, null);

            Parking_Slot targetSlot = ticket.getSlot();
            double[] rect = VehicleSpriteManager.getNormalizedSlotBounds(targetSlot.getSlotID());
            if (rect != null) {
                int slotX = offsetX + (int) (rect[0] * drawW);
                int slotY = offsetY + (int) (rect[1] * drawH);
                int slotW = (int) (rect[2] * drawW);
                int slotH = (int) (rect[3] * drawH);

                g2.setColor(new Color(255, 215, 0, 55));
                g2.fill(new RoundRectangle2D.Double(slotX, slotY, slotW, slotH, 12, 12));
                g2.setStroke(new BasicStroke(3.2f));
                g2.setColor(new Color(255, 215, 0));
                g2.draw(new RoundRectangle2D.Double(slotX, slotY, slotW, slotH, 12, 12));

                BufferedImage vehicleImage = VehicleSpriteManager.getSpriteForVehicle(
                        ticket.getVehicle(), targetSlot.getAllowedType()
                );
                if (vehicleImage != null) {
                    int padX = (int) (slotW * 0.14);
                    int padY = (int) (slotH * 0.12);
                    g2.drawImage(vehicleImage,
                            slotX + padX,
                            slotY + padY,
                            slotW - (padX * 2),
                            slotH - (padY * 2),
                            null);
                }

                String badgeText = "YOU (" + targetSlot.getSlotID() + ")";
                g2.setFont(new Font("SansSerif", Font.BOLD, 12));
                FontMetrics fm = g2.getFontMetrics();
                int badgeW = fm.stringWidth(badgeText) + 16;
                int badgeH = 22;
                int badgeX = slotX + (slotW - badgeW) / 2;
                int badgeY = targetSlot.getAllowedType() == Vehicle_Type.VAN
                        ? slotY - badgeH - 6
                        : slotY + slotH + 6;

                g2.setColor(new Color(20, 22, 26, 225));
                g2.fillRoundRect(badgeX, badgeY, badgeW, badgeH, 12, 12);
                g2.setColor(new Color(255, 215, 0));
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawRoundRect(badgeX, badgeY, badgeW, badgeH, 12, 12);
                g2.drawString(badgeText, badgeX + 8, badgeY + 15);
            }

            g2.dispose();
        }
    }
}