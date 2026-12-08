import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shared asset and geometry helper for the 3D parking lot.
 * Uses plain ArrayLists and a shuffled round-robin deck per vehicle category
 * so consecutive check-ins cycle through all vehicle models without repeats,
 * while remembering each plate's assigned sprite across all screens.
 */
public final class VehicleSpriteManager {
    private static final BufferedImage LOT_IMAGE;

    private static final List<BufferedImage> CAR_SPRITES = new ArrayList<>();
    private static final List<BufferedImage> VAN_SPRITES = new ArrayList<>();
    private static final List<BufferedImage> MOTO_SPRITES = new ArrayList<>();

    private static final List<Integer> CAR_DECK = new ArrayList<>();
    private static final List<Integer> VAN_DECK = new ArrayList<>();
    private static final List<Integer> MOTO_DECK = new ArrayList<>();

    private static final List<AssignedSprite> ASSIGNED_SPRITES = new ArrayList<>();

    static {
        LOT_IMAGE = loadFirstAvailable("/images/parking_slot.png", "/images/parking_slot.jpg");

        addIfFound(CAR_SPRITES, "/images/car.png", "/images/car.jpg");
        addIfFound(CAR_SPRITES, "/images/car2.png", "/images/car2.jpg");
        addIfFound(CAR_SPRITES, "/images/car3.png", "/images/car3.jpg");

        addIfFound(VAN_SPRITES, "/images/van.png", "/images/van.jpg");
        addIfFound(VAN_SPRITES, "/images/van2.png", "/images/van2.jpg");
        addIfFound(VAN_SPRITES, "/images/van3.png", "/images/van3.jpg");
        addIfFound(VAN_SPRITES, "/images/van4.png", "/images/van4.jpg");

        addIfFound(MOTO_SPRITES, "/images/motorcycle.png", "/images/motorcycle.jpg");
        addIfFound(MOTO_SPRITES, "/images/motorcycle2.png", "/images/motorcycle2.jpg");
        addIfFound(MOTO_SPRITES, "/images/motorcycle3.png", "/images/motorcycle3.jpg");
    }

    private VehicleSpriteManager() {
    }

    public static BufferedImage getLotImage() {
        return LOT_IMAGE;
    }

    /**
     * Returns a consistent, non-repeating vehicle sprite for the given Vehicle
     * using only ArrayList lookups.
     */
    public static synchronized BufferedImage getSpriteForVehicle(Vehicle vehicle, Vehicle_Type fallbackType) {
        Vehicle_Type type = resolveType(vehicle, fallbackType);
        List<BufferedImage> sprites = getSpriteList(type);
        if (sprites.isEmpty()) {
            return null;
        }

        if (vehicle == null || vehicle.getPlateNum() == null) {
            return sprites.get(0);
        }

        String normalizedPlate = vehicle.getPlateNum().trim().toUpperCase();

        // Check if this plate already has an assigned model
        for (AssignedSprite entry : ASSIGNED_SPRITES) {
            if (entry.type == type && entry.plate.equals(normalizedPlate)) {
                int idx = entry.spriteIndex;
                return (idx >= 0 && idx < sprites.size()) ? sprites.get(idx) : sprites.get(0);
            }
        }

        // Otherwise draw the next unique model from the shuffled deck and save it
        int nextIndex = drawNextIndexFromDeck(getDeckList(type), sprites.size());
        ASSIGNED_SPRITES.add(new AssignedSprite(type, normalizedPlate, nextIndex));
        return sprites.get(nextIndex);
    }

    private static List<BufferedImage> getSpriteList(Vehicle_Type type) {
        return switch (type) {
            case CAR -> CAR_SPRITES;
            case VAN -> VAN_SPRITES;
            case MOTORCYCLE -> MOTO_SPRITES;
        };
    }

