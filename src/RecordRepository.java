import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

public class RecordRepository {
    private static final String CSV_FILE = "parking_records.csv";
    private static final String CSV_HEADER = "PaymentID,Slot,PlateNumber,Timeframe,Method,Amount,Status";
    private static final int COLUMN_COUNT = 7;

    public static void addPaymentRecord(Payment payment, String slotId) throws ParkingException {
        if (payment == null) return;

        List<String[]> records = readAllRecords();
        records.add(new String[]{
                clean(payment.getPaymentID()),
                clean(slotId),
                clean(getPlate(payment)),
                "-",
                "-",
                String.format("%.2f", payment.getTotalAmount()),
                payment.getPaymentStatus().name()
        });
        writeAllRecords(records);
    }

    public static void updatePaymentRecord(Payment payment) throws ParkingException {
        if (payment == null || payment.getPaymentID() == null) return;

        List<String[]> records = readAllRecords();
        String targetId = payment.getPaymentID().trim();

        String timeframe = "1 hr(s)";
        if (payment.getTicket() != null) {
            timeframe = payment.getTicket().getBilledHours() + " hr(s)";
        }
        String method = payment.getPaymentMethod() != null ? payment.getPaymentMethod().name() : "CASH";
        // Discounted payments are labeled, e.g. "96.00 (20% Off)"
        String amount = String.format("%.2f", payment.getTotalAmount());
        if (payment.getDiscountAmount() > 0) {
            amount = amount + " (20% Off)";
        }
        String status = payment.getPaymentStatus().name();

        boolean updated = false;
        for (String[] row : records) {
            if (targetId.equalsIgnoreCase(row[0])) {
                row[3] = timeframe;
                row[4] = method;
                row[5] = amount;
                row[6] = status;
                updated = true;
                break;
            }
        }

        if (!updated) {
            String slot = "-";
            if (payment.getTicket() != null && payment.getTicket().getSlot() != null) {
                slot = payment.getTicket().getSlot().getSlotID();
            }
            records.add(new String[]{clean(targetId), clean(slot), clean(getPlate(payment)), timeframe, method, amount, status});
        }
        writeAllRecords(records);
    }

    public static void clearPendingRecords() throws ParkingException {
        removeByStatus("PENDING");
    }

    public static void clearPaidRecords() throws ParkingException {
        removeByStatus("PAID");
    }

    public static List<String[]> readAllRecords() throws ParkingException {
        List<String[]> rows = new ArrayList<>();
        File file = new File(CSV_FILE);
        if (!file.exists()) {
            return rows;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty() || line.startsWith("PaymentID,")) {
                    continue;
                }

                String[] parts = line.split(",", -1);
                for (int i = 0; i < parts.length; i++) {
                    parts[i] = parts[i].trim();
                }

                if (parts.length >= COLUMN_COUNT) {
                    rows.add(new String[]{parts[0], parts[1], parts[2], parts[3], parts[4], parts[5], parts[6]});
                } else if (parts.length == 6) {
                    // Older rows had no Timeframe column
                    String timeframe = "PAID".equalsIgnoreCase(parts[5]) ? "1 hr(s)" : "-";
                    rows.add(new String[]{parts[0], parts[1], parts[2], timeframe, parts[3], parts[4], parts[5]});
                }
            }
        } catch (IOException e) {
            throw new ParkingException("Could not read " + CSV_FILE + ": " + e.getMessage(), e);
        }
        return rows;
    }

    private static void removeByStatus(String status) throws ParkingException {
        List<String[]> records = readAllRecords();
        List<String[]> kept = new ArrayList<>();

        for (String[] row : records) {
            if (!status.equalsIgnoreCase(row[6])) {
                kept.add(row);
            }
        }

        if (kept.size() != records.size()) {
            writeAllRecords(kept);
        }
    }

    private static void writeAllRecords(List<String[]> records) throws ParkingException {
        try (PrintWriter writer = new PrintWriter(new FileWriter(CSV_FILE))) {
            writer.println(CSV_HEADER);
            for (String[] row : records) {
                writer.println(String.join(",", row));
            }
        } catch (IOException e) {
            throw new ParkingException("Could not save " + CSV_FILE + ": " + e.getMessage(), e);
        }
    }

    private static String getPlate(Payment payment) {
        if (payment.getTicket() != null && payment.getTicket().getVehicle() != null) {
            return payment.getTicket().getVehicle().getPlateNum();
        }
        return "-";
    }

    private static String clean(String value) {
        if (value == null || value.trim().isEmpty()) return "-";
        return value.trim().replace(",", " ");
    }

    public static double calculatePaidRevenue(List<String[]> records) {
        double total = 0.0;
        for (String[] row : records) {
            if (row.length >= 7 && "PAID".equalsIgnoreCase(row[6])) {
                try {
                    // Discounted rows look like "96.00 (20% Off)": keep only the number before the first space
                    String numericPart = row[5].trim();
                    int firstSpace = numericPart.indexOf(' ');
                    if (firstSpace >= 0) {
                        numericPart = numericPart.substring(0, firstSpace);
                    }
                    total += Double.parseDouble(numericPart);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return total;
    }
}
 
