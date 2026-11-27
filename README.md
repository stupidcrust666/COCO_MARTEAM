# Smart Parking Management System (COCO_MARTEAM)

### Team Members
- Buro, Chloie M.
- Guday, Lorenzo Jose L.
- Hilado, Myrrh Felicity J.
- Lacia, Princess Jane A.
- Lumapak, Aldrin F.

---

A Java Swing desktop application designed for parking attendants and administrators to manage multi-zone vehicle check-ins, real-time slot availability, automated fee calculation with PWD/Senior discounts, payment processing, and persistent transaction history.

---

## Features & System Requirements Coverage

### 1. Multi-Screen Navigable GUI (`javax.swing`)
- **Native Look & Feel & Branding (`Main`, `BrandTheme`)**: Applies the operating system's native UI theme (`UIManager`), custom window titles, header typography, and the COCO MARTEAM logo icon across all frames.
- **Login Screen (`LoginForm`)**: Authenticates parking attendants and administrators with a password visibility toggle and input validation before granting access to the dashboard.
- **Parking Dashboard (`SmartParking`)**: Displays live occupancy across 10 typed slots (`C-01` to `C-04` for Cars, `M-01` to `M-04` for Motorcycles, and `V-01` to `V-02` for Vans) with color-coded status indicators (`AVAILABLE` / `OCCUPIED`), enforces vehicle-slot type matching and duplicate plate prevention via `ParkingFacade`, and tracks available capacity.
- **Checkout & Payment (`CheckoutPaymentForm`)**: Calculates parking duration (with a 1-hour minimum charge) using polymorphic rates from `Vehicle` subclasses (`PHP 20.00/hr` Motorcycle, `PHP 40.00/hr` Car, `PHP 60.00/hr` Van), dynamically applies a 20% PWD/Senior Citizen discount via the Decorator pattern, processes payments (`CASH`, `GCASH`, `PAYMAYA`, `CREDIT_CARD`, `DEBIT_CARD`), and releases the slot only after payment is confirmed.
- **Parking & Payment History (`RecordsHistoryForm`)**: Displays all `PENDING` and `PAID` transactions with parking duration (`Timeframe`), color-coded statuses, live keyword search, status filtering, automatic `PAID` revenue totals, and an administrator-protected **Clear History** utility that purges settled `PAID` records while preserving active `PENDING` sessions.

### 2. Persistent File Reading & Writing (`java.nio.file` / `java.io`)
- Automatically writes every new check-in (`PENDING`) and updates completed checkouts (`PAID`) with billed duration in **`parking_records.csv`** via `BufferedWriter` (`Files.newBufferedWriter`).
- Automatically reads saved records from **`parking_records.csv`** via `BufferedReader` (`Files.newBufferedReader`) upon startup and refresh so transaction logs persist across sessions, while purging orphaned `PENDING` rows from closed sessions when slots reset on launch.

### 3. Interactive User Feedback & Exception Handling (`JOptionPane`, `ParkingException`)
- Custom checked exception (`ParkingException`) thrown by `ParkingFacade` for business-rule violations (empty plates, occupied slots, vehicle-slot type mismatches, and duplicate payment settlements).
- Input validation alerts, administrator authorization prompts, and digital payment receipts upon successful check-in, checkout, history clearing, and logout.

---

## Object-Oriented Architecture

- **Abstraction, Inheritance & Polymorphism**: `Vehicle` (`abstract` base class) extended by concrete subclasses `Car`, `Motorcycle`, and `Van`, overriding `getHourlyRate()` and `getVehicleCategory()`.
- **Creational Design Pattern (Factory Pattern)**: `VehicleFactory` centralizes concrete `Vehicle` subclass instantiation (`Car`, `Motorcycle`, `Van`) based on `Vehicle_Type`.
- **Structural Design Pattern (Facade Pattern)**: `ParkingFacade` decouples Swing UI forms from backend subsystem coordination (`VehicleFactory`, `Parking_Slot`, `Ticket`, `Payment`, and CSV persistence).
- **Structural Design Pattern (Decorator Pattern)**: `FeeComponent` interface implemented by `BaseParkingFee` and dynamically wrapped by `PwdSeniorDiscountDecorator` to apply the 20% PWD/Senior Citizen discount.
- **Encapsulation & Domain Models**: `Parking_Slot`, `Ticket`, `Payment`, and `BrandTheme`, supported by domain enums `Vehicle_Type`, `Payment_Method`, and `Payment_Status`.
- **Exception Handling**: `ParkingException` for domain and business-rule validation.

---

## Default Credentials & How to Run

- **Administrator:** `admin` / `admin123` *(also required to authorize clearing history)*
- **Attendant:** `attendant` / `park123`
- **Entry Point:** Run `Main.java` in IntelliJ IDEA (JDK 17+).