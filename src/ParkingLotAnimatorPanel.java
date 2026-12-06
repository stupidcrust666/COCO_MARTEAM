import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Interactive 3D parking lot canvas for the SmartParking dashboard.
 * Supports clicking slots, rendering parked vehicles with plate/discount tags,
 * drive-in waypoint animations with exhaust smoke, and a golden UFO tractor beam at checkout.
 */
public class ParkingLotAnimatorPanel extends JPanel {
    private final List<Parking_Slot> slots;
    private Consumer<Parking_Slot> onSlotSelected;

    private String selectedSlotId;
    private String hoveredSlotId;

    private DriveInAnimation activeDriveIn;
    private UfoAbductionAnimation activeAbduction;
    private final List<SmokeParticle> smokeParticles = new ArrayList<>();
    private final Random random = new Random();

    private final Timer animationTimer;

    public ParkingLotAnimatorPanel(List<Parking_Slot> slots) {
        this.slots = slots;
        setPreferredSize(new Dimension(780, 560));
        setBackground(new Color(25, 26, 28));

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                String hit = hitTestSlot(e.getX(), e.getY());
                if ((hit == null && hoveredSlotId != null) || (hit != null && !hit.equals(hoveredSlotId))) {
                    hoveredSlotId = hit;
                    setCursor(hit != null ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
                    repaint();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                String hit = hitTestSlot(e.getX(), e.getY());
                if (hit != null) {
                    selectedSlotId = hit;
                    repaint();
                    if (onSlotSelected != null) {
                        for (Parking_Slot slot : slots) {
                            if (slot.getSlotID().equals(hit)) {
                                onSlotSelected.accept(slot);
                                break;
                            }
                        }
                    }
                }
            }
        };
        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);

