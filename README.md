# Smart Parking Management System (COCO_MARTEAM)

### Team Members
- Buro, Chloie M.
- Guday, Lorenzo Jose L.
- Hilado, Myrrh Felicity J.
- Lacia, Princess Jane A.
- Lumapak, Aldrin F.

---

A Java Swing desktop application designed for parking attendants, administrators, and drivers to manage multi-zone vehicle check-ins, real-time 3D slot visualization, self-service driver ticket lookups, shift handovers, automated fee calculation with PWD/Senior discounts, payment processing, and persistent transaction history.

---

## Features & System Requirements Coverage

### 1. Multi-Screen Navigable GUI (`javax.swing`)
- **Native Look & Feel & Centralized Branding (`Main`, `BrandTheme`)**: Applies the operating system's native UI theme (`UIManager`), custom window titles, 22pt bold header typography, centralized window switching, authentication helpers, and the COCO MARTEAM logo icon (`/images/logo.png`) across all frames.
- **Login Screen (`LoginForm`)**: Renders a full-bleed branded backdrop (`poster.jpg` / `poster.png`), authenticates parking attendants and administrators with input validation, a `Show Password` toggle, a `Clear` button, Enter-key submission, and a direct **Driver Kiosk** portal button.
- **Interactive 3D Parking Dashboard & Shift Continuity (`SmartParking`, `ParkingLotAnimatorPanel`, `VehicleSpriteManager`)**:
  - Displays live occupancy across **15 typed slots** (`C-01` to `C-05` for Cars, `M-01` to `M-05` for Motorcycles, and `V-01` to `V-05` for Vans) alongside a split-pane interactive 3D overhead parking lot map with two-way row/slot selection synchronization.
  - Features animated drive-in parking on check-in, golden UFO beam-up animations on checkout, and non-repeating shuffled vehicle sprites per category (`ArrayList`-backed) synced across screens.
  - Enforces 3-to-8 character alphanumeric plate validation, duplicate active plate prevention, optional 20% PWD/Senior Citizen discount tagging at check-in, and vehicle-to-slot zone matching via `ParkingFacade`.
  - Prompts a shift-handover warning on **Logout** when active vehicles remain parked, preserving active sessions across attendant logins.
- **Self-Service Driver Kiosk (`DriverKioskSearchForm`, `DriverTicketDetailsForm`, `DriverParkingMapForm`)**:
  - Allows drivers to look up active parking sessions without staff login using their 3-character ticket code (e.g., `3F9`).
  - Displays vehicle type, assigned slot and zone, entry timestamp, billed duration, applied check-in discount, live running fee, and an interactive **3D Parking Slot View** highlighting their parked vehicle bay.
- **Checkout & Payment (`CheckoutPaymentForm`)**:
  - Calculates parking duration using a 1-hour minimum charge billed per hour or fraction thereof (`Math.ceil`) with polymorphic hourly rates (`PHP 20.00/hr` Motorcycle, `PHP 40.00/hr` Car, `PHP 60.00/hr` Van).
  - Automatically applies and locks the **20% PWD/Senior Citizen discount** recorded at check-in via `Ticket.getDecoratedFee()`, displaying both the crossed-out regular rate and the discounted total.
  - Processes payments across `CASH`, `GCASH`, `PAYMAYA`, `CREDIT_CARD`, and `DEBIT_CARD`, displays a confirmation receipt, and releases the slot only upon payment confirmation (cancelling or closing keeps the slot `OCCUPIED` and the record `PENDING`).
- **Parking & Payment History (`RecordsHistoryForm`)**:
  - Displays `PENDING` and `PAID` transactions with color-coded statuses, showing `"-"` placeholders for `Timeframe` and `Method` while a vehicle is still parked and appending `(20% Off)` in the `Amount (PHP)` column when discounted.
  - Provides live keyword search across `Payment ID`, `Slot`, `Plate Number`, `Timeframe`, and `Method`, a status filter dropdown (`ALL`, `PAID`, `PENDING`), and a **Refresh** button that resets both filters.
  - Computes real-time `Total Revenue` from settled `PAID` records via `RecordRepository` and includes an administrator-protected **Clear History** utility that deletes settled `PAID` records while preserving active `PENDING` sessions.

### 2. Persistent File Reading & Writing (`java.io`)
- **`RecordRepository` (`parking_records.csv`)**: Automatically writes new check-ins (`PENDING`) and updates completed checkouts (`PAID`) with billed duration, chosen payment method, and discount tags via `FileWriter` and `PrintWriter`. Any file problem is reported as a `ParkingException` instead of being silently ignored, and every new 3-character ticket code is checked against the history so two payments can never share a code.
- Automatically reads saved records via `BufferedReader` and `FileReader` on startup and refresh, aggregates settled revenue, and runs `RecordRepository.clearPendingRecords()` in `SmartParking`'s `static` initializer block so orphaned `PENDING` records from closed sessions are purged when slots reset on application launch.

### 3. Interactive User Feedback & Exception Handling (`JOptionPane`, `ParkingException`)
- Custom checked exception (`ParkingException`) thrown by `ParkingFacade` for domain rule violations (empty plates, occupied slots, vehicle-slot zone mismatches, duplicate payment settlements, and history-file read/write failures). A failed check-in is undone so the lot and `parking_records.csv` never disagree, and a payment that succeeds but cannot be saved still frees the slot and warns the attendant.
- Input validation warnings, shift-handover logout confirmations, administrator authorization prompts, and digital payment receipts upon successful check-in, checkout, history clearing, and logout.

---

## Object-Oriented Architecture

- **Abstraction, Inheritance & Polymorphism**: `Vehicle` (`abstract` base class) extended by concrete subclasses `Car`, `Motorcycle`, and `Van`, overriding `getHourlyRate()` and `getVehicleCategory()`.
- **Creational Design Pattern (Factory Pattern)**: `VehicleFactory` centralizes concrete `Vehicle` subclass instantiation (`Car`, `Motorcycle`, `Van`) based on `Vehicle_Type`.
- **Structural Design Pattern (Facade Pattern)**: `ParkingFacade` decouples Swing UI forms from backend subsystem coordination (`VehicleFactory`, `Parking_Slot`, `Ticket`, `Payment`, and `RecordRepository`).
- **Structural Design Pattern (Decorator Pattern)**: `FeeComponent` interface implemented by `BaseParkingFee` and dynamically wrapped by `PwdSeniorDiscountDecorator` via `Ticket.getDecoratedFee()` to apply the 20% PWD/Senior Citizen discount.
- **Encapsulation & Domain Models**: `Parking_Slot`, `Ticket`, `Payment`, `RecordRepository`, `BrandTheme`, `VehicleSpriteManager`, and `ParkingLotAnimatorPanel`, supported by domain enums `Vehicle_Type`, `Payment_Method`, and `Payment_Status`.
- **Exception Handling**: `ParkingException` for domain and business-rule validation.

---

## Default Credentials & How to Run

- **Administrator:** `admin` / `admin123` *(also required to authorize clearing history)*
- **Attendant:** `attendant` / `park123`
- **Driver Kiosk:** Click **Driver Kiosk** on the login screen and enter any active 3-character ticket ID(which can be found on the printed ticket issued by the parking attendant, and also below the dashboard when you click the parked vehicle).
- **Entry Point:** Run `Main.java` in IntelliJ IDEA (JDK 17+)