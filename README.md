# AM Hotel Management System

A JavaFX desktop application for AM Hotel Groups, developed as an Object-Oriented Programming Course Semester Project by Arsal Abbas Mirza (013) and Mirza Abdul Rafea (027) - students at the Department of Computer Engineering, COMSATS University Islamabad, Lahore Campus.

The system supports room allocation, guest check-in/check-out, itemized invoice finalization and printing, guest lookup and history, staff and finance management, room maintenance, service add-ons, role-based accounts, and encrypted local records.

And it is, indeed, very cool.

## Run the application

The project uses JDK 25, Maven, and JavaFX 21.

```powershell
.\mvnw.cmd test
.\mvnw.cmd javafx:run
```

The Maven wrapper downloads the pinned Maven version on its first run, so a separate Maven installation is not needed. `Main` is a plain Java bootstrap that delegates to `HotelApplication`, avoiding the JDK's special module-path check on JavaFX application entry points. For a terminal launch, use `.\mvnw.cmd javafx:run` rather than raw `java` or Code Runner; the JavaFX Maven plugin supplies the required runtime modules.

The authentication screen displays the AM Hotel Groups logo for sign-in, registration, and initial setup. It includes a confirmed Quit action and adapts to resizable windows. On the first launch, create the initial administrator account. The application displays a generated referral key after setup; use its copy button before closing that screen. Later accounts need the key, a username, and a password, and can select either the receptionist or administrator role.

## Scene Builder layout

`src/main/resources/com/amhotel/view/authentication.fxml` is an editable FXML layout for the authentication screen. Open it directly in JavaFX Scene Builder. It is a visual starting point and is not currently loaded by the running application; the live screens are still built in Java.

The current application version is `v1.0.5` and is maintained as `1.0.5` in `src/main/resources/version-info.properties`; application features read it through the shared version utility and display it with the `v` prefix. Keep the Maven project version in `pom.xml` synchronized with the manifest. The test suite checks for drift; update both in the same commit when cutting a release.

**Referral-key note:** The key is reusable. Anyone who has it can create an account and choose Administrator, so share it only with trusted users. The key is encrypted for later display and remains available through the developer console after signing in. An administrator can generate a replacement from the Finance & Rates tab; that immediately invalidates the old key, and the replacement includes a copy button.

## Included workflows

- **Front desk:** assign the first available room of the chosen tier, register domestic or international guests with validated phone and identity details, then review and finalize an itemized invoice before checkout. Domestic guests provide a Pakistani mobile and CNIC or B-Form; international guests provide an E.164 phone number and passport. Add or remove custom expenses, apply discounts, and print the branded finalized invoice with its stay reference, active user, generation time, and verified approval attribution when applicable. Receptionist discounts above 25% require administrator credentials; administrator discounts are capped at 100%. Same-day checkout has a one-night minimum.
- **Room matrix:** inspect all 100 rooms and see available, occupied, and maintenance states with vacancy totals. Administrators can move non-occupied rooms into or out of maintenance.
- **Guest directory:** search saved active and completed stays by partial name or exact ID/passport number.
- **Staff and finance:** administrators can update department headcounts/salaries, room-tier prices, and fixed/utility costs; payroll and the operating P&L are recalculated from those values.
- **Add-ons and estimates:** add meal, laundry, or airport-transfer line items to an invoice, or estimate charges for an active guest.
- **Preferences:** the tab is reserved for future settings; the dashboard uses a fixed dark theme matching the authentication palette.
- **User performance:** administrators can view current-week check-ins and completed invoices by account, see receptionists with activity that week, and export the same information as branded Markdown reports. Reports include the logo and an ASCII brand fallback.

## Developer console and reports

Press `~` in the application window to open the semi-transparent developer console; `Esc` closes it. The initial developer passcode is the exact, case-sensitive phrase `Swordfish`. After authentication, the available commands are:

- `reset` — asks for confirmation, then removes account, hotel, performance, and dashboard preference records and generated AM reports (including the report-directory logo copy), and returns to first-time setup. The console logs, application action logs, and developer passcode are kept.
- `refkey` — displays the current referral key when it is available; requires a signed-in hotel user to unlock an active key.
- `newpword` — sets a replacement developer passcode (at least eight characters), stored as a salted password verifier.
- `status` — shows the signed-in user and role, room availability counts, and current application action-log file; requires a signed-in hotel user.
- `consolelog` — shows the latest numbered developer-console incident log; no hotel login is required.
- `actionlog` — shows the current application's action log; requires a signed-in administrator.
- `help` — prints the application version and author/date information, lists commands, and notes their user-login requirements.
- `version` — prints the application version from the canonical version manifest.
- `clear` — clears the console output.

`status` and `actionlog` require a signed-in hotel user; `actionlog` specifically requires an administrator. `refkey` requires sign-in only when revealing an active key. All commands require developer-console authentication; `reset` additionally requires confirmation.

Console incidents are written to `%USERPROFILE%\.am-hotel-management-system-console` in numbered `AMHM Console Log - [N].txt` files, with no more than 100 entries per file. This folder is separate from `%USERPROFILE%\.am-hotel-management-system`; reset preserves the audit trail and developer passcode. Password text is never included in the console log.

Application actions are recorded separately under `%USERPROFILE%\.am-hotel-management-system\logs`. A new timestamp-named, unlimited text log is created for each application launch and records the active user and significant front-desk and administration actions. Reset preserves these audit logs.

Successful check-ins and completed invoices are counted separately for the account performing each action. Administrators can export a Monday–Sunday performance report to `Documents\AM Reports`. When the application starts in a later month than the last recorded user action, it creates a Markdown report for that last active month, clears its monthly activity data, and shows a notice before sign-in. Reports include account serials, usernames, roles, action counts, period, generation time, and the AM Hotel Groups logo; a text-only ASCII header remains visible if the image cannot be rendered. The same shared branding helper is intended for future report generators. Audit logs and account/hotel data are not decorated with branding.

The initial setup uses 50 Standard rooms at Rs. 2,000/night, 30 Deluxe rooms at Rs. 3,500/night, and 20 Luxury Suites at Rs. 5,500/night, along with a configured staff roster and expense defaults. Rooms start vacant so new installations do not contain sample stays.

## Object-oriented layout

- `com.amhotel.model` — people, room tiers and state, stays, invoices, staff departments, and financial summaries.
- `com.amhotel.service` — booking, billing, guest search, account, and role-independent business rules.
- `com.amhotel.util` — shared logo-resource and ASCII-brand metadata.
- `com.amhotel.repository` — account metadata and encrypted hotel-state persistence.
- `com.amhotel.controller` and `com.amhotel.view` — JavaFX navigation and role-aware screens.
- `com.amhotel.exception` — clear account and persistence failures.

The local data directory is `%USERPROFILE%\.am-hotel-management-system`. Hotel records are serialized and protected with AES-GCM. Passwords are stored as salted PBKDF2 verifiers; the account registry contains the minimum metadata needed to verify a login and unlock the hotel data key. User-performance activity is kept separately from encrypted guest records so month-end reports can be generated before sign-in.
