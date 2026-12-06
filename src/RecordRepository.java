import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles all reading and writing of parking_records.csv so the Swing forms and the
 * ParkingFacade never deal with file handling directly.
 *
 * Each record is a String array with 7 columns:
 * [0] PaymentID, [1] Slot, [2] PlateNumber, [3] Timeframe, [4] Method, [5] Amount, [6] Status
 */
public class RecordRepository {
    private static final String CSV_FILE = "parking_records.csv";
    private static final String CSV_HEADER = "PaymentID,Slot,PlateNumber,Timeframe,Method,Amount,Status";
    private static final int COLUMN_COUNT = 7;

    /**
     * Appends a new PENDING payment record at check-in.
     * Timeframe and Method are filled in later, when checkout is confirmed.
     */
    public static void addPaymentRecord(Payment payment, String slotId) {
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

    /**
     * Updates the matching record once checkout is confirmed: records the hours parked,
     * the payment method, the final amount, and the PAID status.
     */
    public static void updatePaymentRecord(Payment payment) {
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

        // Fallback: append a new row if the record was not found
        if (!updated) {
            String slot = "-";
            if (payment.getTicket() != null && payment.getTicket().getSlot() != null) {
                slot = payment.getTicket().getSlot().getSlotID();
            }
            records.add(new String[]{clean(targetId), clean(slot), clean(getPlate(payment)), timeframe, method, amount, status});
        }
        writeAllRecords(records);
    }

    /**
     * Removes unfinished PENDING records left over from a previous run
     * (parking slots always start empty when the program starts).
     */
    public static void clearPendingRecords() {
        removeByStatus("PENDING");
    }

    /**
     * Removes all settled PAID records. Active PENDING records stay untouched.
     */
    public static void clearPaidRecords() {
        removeByStatus("PAID");
    }

    /**
     * Reads every record from the CSV file. Older 6-column rows (without Timeframe)
     * are converted to the 7-column format. Returns an empty list if the file does not exist.
     */
    public static List<String[]> readAllRecords() {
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
            System.err.println("Could not read " + CSV_FILE + ": " + e.getMessage());
        }
        return rows;
    }

    private static void removeByStatus(String status) {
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

    private static void writeAllRecords(List<String[]> records) {
        try (PrintWriter writer = new PrintWriter(new FileWriter(CSV_FILE))) {
            writer.println(CSV_HEADER);
            for (String[] row : records) {
                writer.println(String.join(",", row));
            }
        } catch (IOException e) {
            System.err.println("Could not write " + CSV_FILE + ": " + e.getMessage());
        }
    }

    private static String getPlate(Payment payment) {
        if (payment.getTicket() != null && payment.getTicket().getVehicle() != null) {
            return payment.getTicket().getVehicle().getPlateNum();
        }
        return "-";
    }

    /**
     * Replaces commas so a value can never break the CSV columns; empty values become "-".
     */
    private static String clean(String value) {
        if (value == null || value.trim().isEmpty()) return "-";
        return value.trim().replace(",", " ");
    }

    public static double calculatePaidRevenue(List<String[]> records) {
        double total = 0.0;
        for (String[] row : records) {
            if (row.length >= 7 && "PAID".equalsIgnoreCase(row[6])) {
                try {
                    String numericPart = row[5].split("\\s+")[0];
                    total += Double.parseDouble(numericPart);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return total;
    }
}
 