        // ~60 FPS animation loop
        animationTimer = new Timer(16, e -> tickAnimations());
        animationTimer.start();
    }

    public void setOnSlotSelected(Consumer<Parking_Slot> onSlotSelected) {
        this.onSlotSelected = onSlotSelected;
    }

    public String getSelectedSlotId() {
        return selectedSlotId;
    }

    public void setSelectedSlotId(String slotId) {
        this.selectedSlotId = slotId;
        repaint();
    }

    public void clearSelection() {
        selectedSlotId = null;
        repaint();
    }

    public boolean isAnimating() {
        return activeDriveIn != null || activeAbduction != null;
    }

    /**
     * Starts the entrance-to-slot driving animation with trailing engine smoke.
     */
    public void startDriveInAnimation(Ticket ticket, Runnable onArrived) {
        Parking_Slot slot = ticket.getSlot();
        double[] bounds = VehicleSpriteManager.getNormalizedSlotBounds(slot.getSlotID());
        if (bounds == null) {
            if (onArrived != null) onArrived.run();
            return;
        }

        double targetX = bounds[0] + bounds[2] / 2.0;
        double targetY = bounds[1] + bounds[3] / 2.0;
        Vehicle_Type type = slot.getAllowedType();

        List<double[]> waypoints = new ArrayList<>();
        // 1. Enter from left entrance opening
        waypoints.add(new double[]{0.075, 0.345});
        // 2. Merge onto central horizontal driving lane
        waypoints.add(new double[]{0.145, 0.485});

        if (type == Vehicle_Type.MOTORCYCLE) {
            // 3. Drive down center aisle to motorcycle zone, then pull horizontally into bay
            waypoints.add(new double[]{0.665, 0.485});
            waypoints.add(new double[]{0.665, targetY});
            waypoints.add(new double[]{targetX, targetY});
        } else {
            // 3. Drive horizontally along center aisle until aligned with target bay, then turn in
            waypoints.add(new double[]{targetX, 0.485});
            waypoints.add(new double[]{targetX, targetY});
        }

        BufferedImage sprite = VehicleSpriteManager.getSpriteForVehicle(ticket.getVehicle(), type);
        activeDriveIn = new DriveInAnimation(slot.getSlotID(), type, sprite, waypoints, onArrived);
        repaint();
    }

    /**
     * Starts the golden UFO tractor-beam abduction animation over the checked-out slot.
     */
    public void startCheckoutUfoAnimation(Parking_Slot slot, Vehicle vehicle, Runnable onCompleted) {
        double[] bounds = VehicleSpriteManager.getNormalizedSlotBounds(slot.getSlotID());
        if (bounds == null) {
            if (onCompleted != null) onCompleted.run();
            return;
        }

        BufferedImage sprite = VehicleSpriteManager.getSpriteForVehicle(vehicle, slot.getAllowedType());
        activeAbduction = new UfoAbductionAnimation(
                slot.getSlotID(),
                slot.getAllowedType(),
                sprite,
                bounds[0] + bounds[2] / 2.0,
                bounds[1] + bounds[3] / 2.0,
                bounds[2],
                bounds[3],
                onCompleted
        );
        repaint();
    }

    private void tickAnimations() {
        boolean needsRepaint = false;

        // 1. Update active drive-in vehicle and spawn exhaust smoke particles
        if (activeDriveIn != null) {
            needsRepaint = true;
            boolean finished = activeDriveIn.step();

            // Spawn a smoke puff behind the rear bumper every other frame
            if (activeDriveIn.frameCount % 2 == 0) {
                double rearX = activeDriveIn.x - Math.cos(activeDriveIn.headingRad) * 0.032;
                double rearY = activeDriveIn.y - Math.sin(activeDriveIn.headingRad) * 0.032;
                smokeParticles.add(new SmokeParticle(
                        rearX + (random.nextDouble() - 0.5) * 0.008,
                        rearY + (random.nextDouble() - 0.5) * 0.008,
                        -Math.cos(activeDriveIn.headingRad) * 0.0008 + (random.nextDouble() - 0.5) * 0.0005,
                        -Math.sin(activeDriveIn.headingRad) * 0.0008 + (random.nextDouble() - 0.5) * 0.0005
                ));
            }

            if (finished) {
                Runnable callback = activeDriveIn.onArrived;
                activeDriveIn = null;
                if (callback != null) {
                    callback.run();
                }
            }
        }

        // 2. Update fading smoke particles
        if (!smokeParticles.isEmpty()) {
            needsRepaint = true;
            Iterator<SmokeParticle> it = smokeParticles.iterator();
            while (it.hasNext()) {
                SmokeParticle p = it.next();
                p.x += p.vx;
                p.y += p.vy;
                p.radius += 0.35;
                p.alpha -= 0.028f;
                if (p.alpha <= 0f) {
                    it.remove();
                }
            }
        }

        // 3. Update golden UFO abduction animation
        if (activeAbduction != null) {
            needsRepaint = true;
            boolean finished = activeAbduction.step();
            if (finished) {
                Runnable callback = activeAbduction.onCompleted;
                activeAbduction = null;
                if (callback != null) {
                    callback.run();
                }
            }
        }

        if (needsRepaint) {
            repaint();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        BufferedImage lot = VehicleSpriteManager.getLotImage();
        if (lot == null) {
            g2.setColor(Color.WHITE);
            g2.drawString("Missing /images/parking_slot.png in src/images/", 30, 40);
            g2.dispose();
            return;
        }

        Rectangle drawRect = computeLotDrawBounds(lot);
        g2.drawImage(lot, drawRect.x, drawRect.y, drawRect.width, drawRect.height, null);

        // 1. Draw slot selection/hover outlines and parked vehicles
        for (Parking_Slot slot : slots) {
            String id = slot.getSlotID();
            double[] norm = VehicleSpriteManager.getNormalizedSlotBounds(id);
            if (norm == null) continue;

            int sx = drawRect.x + (int) (norm[0] * drawRect.width);
            int sy = drawRect.y + (int) (norm[1] * drawRect.height);
            int sw = (int) (norm[2] * drawRect.width);
            int sh = (int) (norm[3] * drawRect.height);

            boolean isSelected = id.equals(selectedSlotId);
            boolean isHovered = id.equals(hoveredSlotId);

            if (isSelected || isHovered) {
                g2.setColor(isSelected ? new Color(255, 215, 0, 65) : new Color(255, 255, 255, 35));
                g2.fill(new RoundRectangle2D.Double(sx, sy, sw, sh, 10, 10));
                g2.setStroke(new BasicStroke(isSelected ? 2.8f : 1.8f));
                g2.setColor(isSelected ? new Color(255, 215, 0) : new Color(220, 225, 235, 180));
                g2.draw(new RoundRectangle2D.Double(sx, sy, sw, sh, 10, 10));
            }

            // Skip drawing static sprite if this slot's vehicle is currently driving in
            boolean isDrivingIntoThisSlot = (activeDriveIn != null && id.equals(activeDriveIn.slotId));
            if (slot.isOccupied() && !isDrivingIntoThisSlot) {
                Vehicle v = slot.getParkedVehicle();
                Ticket t = slot.getCurrentTicket();
                BufferedImage sprite = VehicleSpriteManager.getSpriteForVehicle(v, slot.getAllowedType());

                if (sprite != null) {
                    int padX = (int) (sw * 0.14);
                    int padY = (int) (sh * 0.12);
                    g2.drawImage(sprite, sx + padX, sy + padY, sw - padX * 2, sh - padY * 2, null);
                }

                // Draw compact plate badge + yellow 20% OFF indicator
                if (v != null) {
                    drawSlotBadge(g2, slot, v, t, sx, sy, sw, sh);
                }
            }
        }

        // 2. Draw exhaust smoke particles
        for (SmokeParticle p : smokeParticles) {
            int px = drawRect.x + (int) (p.x * drawRect.width);
            int py = drawRect.y + (int) (p.y * drawRect.height);
            int r = (int) p.radius;
            int alpha = Math.max(0, Math.min(255, (int) (p.alpha * 180)));
            g2.setColor(new Color(225, 230, 235, alpha));
            g2.fill(new Ellipse2D.Double(px - r, py - r, r * 2.0, r * 2.0));
        }

        // 3. Draw actively driving-in vehicle
        if (activeDriveIn != null && activeDriveIn.sprite != null) {
            int cx = drawRect.x + (int) (activeDriveIn.x * drawRect.width);
            int cy = drawRect.y + (int) (activeDriveIn.y * drawRect.height);
            int w = (int) ((activeDriveIn.type == Vehicle_Type.MOTORCYCLE ? 0.072 : 0.076) * drawRect.width);
            int h = (int) ((activeDriveIn.type == Vehicle_Type.MOTORCYCLE ? 0.076 : 0.125) * drawRect.height);

            // Base sprites: Cars & Vans are drawn vertically (front down = +PI/2),
            // Motorcycles are drawn horizontally (front left = PI).
            double spriteBaseAngle = (activeDriveIn.type == Vehicle_Type.MOTORCYCLE)
                    ? Math.PI
                    : (Math.PI / 2.0);
            double rotation = activeDriveIn.headingRad - spriteBaseAngle;

            AffineTransform old = g2.getTransform();
            g2.translate(cx, cy);
            g2.rotate(rotation);
            g2.drawImage(activeDriveIn.sprite, -w / 2, -h / 2, w, h, null);
            g2.setTransform(old);
        }

        // 4. Draw golden UFO tractor-beam checkout abduction
        if (activeAbduction != null) {
            drawUfoAbduction(g2, drawRect, activeAbduction);
        }

        g2.dispose();
    }

    private void drawSlotBadge(Graphics2D g2, Parking_Slot slot, Vehicle v, Ticket t,
                               int sx, int sy, int sw, int sh) {
        boolean hasDiscount = (t != null && t.isPwdSeniorDiscount());
        String label = hasDiscount ? v.getPlateNum() + " • 20%" : v.getPlateNum();

        g2.setFont(new Font("SansSerif", Font.BOLD, 10));
        FontMetrics fm = g2.getFontMetrics();
        int bw = fm.stringWidth(label) + 10;
        int bh = 16;
        int bx = sx + (sw - bw) / 2;
        int by = (slot.getAllowedType() == Vehicle_Type.VAN) ? (sy - bh - 3) : (sy + sh + 3);

        g2.setColor(new Color(18, 20, 24, 220));
        g2.fillRoundRect(bx, by, bw, bh, 8, 8);
        g2.setColor(hasDiscount ? new Color(245, 195, 25) : new Color(180, 185, 195));
        g2.setStroke(new BasicStroke(1.1f));
        g2.drawRoundRect(bx, by, bw, bh, 8, 8);
        g2.drawString(label, bx + 5, by + 12);
    }

    private void drawUfoAbduction(Graphics2D g2, Rectangle drawRect, UfoAbductionAnimation ufo) {
        double t = ufo.progress(); // 0.0 -> 1.0
        int baseX = drawRect.x + (int) (ufo.centerX * drawRect.width);
        int baseY = drawRect.y + (int) (ufo.centerY * drawRect.height);
        int slotW = (int) (ufo.normW * drawRect.width);
        int slotH = (int) (ufo.normH * drawRect.height);

        int topY = Math.max(drawRect.y + 12, baseY - (int) (drawRect.height * 0.34));
        int beamTopHalfW = (int) (slotW * 0.24);
        int beamBotHalfW = (int) (slotW * 0.62);

        // Fade beam smoothly in at start and out at end
        float beamAlpha = (t < 0.15) ? (float) (t / 0.15)
                : (t > 0.85 ? (float) ((1.0 - t) / 0.15) : 1.0f);
        int alphaTop = Math.max(0, Math.min(255, (int) (beamAlpha * 210)));
        int alphaBot = Math.max(0, Math.min(255, (int) (beamAlpha * 75)));

        // Golden translucent tractor beam cone
        Polygon cone = new Polygon(
                new int[]{baseX - beamTopHalfW, baseX + beamTopHalfW, baseX + beamBotHalfW, baseX - beamBotHalfW},
                new int[]{topY, topY, baseY + slotH / 3, baseY + slotH / 3},
                4
        );
        GradientPaint gp = new GradientPaint(
                baseX, topY, new Color(255, 223, 70, alphaTop),
                baseX, baseY + slotH / 3f, new Color(255, 195, 15, alphaBot)
        );
        g2.setPaint(gp);
        g2.fill(cone);

        // Glowing golden emitter disc at top of beam
        g2.setColor(new Color(255, 240, 140, alphaTop));
        g2.fillOval(baseX - beamTopHalfW - 6, topY - 6, (beamTopHalfW + 6) * 2, 12);

        // Rising golden energy rings inside the beam
        g2.setStroke(new BasicStroke(2.0f));
        for (int i = 0; i < 3; i++) {
            double phase = (t * 2.2 + i * 0.33) % 1.0;
            int ringY = (int) (baseY - phase * (baseY - topY));
            int ringHalfW = (int) (beamBotHalfW * (1.0 - phase * 0.6));
            int ringAlpha = (int) ((1.0 - phase) * beamAlpha * 200);
            g2.setColor(new Color(255, 225, 80, Math.max(0, Math.min(255, ringAlpha))));
            g2.drawOval(baseX - ringHalfW, ringY - 5, ringHalfW * 2, 10);
        }

        // Slowly spinning, shrinking, ascending vehicle sprite
        if (ufo.sprite != null && t < 0.96) {
            double liftY = baseY - t * (baseY - topY - 8);
            double scale = Math.max(0.05, 1.0 - t * 0.92);
            double spinAngle = t * Math.PI * 3.0; // 1.5 smooth full spins

            int vw = (int) (slotW * 0.72 * scale);
            int vh = (int) (slotH * 0.76 * scale);

            AffineTransform old = g2.getTransform();
            g2.translate(baseX, liftY);
            g2.rotate(spinAngle);
            g2.drawImage(ufo.sprite, -vw / 2, -vh / 2, vw, vh, null);
            g2.setTransform(old);
        }
    }

    private String hitTestSlot(int mouseX, int mouseY) {
        BufferedImage lot = VehicleSpriteManager.getLotImage();
        if (lot == null) return null;

        Rectangle drawRect = computeLotDrawBounds(lot);
        for (Parking_Slot slot : slots) {
            double[] norm = VehicleSpriteManager.getNormalizedSlotBounds(slot.getSlotID());
            if (norm == null) continue;

            int sx = drawRect.x + (int) (norm[0] * drawRect.width);
            int sy = drawRect.y + (int) (norm[1] * drawRect.height);
            int sw = (int) (norm[2] * drawRect.width);
            int sh = (int) (norm[3] * drawRect.height);

            if (mouseX >= sx && mouseX <= sx + sw && mouseY >= sy && mouseY <= sy + sh) {
                return slot.getSlotID();
            }
        }
        return null;
    }

    private Rectangle computeLotDrawBounds(BufferedImage lot) {
        double imgAspect = (double) lot.getWidth() / lot.getHeight();
        int drawW = getWidth();
        int drawH = (int) (drawW / imgAspect);
        if (drawH > getHeight()) {
            drawH = getHeight();
            drawW = (int) (drawH * imgAspect);
        }
        int offsetX = (getWidth() - drawW) / 2;
        int offsetY = (getHeight() - drawH) / 2;
        return new Rectangle(offsetX, offsetY, drawW, drawH);
    }

    private static class DriveInAnimation {
        final String slotId;
        final Vehicle_Type type;
        final BufferedImage sprite;
        final List<double[]> waypoints;
        final Runnable onArrived;

        int currentSegment = 0;
        double x;
        double y;
        double headingRad = 0.0;
        int frameCount = 0;

        DriveInAnimation(String slotId, Vehicle_Type type, BufferedImage sprite,
                         List<double[]> waypoints, Runnable onArrived) {
            this.slotId = slotId;
            this.type = type;
            this.sprite = sprite;
            this.waypoints = waypoints;
            this.onArrived = onArrived;
            this.x = waypoints.get(0)[0];
            this.y = waypoints.get(0)[1];
        }

        boolean step() {
            frameCount++;
            if (currentSegment >= waypoints.size() - 1) {
                return true;
            }
            double[] target = waypoints.get(currentSegment + 1);
            double dx = target[0] - x;
            double dy = target[1] - y;
            double dist = Math.hypot(dx, dy);

            double speed = 0.0085;
            if (dist <= speed) {
                x = target[0];
                y = target[1];
                currentSegment++;
                if (currentSegment >= waypoints.size() - 1) {
                    // Align neatly upright/horizontal inside the bay on final arrival
                    headingRad = switch (type) {
                        case CAR -> -Math.PI / 2.0;
                        case VAN -> Math.PI / 2.0;
                        case MOTORCYCLE -> Math.PI;
                    };
                    return true;
                }
            } else {
                double desiredAngle = Math.atan2(dy, dx);
                headingRad = lerpAngle(headingRad, desiredAngle, 0.25);
                x += (dx / dist) * speed;
                y += (dy / dist) * speed;
            }
            return false;
        }

        private static double lerpAngle(double a, double b, double t) {
            double diff = b - a;
            while (diff < -Math.PI) diff += Math.PI * 2;
            while (diff > Math.PI) diff -= Math.PI * 2;
            return a + diff * t;
        }
    }

    private static class UfoAbductionAnimation {
        final String slotId;
        final Vehicle_Type type;
        final BufferedImage sprite;
        final double centerX;
        final double centerY;
        final double normW;
        final double normH;
        final Runnable onCompleted;

        int frame = 0;
        final int totalFrames = 68; // ~1.1 seconds at 60 FPS

        UfoAbductionAnimation(String slotId, Vehicle_Type type, BufferedImage sprite,
                              double centerX, double centerY, double normW, double normH,
                              Runnable onCompleted) {
            this.slotId = slotId;
            this.type = type;
            this.sprite = sprite;
            this.centerX = centerX;
            this.centerY = centerY;
            this.normW = normW;
            this.normH = normH;
            this.onCompleted = onCompleted;
        }

        boolean step() {
            frame++;
            return frame >= totalFrames;
        }

        double progress() {
            return Math.min(1.0, (double) frame / totalFrames);
        }
    }

    private static class SmokeParticle {
        double x;
        double y;
        double vx;
        double vy;
        double radius = 3.5;
        float alpha = 0.95f;

        SmokeParticle(double x, double y, double vx, double vy) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
        }
    }
}