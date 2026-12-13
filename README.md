# Kilometre | Vehicle Rental Management System

A Core Java mini project for an MCA practical. A rental clerk registers drivers, checks a car, bike or van against a date range, records the handover and return, and issues an itemised invoice. The records stay on the same computer between sessions.

## Run on Windows

1. Extract the entire ZIP into a writable folder, such as Documents.
2. Open the extracted **VehicleRentalManagementSystem** folder. Keep **Kilometre.jar** and the **lib** folder together.
3. Double-click **run.bat**. Use Java 17 or newer. A full JDK also lets you build and test the source.

The launcher checks JAVA_HOME, a standard Windows JDK installation and then the Java command on PATH. On macOS or Linux, open a terminal in the project folder and run `java -jar Kilometre.jar`. The H2 JDBC driver is bundled. The application runs offline.

## First demonstration

The first launch creates seven sample vehicles, three fictional customers and three example rentals. Sample dates are relative to that first launch. The app seeds these records once.

1. Open **Customers → Register customer**. Use a fictional name, 10-digit phone number and a unique sample driving-licence identifier.
2. Open **Fleet → Find dates**. Set pickup to today and due back to two days later. Select **Maruti Swift** and choose **Reserve vehicle**. Select your new driver. The agreed hire is ₹3,600 at ₹1,800 per day.
3. Confirm. The new entry appears in **Rentals**. Return to **Fleet**, clear the date filter if active, and try to reserve the Swift for overlapping dates. The form explains the conflict.
4. Return to the first reservation. Choose **Record pickup**, then **Record return**. Open the invoice and choose **Save as text** or **Print**.
5. For a late invoice on the first day, open the example returned **Tata Nexon** rental, R-0003. Its two booked days and one overdue day total ₹8,450.
6. Close and reopen the application to show persistence. A fresh copy in a separate folder gives you a fresh demonstration dataset.

Read **Vehicle_Rental_Viva_Guide.pdf** for the presentation script, schema, concept map, worked bill and viva questions.

## Rental desk operations

| Screen | Operations |
| --- | --- |
| Fleet | Search, sort, filter by category, find availability for a date range, add a vehicle, change its rate, move it into or out of the service bay, reserve it. |
| Customers | Register, search and update drivers. Licences are unique after spaces, hyphens and case are normalised. |
| Rentals | Search by reference, customer, vehicle or registration, filter by state, record pickup, cancel a reservation, receive a return and reopen an invoice. |
| Invoice | Display line items, print through the operating system or save a UTF-8 text file in a chosen folder. |

**Keyboard controls.** Alt+F, Alt+R and Alt+C open Fleet, Rentals and Customers. Ctrl+F focuses the current search. F5 reloads records. Tab moves focus and Escape closes a form. Column headings sort records. Select a table row to update the slip alongside it.

## Rules you can explain

- A rental spans the pickup date up to the due date. The due date is excluded from booked days. A Monday-to-Tuesday hire counts as one day. An overlapping reservation fails. Two consecutive reservations can share a handover date.
- Pickup is available from the start date until the day before the due date. The previous driver must have returned the vehicle first.
- The full booked period is chargeable, including an early return. Each day after the due date adds the originally agreed daily rate and a fixed category premium. The sample premiums are ₹500 for a car, ₹150 for a bike and ₹750 for a van.
- A vehicle still out on its due date blocks new reservations until its return is recorded. Existing future reservations stay in the register. A due-date return incurs zero late days.
- The desk records pickup and return using its current local date. Moving a vehicle into the service bay requires closing or cancelling its open rentals.
- Cancellation preserves the rental history and releases the reserved dates. The invoice uses the customer name, rate and premium stored at booking.

## Source map

All Java packages start with `edu.kilometre`.

| Source | Responsibility |
| --- | --- |
| `App.java` | Finds the data folder and starts the Swing application. |
| `model/Vehicle.java`, `Car.java`, `Bike.java`, `Van.java` | Encapsulation, abstract type, inheritance and overridden pricing behaviour. |
| `model/Rental.java`, `RentalStatus.java`, `Charge.java` | Immutable booking data, allowed states and billing components. |
| `service/RentalService.java`, `Availability.java` | Reservation rules, state transitions and availability checks. |
| `service/Pricing.java`, `Receipt.java` | Overloaded quotes, date arithmetic, exact money and file export. |
| `service/RentalException.java`, `BookingConflictException.java` | Checked business exceptions and a specialised conflict type. |
| `data/Database.java`, `Registers.java`, `DemoData.java` | Connections, transactions, prepared statements, object mapping and first-run fixtures. |
| `ui/DeskFrame.java`, `RegisterPanel.java`, `Forms.java`, `FormDialog.java` | Register screens, keyboard controls and background Swing workers. |
| `src/main/resources/schema.sql` | Tables, constraints, foreign keys and indexes. |
| `src/test/java/edu/kilometre/AcceptanceTest.java` | Executable regression suite against a temporary H2 file. |

Find the package directories under `src/main/java/edu/kilometre/`. `DeskSnapshot` holds an immutable set of lists for one register refresh. `RegisterPanel<T>` shares table, search and selection behaviour across the three screens.

## Build and test

Use a JDK 17+ in the project folder. These commands use the bundled driver.

| Task | Windows | macOS / Linux |
| --- | --- | --- |
| Rebuild the runnable JAR | `build.bat` | `java tools/Build.java` |
| Rebuild and run all acceptance checks | `build.bat test` | `java tools/Build.java test` |
| Start the packaged application | `run.bat` | `java -jar Kilometre.jar` |

A passing run prints **43 acceptance checks passed**. Tests use a fixed clock and a separate temporary database. The concurrency test starts two worker threads against the same vehicle and overlapping dates. One transaction commits and the other receives a booking conflict.

For IDE use, select JDK 17+, add `src/main/java` as a source folder, `src/main/resources` as a resource folder and `lib/h2-2.2.224.jar` to the runtime classpath. Run `edu.kilometre.App`. The supplied build command also works in an IDE terminal.

## Data and recovery

The packaged application creates **data/kilometre.mv.db** beside the runnable JAR. Running from compiled classes uses the current working directory. Close the app before copying the data directory to back it up. To open a separate demo desk, run `java -Dkilometre.data=demo-data -jar Kilometre.jar`.

The application targets a single counter on one computer. It uses a separate JDBC connection per transaction. A row lock on the vehicle protects the availability check and the following write. Database failures roll back the transaction, while SwingWorker keeps storage work off the event dispatch thread.

If startup fails, check the Java version, extract the full archive, use a writable folder and close any other running copy that has the same database open. For driver attribution and source availability, see **lib/H2-NOTICE.txt**.