    private static List<Integer> getDeckList(Vehicle_Type type) {
        return switch (type) {
            case CAR -> CAR_DECK;
            case VAN -> VAN_DECK;
            case MOTORCYCLE -> MOTO_DECK;
        };
    }

    private static int drawNextIndexFromDeck(List<Integer> deck, int count) {
        if (deck.isEmpty()) {
            for (int i = 0; i < count; i++) {
                deck.add(i);
            }
            Collections.shuffle(deck);
        }
        return deck.remove(0);
    }

    private static Vehicle_Type resolveType(Vehicle vehicle, Vehicle_Type fallback) {
        if (vehicle instanceof Car) return Vehicle_Type.CAR;
        if (vehicle instanceof Van) return Vehicle_Type.VAN;
        if (vehicle instanceof Motorcycle) return Vehicle_Type.MOTORCYCLE;
        return fallback != null ? fallback : Vehicle_Type.CAR;
    }

    /**
     * Maps each of the 15 slot IDs (C-01..C-05, V-01..V-05, M-01..M-05)
     * to normalized [x, y, width, height] ratios relative to parking_slot.png.
     */
    public static double[] getNormalizedSlotBounds(String slotId) {
        if (slotId == null) return null;
        String id = slotId.trim().toUpperCase();

        double[] topBottomCentersX = {0.184, 0.291, 0.399, 0.507, 0.614};

        // Top Car Row: C-01 to C-05
        if (id.startsWith("C-0")) {
            int idx = Integer.parseInt(id.substring(3)) - 1;
            if (idx >= 0 && idx < 5) {
                double w = 0.088;
                double h = 0.145;
                return new double[]{topBottomCentersX[idx] - w / 2, 0.195, w, h};
            }
        }

        // Bottom Van Row: V-01 to V-05
        if (id.startsWith("V-0")) {
            int idx = Integer.parseInt(id.substring(3)) - 1;
            if (idx >= 0 && idx < 5) {
                double w = 0.088;
                double h = 0.145;
                return new double[]{topBottomCentersX[idx] - w / 2, 0.648, w, h};
            }
        }

        // Right Motorcycle Column: M-01 to M-05
        double[] motoCentersY = {0.296, 0.401, 0.506, 0.611, 0.716};
        if (id.startsWith("M-0")) {
            int idx = Integer.parseInt(id.substring(3)) - 1;
            if (idx >= 0 && idx < 5) {
                double w = 0.078;
                double h = 0.086;
                return new double[]{0.733, motoCentersY[idx] - h / 2, w, h};
            }
        }
        return null;
    }

    private static void addIfFound(List<BufferedImage> list, String... paths) {
        BufferedImage img = loadFirstAvailable(paths);
        if (img != null) {
            list.add(img);
        }
    }

    private static BufferedImage loadFirstAvailable(String... paths) {
        for (String path : paths) {
            URL url = VehicleSpriteManager.class.getResource(path);
            if (url != null) {
                try {
                    BufferedImage raw = ImageIO.read(url);
                    if (raw != null) {
                        return stripBlackBackgroundIfOpaque(raw);
                    }
                } catch (IOException ignored) {
                }
            }
        }
        return null;
    }

    private static BufferedImage stripBlackBackgroundIfOpaque(BufferedImage src) {
        if (src.getColorModel().hasAlpha()) {
            return src;
        }
        int w = src.getWidth();
        int h = src.getHeight();
        BufferedImage argb = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = src.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                if (r < 14 && g < 14 && b < 14) {
                    argb.setRGB(x, y, 0x00000000);
                } else {
                    argb.setRGB(x, y, 0xFF000000 | (rgb & 0x00FFFFFF));
                }
            }
        }
        return argb;
    }

    private static class AssignedSprite {
        final Vehicle_Type type;
        final String plate;
        final int spriteIndex;

        AssignedSprite(Vehicle_Type type, String plate, int spriteIndex) {
            this.type = type;
            this.plate = plate;
            this.spriteIndex = spriteIndex;
        }
    }
}