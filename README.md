# Smart Parking Management System (COCO_MARTEAM)

### Team Members
- Buro, Chloie M.
- Guday, Lorenzo Jose L.
- Hilado, Myrrh Felicity J.
- Lacia, Princess Jane A.
- Lumapak, Aldrin F.

---

A Java Swing desktop application designed for parking attendants and administrators to manage multi-zone vehicle check-ins, real-time slot availability, shift handovers, automated fee calculation with PWD/Senior discounts, payment processing, and persistent transaction history.

---

## Features & System Requirements Coverage

### 1. Multi-Screen Navigable GUI (`javax.swing`)
- **Native Look & Feel & Branding (`Main`, `BrandTheme`)**: Applies the operating system's native UI theme (`UIManager`), custom window titles, 18pt bold header typography, and the COCO MARTEAM logo icon across all frames.
- **Login Screen (`LoginForm`)**: Authenticates parking attendants and administrators with input validation, a `Show Password` toggle, a `Clear` button, and Enter-key submission before launching the dashboard.
- **Parking Dashboard & Shift Continuity (`SmartParking`)**:
  - Displays live occupancy across 10 typed slots (`C-01` to `C-04` for Cars, `M-01` to `M-04` for Motorcycles, and `V-01` to `V-02` for Vans) with color-coded status indicators (`AVAILABLE` in green / `OCCUPIED` in red) and a real-time availability counter.
  - Enforces 3-to-8 character alphanumeric plate validation (normalizing hyphens and extra spaces), duplicate active plate prevention, and vehicle-to-slot zone matching via `ParkingFacade`.
  - Encapsulates active stays directly inside each `Parking_Slot` (`currentTicket` linked 1-to-1 with `Payment`) and prompts a shift-handover warning on **Logout**, keeping active parked vehicles intact across attendant logins within the same running session.
- **Checkout & Payment (`CheckoutPaymentForm`)**:
  - Calculates billed parking hours via `Ticket.getBilledHours()` (1-hour minimum charge rounded up per hour or fraction thereof) using polymorphic hourly rates (`PHP 20.00/hr` Motorcycle, `PHP 40.00/hr` Car, `PHP 60.00/hr` Van).
  - Dynamically applies a **20% PWD/Senior Citizen discount** via the Decorator pattern, recalculating the payable total in real time when toggled.
  - Processes payments across `CASH`, `GCASH`, `PAYMAYA`, `CREDIT_CARD`, and `DEBIT_CARD`, displays a confirmation receipt, and releases the slot only upon payment confirmation (cancelling clears the provisional exit time while keeping the slot `OCCUPIED` and the record `PENDING`).
- **Parking & Payment History (`RecordsHistoryForm`)**:
  - Displays `PENDING` and `PAID` transactions with color-coded statuses, showing `"-"` placeholders for `Timeframe` and `Method` while a vehicle is still parked and appending `(20% Off)` in the `Amount (PHP)` column when a discount is applied.
  - Provides live keyword search across `Payment ID`, `Slot`, `Plate Number`, `Timeframe`, and `Method`, a status filter dropdown (`ALL`, `PAID`, `PENDING`), a **Refresh** button that resets both filters, and single-window focus management.
  - Computes real-time `Total Revenue` from settled `PAID` records and includes an administrator-protected **Clear History** utility that deletes settled `PAID` records while preserving active `PENDING` sessions.

### 2. Persistent File Reading & Writing (`java.io` via `RecordRepository`)
- Isolates all CSV persistence inside **`RecordRepository`**, keeping Swing UI forms and `ParkingFacade` decoupled from file I/O.
- Automatically appends new check-ins (`PENDING`) and updates completed checkouts (`PAID`) with billed duration, chosen payment method, and discount labels in **`parking_records.csv`** via `PrintWriter` and `FileWriter`.
- Automatically reads saved records from **`parking_records.csv`** via `BufferedReader` and `FileReader` on startup and refresh (maintaining backward compatibility with legacy 6-column rows), while calling `RecordRepository.clearPendingRecords()` on application launch so orphaned `PENDING` records from closed sessions are purged when slots reset.

### 3. Interactive User Feedback & Exception Handling (`JOptionPane`, `ParkingException`)
- Custom checked exception (`ParkingException`) thrown by `ParkingFacade` for domain rule violations (empty plates, occupied slots, vehicle-slot zone mismatches, and duplicate payment settlements).
- Input validation warnings, shift-handover logout confirmations, administrator authorization prompts, and digital payment receipts upon successful check-in, checkout, history clearing, and logout.

---

## Object-Oriented Architecture (18 Classes)

- **Abstraction, Inheritance & Polymorphism**: `Vehicle` (`abstract` base class) extended by concrete subclasses `Car`, `Motorcycle`, and `Van`, overriding `getHourlyRate()` and `getVehicleCategory()`.
- **Creational Design Pattern (Factory Pattern)**: `VehicleFactory` centralizes concrete `Vehicle` subclass instantiation (`Car`, `Motorcycle`, `Van`) based on `Vehicle_Type`.
- **Structural Design Pattern (Facade Pattern)**: `ParkingFacade` decouples Swing UI forms from backend subsystem coordination (`VehicleFactory`, `Parking_Slot`, `Ticket`, `Payment`, and `RecordRepository`).
- **Structural Design Pattern (Decorator Pattern)**: `FeeComponent` interface implemented by `BaseParkingFee` and dynamically wrapped by `PwdSeniorDiscountDecorator` to apply the 20% PWD/Senior Citizen discount.
- **Repository & Domain Models**: `RecordRepository` for CSV persistence, alongside encapsulated domain models `Parking_Slot`, `Ticket`, `Payment`, `BrandTheme`, and enums `Vehicle_Type`, `Payment_Method`, and `Payment_Status`.
- **Exception Handling**: `ParkingException` for domain and business-rule validation.

---

## Default Credentials & How to Run

- **Administrator:** `admin` / `admin123` *(also required to authorize clearing history)*
- **Attendant:** `attendant` / `park123`
- **Entry Point:** Run `Main.java` in IntelliJ IDEA (JDK 17+).