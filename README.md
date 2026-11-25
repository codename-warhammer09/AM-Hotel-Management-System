# AM Hotel Management System

A JavaFX desktop application for the AM Hotel Group, developed as an Object-Oriented Programming Course Semester Project by collaborators Arsal Abbas Mirza and Mirza Abdul Rafea.

The system supports room allocation, guest check-in/check-out, guest lookup and history, staff and finance management, room maintenance, service add-ons, role-based accounts, and encrypted local records.

## Run the application

The project uses Java 25, Maven, and JavaFX 21.

```powershell
.\mvnw.cmd test
.\mvnw.cmd javafx:run
```

The Maven wrapper downloads the pinned Maven version on its first run, so a separate Maven installation is not needed. `Main` is a plain Java bootstrap that delegates to `HotelApplication`, avoiding the JDK's special module-path check on JavaFX application entry points. For a terminal launch, use `.\mvnw.cmd javafx:run` rather than raw `java` or Code Runner; the JavaFX Maven plugin supplies the required runtime modules.

On the first launch, create the initial administrator account. The application displays a generated referral key after setup; keep a copy before closing that screen. Later accounts need the key, a username, and a password, and can select either the receptionist or administrator role.

**Referral-key note:** The key is reusable. Anyone who has it can create an account and choose Administrator, so share it only with trusted users. The key is shown during first setup and is not stored in readable form for later display. An administrator can generate a replacement from the Finance & Rates tab; that immediately invalidates the old key, and the replacement is shown only once.

## Included workflows

- **Front desk:** assign the first available room of the chosen tier, validate guest details, check out by date, and print an itemized invoice. Same-day checkout has a one-night minimum.
- **Room matrix:** inspect all 100 rooms and see available, occupied, and maintenance states with vacancy totals. Administrators can move non-occupied rooms into or out of maintenance.
- **Guest directory:** search saved active and completed stays by partial name or exact ID/passport number.
- **Staff and finance:** administrators can update department headcounts/salaries, room-tier prices, and fixed/utility costs; payroll and the operating P&L are recalculated from those values.
- **Add-ons and estimates:** add meal, laundry, or airport-transfer line items to an invoice, or estimate charges for an active guest.

The initial setup uses 50 Standard rooms at Rs. 2,000/night, 30 Deluxe rooms at Rs. 3,500/night, and 20 Luxury Suites at Rs. 5,500/night, along with a configured staff roster and expense defaults. Rooms start vacant so new installations do not contain sample stays.

## Object-oriented layout

- `com.amhotel.model` — people, room tiers and state, stays, invoices, staff departments, and financial summaries.
- `com.amhotel.service` — booking, billing, guest search, account, and role-independent business rules.
- `com.amhotel.repository` — account metadata and encrypted hotel-state persistence.
- `com.amhotel.controller` and `com.amhotel.view` — JavaFX navigation and role-aware screens.
- `com.amhotel.exception` — clear account and persistence failures.

The local data directory is `%USERPROFILE%\.am-hotel-management-system`. Hotel records are serialized and protected with AES-GCM. Passwords are stored as salted PBKDF2 verifiers; the account registry contains the minimum metadata needed to verify a login and unlock the hotel data key.
