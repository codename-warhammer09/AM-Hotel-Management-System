# AM Hotel Management System: Complete Codebase Guide

## 1. What this application is

The AM Hotel Management System is a local, desktop JavaFX hotel operations application. It provides:

- First-time administrator setup and account registration
- Password-based sign-in for administrators and receptionists
- Encrypted hotel-state persistence
- Room check-in and checkout
- Itemized invoices, discounts, add-ons, and printing
- A 100-room inventory split into three room tiers
- Guest history and identification/name search
- Staff headcount and salary management
- Fixed-cost and utility-cost management
- Room prices and P&L calculations
- Weekly and monthly staff-performance reports
- Per-user light/dark dashboard preferences
- Application audit logs
- A protected developer console
- Account referral-key rotation
- Local application reset

The application is local-first. It does not use a database server or network API. It stores account metadata and preferences in properties files, encrypted hotel records in a binary file, and audit/activity/report files in the user's home and Documents folders.

The implementation is organized into five main package roles:

| Package | Responsibility |
|---|---|
| `com.amhotel.model` | Durable domain objects: rooms, guests, stays, invoices, departments, staff, and financial totals |
| `com.amhotel.service` | Business rules and multi-object operations |
| `com.amhotel.repository` | File formats, encryption support, and local persistence |
| `com.amhotel.controller` | JavaFX/application lifecycle and coordination between views and repositories |
| `com.amhotel.view` | JavaFX controls, screens, dialogs, and event handlers |

## 2. Technology, build, and entry point

### Build configuration

`pom.xml` defines:

- Maven project group `com.amhotel`
- Artifact `am-hotel-management-system`
- Version `0.9.1`
- Java compiler release 25
- JavaFX version 21.0.4
- JavaFX controls and JavaFX FXML dependencies
- JUnit Jupiter 5.11.4 for tests
- Maven compiler plugin 3.13.0
- Maven Surefire 3.5.2

The canonical application version is stored in `src/main/resources/version-info.properties` and read by `ApplicationVersion`. Keep the Maven project version synchronized; `ApplicationVersionTest` fails if the values drift.
- JavaFX Maven plugin 0.0.8
- Main class `com.amhotel.Main`
- Source directory `src`
- Test source directory `src/test/java`
- Exclusion of `test/**` from the normal Maven source compilation

The project includes Maven wrapper scripts `mvnw` and `mvnw.cmd`. `.mvn/wrapper/maven-wrapper.properties` pins Maven wrapper 3.3.2 and Maven distribution 3.9.9. The normal launch is:

```powershell
.\mvnw.cmd javafx:run
```

The normal test command is:

```powershell
.\mvnw.cmd test
```

The Maven wrapper avoids requiring a separately installed Maven executable. `.vscode/settings.json` sets Java build configuration updates to interactive. `.gitignore` ignores the `.vscode` folder, although that folder is present in this working tree.

### Entry chain

The launch chain is:

1. `Main.main(String[] args)` runs.
2. `Main` calls `Application.launch(HotelApplication.class, args)`.
3. JavaFX constructs `HotelApplication`.
4. `HotelApplication.start(Stage)` creates `ApplicationController`.
5. `ApplicationController` begins the application action log and creates account, hotel, performance, theme, and developer-console services.
6. `ApplicationController.showAuthentication()` creates the authentication scene.
7. `AuthenticationView` asks `AccountService` whether the account registry exists.
8. On sign-in or setup, the controller loads or creates the hotel and replaces the scene with `DashboardView`.

`Main` is a plain Java entry point so IDE launchers do not run JavaFX's module-path special launch check. `HotelApplication` is kept separate as the actual JavaFX `Application` subclass.

### Application lifecycle

`HotelApplication.stop()` calls `ApplicationController.close()`.

`ApplicationController.close()`:

- Records `APPLICATION_CLOSED` in the application log.
- If signed in, includes the username and then closes the `Session`.
- If signed out, logs a null username.
- Closing the session zeroes its private data-key array.

The same session-key cleanup is used after:

- Failed first setup
- Failed hotel loading
- Logout
- Reset
- Application close
- Administrator credential verification

## 3. Source-of-truth directory layout

```text
src/com/amhotel/
  Main.java
  HotelApplication.java
  controller/ApplicationController.java
  exception/
  model/
  repository/
  service/
  view/

src/main/resources/com/amhotel/view/dashboard.css
src/test/java/com/amhotel/
  controller/
  repository/
  service/
```

The `target/` directory is generated build output and is not source code. It contains compiled classes, test classes, reports, Maven status files, and the JAR.

## 4. Domain model

### `Person`

`Person` is an abstract serializable base class currently used by `Guest`.

Fields:

- `fullName`
- `identificationNumber`

Constructor behavior:

- Both values must be non-null and nonblank.
- Both values are trimmed.

Methods:

- `getFullName()`
- `getIdentificationNumber()`
- Private `requireText(...)`

### `Guest`

`Guest` extends `Person`.

Additional field:

- `contactNumber`

Constructor behavior:

- Calls `super(fullName, identificationNumber)`.
- Rejects a blank contact number.
- Trims the contact number.

Method:

- `getContactNumber()`

The application does not maintain individual employee records. Staffing is represented by department-level totals in `StaffDepartment`; the unused `StaffMember` model has been removed.

### `Department`

`Department` is an enum with five groups:

| Enum value | Display name | Default headcount | Default monthly salary |
|---|---|---:|---:|
| `HOUSEKEEPING` | Housekeeping | 15 | Rs. 25,000 |
| `ADMINISTRATION` | Administration | 4 | Rs. 45,000 |
| `KITCHEN` | Kitchen / Catering | 6 | Rs. 32,000 |
| `IT_SUPPORT` | IT Support | 2 | Rs. 50,000 |
| `SECURITY` | Security | 5 | Rs. 28,000 |

Methods:

- `getDisplayName()`
- `getDefaultHeadcount()`
- `getDefaultSalary()`

### `StaffDepartment`

This serializable object contains one department's live headcount and monthly salary per person.

Fields:

- `department`
- `headcount`
- `monthlySalary`

Constructor behavior:

- Rejects negative headcount.
- Rejects negative or non-finite salary.

Methods:

- `getDepartment()`
- `getHeadcount()`
- `setHeadcount(int)`
- `getMonthlySalary()`
- `setMonthlySalary(double)`
- `getMonthlyPayroll()`, calculated as `headcount * monthlySalary`

### `RoomStatus`

The room status enum has exactly:

- `AVAILABLE`
- `OCCUPIED`
- `MAINTENANCE`

### `Room`

`Room` is an abstract serializable base class.

Fields:

- `roomNumber`
- `nightlyRate`
- `status`, initially `AVAILABLE`
- `currentStay`, initially `null`

Constructor behavior:

- Room number must be at least 1.
- Nightly rate must be finite and greater than zero.

Abstract method:

- `getRoomType()`

Other methods:

- `getRoomNumber()`
- `getNightlyRate()`
- `setNightlyRate(double)`: requires a finite positive rate
- `getStatus()`
- `getCurrentStay()`
- `checkIn(Stay)`: only works for an available room; validates that the stay belongs to this room
- `checkOut()`: only works for an occupied room with a current stay; returns the stay and clears occupancy
- `markForMaintenance()`: prevents occupied rooms from entering maintenance
- `markAvailable()`: prevents occupied rooms from being made available

### `StandardRoom`, `DeluxeRoom`, `SuiteRoom`

These are concrete serializable `Room` subclasses.

Room names:

- `StandardRoom`: `Standard`
- `DeluxeRoom`: `Deluxe`
- `SuiteRoom`: `Luxury Suite`

Each constructor forwards the room number and initial nightly rate to `Room`.

### `HotelState`

`HotelState` is the entire encrypted hotel snapshot.

It serializes:

- 100 `Room` objects
- Stay history
- Department roster data
- Gross revenue
- Fixed expenses
- Utility expenses

Initial inventory:

- Rooms 1–50: Standard, Rs. 2,000/night
- Rooms 51–80: Deluxe, Rs. 3,500/night
- Rooms 81–100: Luxury Suite, Rs. 5,500/night

Initial fixed expenses are Rs. 120,000 and utility expenses are Rs. 75,000. Departments receive their default headcounts and salaries.

Methods:

- `getRooms()` — unmodifiable list
- `getRoom(int)` — validates 1–100 and returns the matching slot
- `getStayHistory()` — unmodifiable list
- `addStay(Stay)` — appends a stay
- `removeStay(Stay)` — removes the exact stay object, used to roll back failed check-in persistence
- `getDepartments()` — unmodifiable department map
- `getTotalRevenue()`
- `addRevenue(amount)` — rejects negative/non-finite and overflow to a non-finite total
- `removeRevenue(amount)` — rejects negative, non-finite, or values greater than the running total
- `getFixedExpenses()`
- `setFixedExpenses(double)`
- `getUtilityExpenses()`
- `setUtilityExpenses(double)`
- Private `requireExpense(double)`

### `Stay`

`Stay` is the durable record for one guest visit.

Fields:

- Random UUID reference
- Room number
- Guest
- Check-in date
- Check-out date
- Invoice

The reference is a random UUID. No external reference counter is used.

Methods:

- `getReference()`
- `getRoomNumber()`
- `getGuest()`
- `getCheckInDate()`
- `getCheckOutDate()`
- `getInvoice()`
- `isActive()` — true until `checkOutDate` is set
- `complete(date, invoice)` — only works for active stays with a date not before check-in and a non-null invoice
- `reopenAfterFailedSave(expectedInvoice)` — restores an active stay and removes the invoice when the exact invoice object is the expected one

The rollback mechanism exists to reverse in-memory checkout state if the encrypted hotel file cannot be saved.

### `InvoiceLine`

An `InvoiceLine` contains:

- Description
- Quantity
- Unit price

Validation requires:

- Nonblank description
- Quantity at least 1
- Finite non-negative unit price

Methods:

- `getDescription()`
- `getQuantity()`
- `getUnitPrice()`
- `getLineTotal()`

### `Invoice`

`Invoice` implements `Billable` and is serializable.

Fields:

- Number of billed nights
- Room charges
- Unmodifiable-view-backed copy of add-on list
- Subtotal
- Discount percentage
- Discount amount
- Total

Validation:

- At least one night
- Finite room charges, non-negative
- Add-on list exists and has no null lines
- Discount is finite and between 0 and 100 inclusive

The discount is rounded using `BigDecimal` to two decimal places with `HALF_UP`, then capped at the subtotal. The total is never lower than zero.

Methods:

- `getNights()`
- `getRoomCharges()`
- `getAddOns()`
- `getSubtotal()`
- `getDiscountPercent()`
- `getDiscountAmount()`
- `getTotal()`

The no-argument two-value room/invoice constructor is intentionally covered as a convenience constructor with zero percent discount.

### `Billable`

`Billable` is a single-method interface exposing `getTotal()`.

### `FinancialSummary`

`FinancialSummary` copies the payroll map into an `EnumMap` and makes it unmodifiable.

It calculates:

- Gross revenue
- Total monthly payroll
- Fixed expenses
- Utility expenses
- Total expenses
- Net income

Net income is `grossRevenue - totalExpenses`. The UI distinguishes zero/positive surplus from a negative deficit.
For dashboard P&L, gross revenue is restricted to invoices whose completed stay has a checkout date in the selected month. Payroll, fixed expenses, and utilities are monthly values. The separate `HotelState.totalRevenue` remains the cumulative ledger and is not used as monthly P&L revenue.

### `UserRole`

`UserRole` has:

- `RECEPTIONIST`
- `ADMINISTRATOR`

Administrator tabs are built only for administrator sessions. Receptionists can still complete normal desk work but need re-authentication for discounts above 25%.

## 5. Account security and login

The account system uses JDK cryptographic primitives through `CryptoSupport`.

### Crypto constants

`CryptoSupport` uses:

- 16-byte password/referral salt
- 12-byte AES-GCM IV
- 64-byte PBKDF2-derived material
- 310,000 PBKDF2 iterations
- PBKDF2-HMAC-SHA256
- AES-GCM with a 128-bit authentication tag
- 32-byte AES hotel data key

### Password processing

For signup or login:

1. Convert the password into a `char[]`.
2. Generate or obtain a 16-byte salt.
3. Derive 64 bytes using PBKDF2-HMAC-SHA256.
4. Split the result:
   - First 32 bytes become the password/referral verifier or confirm comparison value.
   - Last 32 bytes become the AES wrapping key.
5. Clear temporary byte arrays and password characters as soon as possible.

This is not a reversible password store. The persisted values include a salt and verifier, not the password.

### First administrator setup

`AccountService.createFirstAdministrator(username, password)`:

1. Validates username and password.
2. Rejects setup if the account repository already exists.
3. Generates a random 24-character referral key.
4. Generates a 16-byte referral salt.
5. Derives referral material.
6. Generates a fresh 32-byte hotel data key.
7. Wraps the hotel data key with the second half of referral material.
8. Encrypts a copy of the referral key with the data key for later display.
9. Generates a password salt.
10. Derives password material.
11. Wraps the hotel data key with the second half of password material.
12. Stores an `AccountRecord` for the administrator.
13. Stores an `AccountRegistry`.
14. Returns a `Session` containing the username, role, and a private copy of the data key.

The returned referral key is shown once through `ReferralKeyNotice`.

The username format is 3–32 characters from letters, digits, dots, dashes, and underscores. Passwords require at least eight characters.

### Normal account registration

`AccountService.register(...)`:

1. Validates username/password.
2. Rejects a null role.
3. Loads the account registry.
4. Rejects duplicate usernames case-insensitively.
5. Derives material from the entered referral key and registry referral salt.
6. Compares the derived first half to the stored referral verifier with `MessageDigest.isEqual`.
7. Uses the second half of referral material to decrypt the wrapped hotel data key.
8. Derives material from the new account password.
9. Wraps the shared hotel data key again for the new account.
10. Creates and stores an `AccountRecord`.
11. Returns a `Session`.

Because all accounts unwrap the same shared hotel data key, they can open the same encrypted hotel file.

### Login

`AccountService.login(username, password)`:

1. Rejects blank username or an empty password.
2. Loads the registry.
3. Finds the account case-insensitively.
4. Derives the password material using that account's saved salt.
5. Constant-time compares the first half to the saved password verifier.
6. Uses the second half to unwrap the shared hotel data key.
7. Returns a `Session`.

On generic failure, the UI receives `Username or password is incorrect.` rather than distinguishing the missing account from password mismatch.

### `AccountRecord`

Each account record stores:

- Username
- Role
- Password salt
- Password verifier
- Wrapped data-key IV
- Wrapped data-key ciphertext

Its getters clone byte arrays. This reduces accidental sharing and helps temporary-key cleanup.

### `AccountRegistry`

The registry stores the account list and referral-key fields:

- Referral salt
- Referral verifier
- Referral wrapped-key IV
- Referral wrapped-key ciphertext
- Referral display IV
- Referral display ciphertext

`findAccount(username)` is case-insensitive.

`withAccount(account)` creates an updated registry with the extra account while preserving both encrypted referral-display fields.

`withReferralKey(...)` creates an updated registry with a new referral salt/verifier/wrapped key and optional display encryption fields.

### Session

`Session` is a successful-login token in memory.

It stores:

- Username
- Role
- A private copy of the 32-byte hotel data key

`copyDataKey()` returns a clone. Callers can clear their copy without clearing the session copy. `close()` zeroes the session's own array.

### Administrator credential verification

The higher-discount flow calls `authenticateAdministrator(username, password)`.

It:

- Logs in through the normal login path
- Checks that the resulting role is administrator
- Closes the temporary session
- Clears the supplied password characters
- Returns an `AdministratorApproval` capability for an administrator, or `null` for rejected credentials/roles

The approval object's constructor is private, so callers cannot create one by supplying an arbitrary administrator username. `HotelService.finalizeCheckoutWithApproval` requires that object for a receptionist's discount above 25%. The legacy `finalizeCheckout(..., String)` signature remains for source compatibility, but a nonblank string is no longer treated as proof of approval. `verifyAdministratorCredentials(...)` also remains as a boolean compatibility method.

The verified username is available on the approval object and is included in audit details. The object represents a successful live login check; it is not a cryptographic signature or a persistent approval record.

## 6. Referral keys

A referral key is a random 24-character string generated from:

```text
ABCDEFGHJKLMNPQRSTUVWXYZ23456789
```

This alphabet excludes ambiguous characters such as `I`, `O`, `0`, and `1`. Each character is generated by `SecureRandom`.

The referral key is:

- PBKDF2-derived for signup validation
- Used to wrap/unwrap the shared hotel data key
- Encrypted with the hotel data key in a separate display field
- Shown in a copyable dialog
- Reusable until rotated

Rotating a key:

1. Requires an administrator `Session`.
2. Generates a new key and salt.
3. Re-derives and re-wraps the hotel data key.
4. Re-encrypts the display copy.
5. Replaces referral fields in the registry.
6. Returns the plaintext key to `ReferralKeyNotice`.

The old referral key no longer verifies because verifier and salt are replaced. The old display ciphertext is replaced too.

## 7. Encrypted hotel persistence

### Account registry file

The account registry is stored at:

```text
%USERPROFILE%\.am-hotel-management-system\accounts.properties
```

`AccountRepository` loads Java properties and Base64-decodes:

- Password salts
- Password verifiers
- Wrapped-key IVs
- Wrapped-key ciphertext
- Referral salts/verifiers
- Referral wrapped-key fields
- Referral display fields

The account count is limited to 1–10,000. An incomplete referral display pair is rejected.

Account properties are replaced atomically:

1. Create a UUID-named temporary file beside the target.
2. Write properties.
3. Move the temporary file to the target.
4. Try `ATOMIC_MOVE` with replacement.
5. Fall back to a normal replacement if atomic move is unsupported.
6. Delete the temporary file as cleanup.

The account file itself does not contain plaintext passwords or the plaintext referral key.

### Hotel file

The hotel file is stored at:

```text
%USERPROFILE%\.am-hotel-management-system\hotel-state.bin
```

It begins with a versioned binary envelope:

| Field | Size/type |
|---|---|
| Magic | 4-byte integer `0x414D4854` |
| Version | 4-byte integer, currently `1` |
| IV length | 4-byte integer, required to be 12 |
| IV | 12 bytes |
| Ciphertext length | 4-byte integer |
| Ciphertext | AES-GCM ciphertext plus authentication tag |

The complete file is limited to 20 MB.

### Saving

`EncryptedHotelRepository.save(HotelState, dataKey)`:

1. Calls `serialize(state)` using Java object serialization.
2. Calls AES-GCM encryption with the shared 32-byte data key.
3. Zeroes the serialized plaintext after encryption.
4. Writes the magic, version, IV, ciphertext length, and ciphertext.
5. Uses a UUID-named temporary file.
6. Atomically replaces `hotel-state.bin`.

### Loading

`EncryptedHotelRepository.load(dataKey)`:

1. Checks file size, 28 bytes minimum and 20 MB maximum.
2. Reads and validates magic/version.
3. Reads and validates 12-byte IV.
4. Reads ciphertext and verifies it consumes the rest of the file.
5. Calls AES-GCM decryption.
6. Zeroes plaintext after deserialization.
7. Requires the decoded object to be `HotelState`.
8. Validates 100 rooms.
9. Requires room number 1–100 to match the exact list slot.

AES-GCM authentication failure throws a persistence exception saying the integrity check failed.

### Java deserialization allowlist

Loading an object graph is guarded with `ObjectInputFilter`.

Limits:

- Maximum object depth: 50
- Maximum references: 100,000
- Maximum stream bytes: 20 MB

Allowed categories include primitives and arrays of primitives or specific object arrays.

Allowed class names include:

- All `com.amhotel.model.*`
- `java.lang.String`
- `java.lang.Enum`
- `java.util.ArrayList`
- `java.util.EnumMap`
- `java.util.UUID`
- `java.time.Ser`
- `java.time.LocalDate`
- `java.lang.Class`

Everything else is rejected.

This allowlist limits arbitrary gadget deserialization, but it does not make the local file a general-purpose database or protect against a host attacker that also controls the application process and data key.

### Plaintext key handling

The system:

- Derives temporary material arrays
- Holds a private data key in `Session`
- Copies the key for repository calls
- Zeroes copies and temporary arrays after use
- Closes sessions on logout and application close

The private key is not persisted in the account properties file. It is derived/unwrapped only after successful login or generated during first setup.

## 8. Login and setup call chains

### First launch

1. `ApplicationController.showAuthentication()` constructs `AuthenticationView`.
2. `AuthenticationView` calls `AccountService.isConfigured()`.
3. Because no account registry exists, it builds the first-administrator form.
4. The form confirms password/confirm-password match.
5. `AccountService.createFirstAdministrator(...)` creates the account registry and referral key.
6. `finishFirstSetup(...)` creates `HotelState` and saves it with the new session's data key.
7. `ReferralKeyNotice.show(...)` asks the initial administrator to copy/save the key.
8. The controller opens the dashboard.

If hotel initialization fails after account creation, the setup session is closed and an error is shown. The code does not silently recreate or erase existing account/hotel data.

### Existing account sign-in

1. `AuthenticationView` shows sign-in and registration tabs.
2. Sign-in calls `AccountService.login(...)`.
3. On success, `ApplicationController.openSavedHotel(session)` copies the session data key.
4. `EncryptedHotelRepository.load(key)` loads and validates `hotel-state.bin`.
5. On success, `openDashboard(session, state)` constructs `DashboardView`.
6. The controller closes any old session and records `USER_SIGNED_IN`.

On failure, the login session is closed and the controller shows an error. Missing hotel data is not recreated automatically.

### New account registration

1. The registration tab reads username, password, confirmation, referral key, and role.
2. `AccountService.register(...)` validates the key and creates a session.
3. `openSavedHotel(...)` opens the existing encrypted hotel state.
4. The new role determines which dashboard tabs are visible.

## 9. Services

### `AccountService`

Primary methods:

- `isConfigured()` — whether the account file exists
- `rotateReferralKey(Session)` — administrator-only key replacement
- `createFirstAdministrator(...)`
- `rollbackFirstAdministrator(Session)` — removes the sole matching initial admin record after first hotel-state initialization fails
- `register(...)`
- `login(...)`
- `verifyAdministratorCredentials(...)`
- `authenticateAdministrator(...)` — returns an approval capability after successful administrator authentication
- `getCurrentReferralKey(Session)`
- `getAccountSummaries()`
- `validateCredentials(...)`
- `wrapKey(...)`
- `unwrapKey(...)`
- `clear(...)`

It never stores plain-text passwords.

### `HotelService`

Primary methods:

- `checkIn(preferredType, guest, checkInDate)`
- `rollbackCheckIn(stay)` — removes an active check-in from its room and stay history
- `prepareInvoice(roomNumber, checkoutDate, addOns, discount)`
- `finalizeCheckout(...)`
- `finalizeCheckoutWithApproval(...)` — requires a typed administrator approval capability
- `persistOrRollback(persist, rollback)` — invokes rollback if persistence fails
- `rollbackCheckout(...)`
- `estimateInvoice(...)`
- `setRoomInMaintenance(...)`
- `setRateForType(...)`
- `updateDepartment(...)`
- `getFinancialSummary()` — uses the current calendar month
- `getFinancialSummary(YearMonth)` — calculates revenue from invoice checkout dates within that month
- `getVacancyCounts()`

`billedNights(...)` uses `ChronoUnit.DAYS.between`. It always clamps to at least 1, so same-day checkout bills one night.

Check-in rules:

- The guest cannot already have an active stay.
- Matching is case-insensitive for active identification numbers.
- The preferred room type is matched against available rooms.
- The first available room is selected by list order.
- For suites, `"suite"` and `"Luxury Suite"` are normalized by `matchesType`.

Checkout rules:

- Check-out cannot precede check-in.
- Receptionist discounts above 25% require an `AdministratorApproval` capability issued after administrator authentication.
- Administrator discounts are structurally limited to 100% by `Invoice`.
- The preview is compared against the checkout's current nights and room charges.
- Checkout completes the stay, frees the room, and adds the final total to revenue.

Rollback rules:

- Failed check-in persistence calls `rollbackCheckIn`, returning the room to available and removing the active stay from history.
- Restores the stay if it is active and has no active room stay.
- Rechecks that the room is currently empty.
- Reopens the stay and removes its invoice object.
- Reoccupies the room.
- Removes the invoice total from revenue.

`persistOrRollback` rethrows the persistence error after a successful rollback. If rollback also fails, it reports both failures by attaching the rollback failure as suppressed and throws an explicit in-memory-consistency error.

### `GuestDirectoryService`

Implements `Searchable<Stay>`.

- Name search: case-insensitive substring match
- Identification search: case-insensitive exact match after trimming
- Empty queries return an empty list
- The directory includes active and completed stays

### `AddOnService`

Enum values:

| Value | Display | Price |
|---|---|---:|
| `MEALS` | Meal service | Rs. 1,500 |
| `LAUNDRY` | Laundry | Rs. 500 |
| `AIRPORT_TRANSFER` | Airport transfer | Rs. 2,500 |

Methods:

- `getDisplayName()`
- `getPrice()`
- `toInvoiceLine()` creates quantity 1
- `toString()` produces display name and formatted price

### `Session`

See the account-security section. It implements `AutoCloseable`.

### `ThemePreferenceService`

Methods:

- `getTheme(username)`
- `setTheme(username, theme)`

Theme enum values:

- `LIGHT`
- `DARK`

### `DeveloperConsoleService`

It receives callbacks instead of directly controlling UI or local storage.

Constructor dependencies:

- `ConsoleRepository`
- Logged-in username supplier
- Referral-key supplier
- Referral-key existence supplier
- Reset confirmation supplier
- Reset action
- Status supplier
- Application audit callback
- Optional clock for testing

Methods:

- `open()` starts a console audit session.
- `authenticate(char[])` verifies the developer passcode and clears the input.
- `execute(String)` handles `help`, `version`, `clear`, `reset`, `refkey`, `newpword`, and `status`.
- `setNewPasscode(char[])`
- `cancelNewPasscode()`
- `log(command, result)`
- Nested `CommandResult(output, requestsNewPasscode, clearsOutput)`

The default passcode is `Swordfish`; replacements require at least eight characters.

Command behavior:

- `reset`: logs pending, asks for confirmation, logs aborted/proceeded, and runs reset action
- `refkey`: requires a signed-in user before exposing an active key
- `newpword`: asks for a second password-field entry
- `status`: requires a signed-in user before calling the controller status supplier
- `help`: prints the manifest-derived version banner, command descriptions, and login requirements
- `version`: returns the manifest-derived application version
- `clear`: requests that the view clear terminal output
- Unknown command: returns an available-command message

### `PerformanceService`

Primary methods:

- `recordAction(username, action)`
- `getCurrentWeekRows(accounts, now)`
- `getActiveReceptionistsForCurrentWeek(accounts, now)`
- `getRows(accounts, startInclusive, endExclusive)`
- `generateWeeklyReport(...)`
- `processMonthRollover(...)`
- `deleteGeneratedReports()`
- Private `writeReport(...)`
- Private `weekStart(...)`

The action enum has:

- `CHECK_IN`
- `INVOICE_GENERATED`

Activity counts are stored as individual events. A week runs Monday through Sunday. The date range passed internally is start-inclusive/end-exclusive.
`writeReport` adds the shared AM Hotel Groups Markdown header to weekly and monthly reports. The header uses a relative link to a managed companion PNG and includes an ASCII code-block fallback. Future report writers should call the same helper. Reset deletes only the known weekly/monthly report names and the managed logo copy; unrelated files remain untouched.

Month rollover:

1. Loads the last action timestamp.
2. Determines the month containing the last action.
3. Determines the current month.
4. Skips rollover if already current or already reported.
5. Writes the monthly report in Documents.
6. Retains events from the current Monday onward.
7. Saves the retained events, last action timestamp, and last reported month.

The report filename patterns are:

- `AM User Performance - Week of yyyy-MM-dd.md`
- `AM User Activity - yyyy-MM.md`

`deleteGeneratedReports()` removes only matching regular files and leaves unrelated files alone.

### `Searchable<T>`

Generic interface with:

- `searchByName`
- `searchByIdentification`

### `AccountSummary`

Immutable record:

- Serial number
- Username
- Role

Used in performance reports and account serials.

### `RegistrationResult`

Immutable record:

- Session
- Generated referral key

This ensures the initial setup view receives both an active session and the key that must be shown once.

## 10. Repositories and file formats

### `Persistable<T>`

A generic persistence contract:

- `save(T value, byte[] encryptionKey)`
- `T load(byte[] encryptionKey)`

`EncryptedHotelRepository` implements this contract.

### `AccountRepository`

Responsibilities:

- Read/write `accounts.properties`
- Validate account count
- Convert account/user-role fields
- Base64 encode/decode byte fields
- Atomically replace files
- Clean temporary UUID-named files

It returns `null` if no account registry exists.

### `EncryptedHotelRepository`

Responsibilities:

- Serialize `HotelState`
- Protect it with AES-GCM
- Write binary envelope
- Load and decrypt
- Restrict Java deserialization
- Validate state shape
- Atomically replace files

### `PerformanceRepository`

Stores `user-performance.properties`.

Data fields:

- Event count
- One username/action/time per event
- Latest action timestamp
- Last reported month

Events, latest timestamp, and reported month are durable. The repository validates event count in the range 0–1 million.

### `ThemePreferenceRepository`

Stores `theme.<username>=LIGHT|DARK` in `user-preferences.properties`.

Missing or unknown username defaults to light.

### `ApplicationLogRepository`

Creates one timestamped unlimited application log per launch in:

```text
%USERPROFILE%\.am-hotel-management-system\logs
```

Filename format:

```text
AMHM Application Log - yyyy-MM-dd_HH-mm-ss-nanoseconds.txt
```

The repository increments the timestamp by one nanosecond if the exact same filename exists.

Entry format:

```text
[yyyy-MM-dd HH:mm:ss] user=<username or -> | action=<action> | details=<details>
```

Control characters are sanitized. Application logs have no 100-entry rollover.

### `ConsoleRepository`

Stores developer console state separately at:

```text
%USERPROFILE%\.am-hotel-management-system-console
```

Files:

- `developer-password.properties`
- `AMHM Console Log - [N].txt`

Before replacement, the default passcode is exactly `Swordfish` and is not stored in a file.

After replacement, `password.salt` and `password.verifier` are stored in properties. The verifier is PBKDF2-derived and Base64 encoded.

Console audit logs:

- Roll over after 100 lines
- Never contain the developer passcode
- Truncate command/result text to 80 characters
- Sanitize control characters
- Include command, result, and username

### `CryptoSupport`

Methods:

- `newSalt()`
- `newDataKey()`
- `deriveMaterial(char[], salt)`
- `firstHalf(...)`
- `secondHalf(...)`
- `encrypt(key, plaintext)`
- `decrypt(key, iv, ciphertext)`
- `matches(expected, actual)`
- `randomReferralKey()`

Nested record:

- `EncryptedValue(iv, cipherText)`

Key and byte cleanup is performed by the callers that own temporary arrays.

## 11. Controller and application coordination

### `ApplicationController`

Fields include:

- JavaFX `Stage`
- `AccountService`
- `EncryptedHotelRepository`
- Data directory path
- `PerformanceService`
- `DeveloperConsoleService`
- `ApplicationLogRepository`
- `ThemePreferenceService`
- Current `Session`
- Current `HotelState`
- Latest referral key
- Rollover-checked flag

Constructor behavior:

- Sets data directory under `%USERPROFILE%\.am-hotel-management-system`
- Sets console directory under `%USERPROFILE%\.am-hotel-management-system-console`
- Begins the application action log
- Configures the stage title and minimum size
- Builds developer console callbacks

Key methods:

- `showAuthentication()` — replaces scene and checks monthly rollover once
- `finishFirstSetup(...)`
- `openSavedHotel(...)`
- `openDashboard(...)`
- `recordAudit(...)`
- `developerStatus(...)`
- `rotateReferralKey()`
- `recordActivity(...)`
- `currentReferralKey()`
- `display(...)`
- `isDeveloperConsoleShortcut(...)`
- `confirmReset()`
- `resetLocalData()`
- `showMonthlyReportNotice(...)`
- `saveHotel()`
- `logOut()`
- `showError(...)`
- `close()`

`display(...)` wraps every screen in a `StackPane`, overlays `DeveloperConsoleView`, listens for typed/physical tilde keys, and handles Escape.
It clamps the initial window dimensions to the primary screen's available visual bounds.

`saveHotel()` copies the session key and clears the copy after repository save/load.

`logOut()` saves first and only logs out after a successful save and log append. A save failure leaves the user signed in.

`resetLocalData()`:

1. Deletes generated performance/report files.
2. Deletes UUID temporary files for the four state records.
3. Deletes accounts, hotel state, performance, and preference records.
4. Closes the session.
5. Clears controller state.
6. Returns to authentication.

It intentionally does not delete application logs, console logs, or the developer passcode file.

### `HotelApplication`

- `start(Stage)` creates and displays the controller's authentication scene.
- `stop()` closes the controller and session.

### `Main`

The plain Java entry point calls JavaFX `Application.launch`.

## 12. Authentication view

`AuthenticationView` extends `BorderPane`. Its shared centered header displays the bundled AM Hotel Groups logo above the application title and subtitle; the same branding is shown for sign-in, registration, and initial setup.

Constructor behavior:

- Adds application title and subtitle
- Checks account configuration
- Shows setup or account tabs

Forms:

- First administrator
- Sign-in
- Registration

Sign-in and registration convert password fields to `char[]` and try to clear characters after failures. Successful account methods receive and clear the password themselves.

Role cell rendering displays:

- `Administrator`
- `Receptionist`

The registration screen warns that the referral key allows creation of either role.

## 13. Dashboard view

`DashboardView` is the largest UI class and coordinates nearly every hotel workflow.

Constructor dependencies:

- Hotel state
- Session
- Save callback
- Logout callback
- Referral-key rotation callback
- Performance activity callback
- Performance service
- Account-summary supplier
- Administrator authentication callback returning an approval capability
- Audit callback
- Theme preference service

It creates:

- `HotelService`
- `GuestDirectoryService`
- Header
- Tabs
- Room matrix
- Guest table
- Finance summary

Tab visibility:

- Everyone: Front Desk, Room Matrix, Guest Directory, Preferences
- Administrator only: Staff, Finance & Rates, User Performance

### Front Desk tab

Check-in:

1. Reads room type, date, guest name, contact, and ID/passport.
2. Calls `HotelService.checkIn`.
3. Saves the hotel.
4. Updates the invoice/desk text.
5. Clears guest fields.
6. Records check-in activity/audit.
7. Refreshes room, guest, and performance UI.

Checkout:

1. Reads room number and date.
2. Opens the invoice dialog.
3. Loads selected add-ons.
4. Allows custom expense lines.
5. Allows discount entry.
6. Refreshes a preview.
7. Requires administrator approval for receptionist discounts above 25%.
8. Finalizes checkout and saves.
9. Rolls checkout back in memory if saving fails.
10. Records the invoice and audit.
11. Refreshes UI.
12. Shows finalized invoice/print dialog.

### Invoice preview and formatting

The pre-checkout preview remains explicitly labeled as a preview and contains:

- A clearly labeled checkout preview without finalized-only user/time/approval metadata
- Guest name and ID
- Room number and type
- Number of nights and dates
- Room charges
- Add-on/custom line charges
- Subtotal
- Optional discount
- Total due

After the hotel state is saved successfully, `InvoiceFormatter` creates the finalized document with:

- AM Hotel Groups branding and an invoice reference derived from the stay UUID
- Guest, room type, check-in/check-out dates, and billed nights
- Itemized room and add-on charges, subtotal, discount percentage/amount, and total due
- The signed-in username and generation time in local time
- The verified approving administrator's username when a receptionist discount above 25% required approval; otherwise an explicit not-required status

The finalized dialog and first printed page display the PNG logo. The ASCII brand mark is used if the image resource cannot be loaded. Generation metadata is captured only after checkout persistence succeeds, so a failed save does not yield a finalized document.

Printing uses `PrinterJob`, the printer dialog, page-layout dimensions, a 10-point monospaced text node, a logo header on page one, reserved first-page space, and the `wrapInvoiceLines` function.

If no printer exists, printing throws a visible `IllegalStateException`.

### Room Matrix tab

Room buttons are laid out:

- Standard rooms 1–50
- Deluxe rooms 51–80
- Luxury suites 81–100

Status colors:

- Green: available
- Red: occupied
- Yellow: maintenance

The tooltip displays:

- Room number
- Tier
- Status
- Nightly rate
- Guest name if occupied

Receptionists can inspect rooms but cannot change status.

Administrators can:

- Mark available rooms as maintenance
- Restore maintenance rooms to available
- Not change occupied rooms

The summary reports vacancy by tier, total vacancy, occupied count, and maintenance count.

### Guest Directory tab

Supports:

- Partial, case-insensitive name
- Exact, case-insensitive ID/passport

The table shows guest, room, ID, contact, arrival, departure/active state, and invoice total.

### Preferences tab

Stores a theme per username. Default without saved preference is light.

Applying a dark theme:

- Saves preference
- Adds `theme-dark`
- Refreshes room matrix colors
- Records an audit event

### Staff tab

Administrators see all departments with:

- Active headcount
- Monthly salary
- Monthly payroll

Update:

1. Parses all values.
2. Rejects negative counts.
3. Updates `StaffDepartment`.
4. Saves hotel.
5. Refreshes P&L.
6. Records audit.

### Finance & Rates tab

Administrators can:

- Update fixed expenses
- Update utility expenses
- Update tier nightly prices
- Rotate referral key
- Estimate interim invoices
- View P&L

P&L:

- Gross revenue
- Department payroll
- Total payroll
- Fixed expenses
- Utilities
- Total expenses
- Net income or deficit

The interim estimate requires an occupied room and at least one night. It accepts selected add-ons and reports room charges, add-ons, and total.

### User Performance tab

Administrators see:

- Serial number
- Username
- Role
- Check-ins in current Monday–Sunday week
- Completed invoices in that week
- Receptionists with at least one action

Export creates a weekly Markdown report and shows its path.

### Dashboard helper methods

Important private/static helpers include:

- `addOnChoices()` and `selectedAddOns(...)`
- `configureGuestTable()`
- `runGuestSearch()`
- `refreshGuestTable(...)`
- `refreshRoomMatrix()`
- `roomTierHeading(...)`
- `tierRate(...)`
- `handleRoomSelection(...)`
- `refreshFinance()`
- `updateRateField()`
- `formatInvoice(...)`
- `roomColor(...)`
- `card(...)`
- `formGrid(...)`
- `tab(...)`
- `primaryButton(...)`
- `parseInt(...)`
- `parseMoney(...)`
- `formatMoney(...)`
- `information(...)`
- `perform(...)`

`perform(...)` converts runtime failures into an error alert and prevents handlers from propagating uncaught UI exceptions.

## 14. Developer console

`DeveloperConsoleView` extends `StackPane` and is overlaid onto every scene.

The console:

- Is hidden and unmanaged until opened
- Opens with `~`
- Closes with Escape or Close
- Requires authentication before command execution
- Stores no passcode in command text

Opening:

1. Resets authentication state.
2. Calls `DeveloperConsoleService.open()`.
3. Requests the first password field.

Authentication:

1. Reads password field text into a char array.
2. Clears the field.
3. Calls `DeveloperConsoleService.authenticate(...)`.
4. Service clears its char array in `finally`.

Command submission supports a normal text field and a passcode password field for `newpword`.

Closing during a passcode change calls `cancelNewPasscode()`.

The view sanitizes exception messages and appends them to the terminal text.

## 15. Referral-key dialog

`ReferralKeyNotice` is a static utility.

It opens an information alert containing:

- Read-only referral-key text field
- Copy button
- Copy status label

The clipboard operation is system clipboard access. It does not read or decrypt a key itself.

## 16. Exception types

### `AccountException`

Runtime exception for:

- Invalid username/password
- Missing or invalid registry/referral key
- Role restrictions
- Cryptographic password-processing failures

It supports both message-only and cause constructors.

### `PersistenceException`

Runtime exception for:

- Properties and binary file read/write failures
- Invalid save/load structure
- Encryption/decryption failures
- Atomic replacement/cleanup failures
- Reports, logs, and preferences failures

It supports message-only and cause constructors.

The controller uses these exceptions to show user-visible alerts instead of silently resetting data.

## 17. Logging and audit trails

### Application action log

Application logs are unlimited and one file per launch.

Typical actions include:

- `APPLICATION_STARTED`
- `APPLICATION_CLOSED`
- `USER_SIGNED_IN`
- `USER_SIGNED_OUT`
- `CHECK_IN`
- `CHECKOUT_FINALIZED`
- `STAFF_METRICS_UPDATED`
- `OPERATING_COSTS_UPDATED`
- `ROOM_RATE_UPDATED`
- `REFERRAL_KEY_ROTATED`
- `ROOM_STATUS_UPDATED`
- `THEME_UPDATED`
- `DEVELOPER_CONSOLE`

Reset preserves application logs.

### Developer console audit

Console logs use a separate directory and 100-line rollover.

The audit includes authentication, command, and result. It does not include passwords or passcodes.

Reset preserves console logs and the developer passcode.

### Performance activity

Performance repository records only:

- Username
- `CHECK_IN` or `INVOICE_GENERATED`
- Local timestamp

It does not store guest names or financial details.

## 18. Reset behavior

Reset is available from the developer console and requires confirmation.

It deletes:

- `accounts.properties`
- `hotel-state.bin`
- `user-performance.properties`
- `user-preferences.properties`
- UUID temporary variants of those files
- Generated weekly/monthly application Markdown reports

It does not delete:

- Application logs
- Console logs
- Developer passcode file
- Unrelated Documents files
- Unrelated report-like names that do not match exact regexes

After reset:

- The active session closes
- The local hotel reference becomes `null`
- Latest referral key becomes `null`
- The authentication screen returns
- The next launch requires first-administrator setup

## 19. Month-end reporting

On authentication screen display, `ApplicationController` runs performance month rollover once.

`PerformanceService.processMonthRollover`:

- Uses last recorded action, not the current active login
- Writes the previous active month only if it is before the current month
- Writes a Markdown report to `Documents\AM Reports`
- Records `lastReportedMonth`
- Prevents duplicate reporting
- Retains events on or after the Monday of the current week
- Leaves older events out of subsequent state

The report includes the AM Hotel Groups logo, an accessible ASCII fallback, serial, username, role, check-ins, invoices, period, and generation timestamp. The PNG is copied to the report directory so Markdown viewers can resolve its relative image link.

## 20. Tests

### `ApplicationControllerTest`

Verifies that developer console shortcuts recognize:

- Typed `~`
- Shifted backquote
- `DEAD_TILDE`

It rejects an unshifted plain backquote.

### `HotelServiceTest`

Tests:

- Same-day checkout
- Custom invoice lines and receptionist approval requirement
- 100% administrator discount
- Checkout rollback
- Administrator approval capability provenance
- Check-in rollback after failed persistence
- Current-month P&L revenue by checkout date
- Occupied/maintenance room rules
- Guest directory partial-name and exact-ID search

### `InvoiceFormatterTest`

- Uses fixed checkout and generation timestamps to verify stable invoice metadata.
- Verifies the stay UUID reference, active username, guest/room/stay details, itemized charges, subtotal, discount, and total due.
- Verifies high receptionist discounts require an approval capability and display the authenticated administrator's username.
- Verifies ordinary checkout explicitly says additional approval was not required.

### `LocalStorageTest`

Tests a complete persistence/account cycle:

- First administrator setup
- Referral-key display security
- Referral display survives adding another account
- Failed initial hotel setup can remove its sole initial administrator and be retried
- Invalid account count is reported as a persistence failure
- Hotel state save
- Second account registration
- Second login
- Shared data-key decryption
- Receptionist role restrictions
- Wrong-password/invalid-key behavior
- Referral-key rotation
- AES-GCM tamper detection

### `DeveloperConsoleServiceTest`

Tests:

- Reset confirmation and abort auditing
- Ref-key and unknown commands
- Developer passcode replacement
- Passcode not leaking into audit logs
- Status command and application-audit callback

### `PerformanceServiceTest`

Tests:

- Monday-based weekly boundaries
- Check-in/invoice count separation
- Monthly rollover
- Duplicate rollover prevention
- Active receptionist filtering
- Generated report cleanup that preserves unrelated reports

### `ConsoleRepositoryTest`

Tests:

- Default case-sensitive `Swordfish`
- PBKDF2 replacement passcode
- Plain replacement passcode absence from properties
- Console audit rollover at 100 entries

### `ApplicationLogRepositoryTest`

Tests:

- Timestamped session file
- Unlimited 105-entry session log
- Distinct file creation for two launches at the same fixed instant

### `ThemePreferenceRepositoryTest`

Tests:

- Saving dark per user
- Defaulting another user to light

## 21. Complete file-by-file source index

### Entry and application lifecycle

| File | Main responsibility | Important methods/types |
|---|---|---|
| `Main.java` | Plain Java launcher | `main(args)` |
| `HotelApplication.java` | JavaFX lifecycle | `start(stage)`, `stop()` |
| `ApplicationController.java` | Top-level scene and repository coordination | Setup/login/load/save/logout/reset/console shortcuts/audit/report rollover |

### Exceptions

| File | Main responsibility |
|---|---|
| `AccountException.java` | Signup/login/role/credential runtime errors |
| `PersistenceException.java` | Local file/encryption/report/log runtime errors |

### Model files

| File | Main responsibility | Important API |
|---|---|---|
| `Person.java` | Shared guest identity base class | Name and identification validation/getters |
| `Guest.java` | Guest domain object | Contact getter |
| `Department.java` | Department definitions | Display/default count/default salary |
| `StaffDepartment.java` | Mutable roster metrics | Headcount, salary, payroll |
| `Room.java` | Shared room behavior | Status, nightly rate, check-in/out, maintenance |
| `StandardRoom.java` | Standard room type | `getRoomType()` |
| `DeluxeRoom.java` | Deluxe room type | `getRoomType()` |
| `SuiteRoom.java` | Luxury suite room type | `getRoomType()` |
| `RoomStatus.java` | Room state enum | Available/occupied/maintenance |
| `HotelState.java` | Complete serializable hotel snapshot | Rooms, stays, departments, revenue, expenses |
| `Stay.java` | Guest visit lifecycle | Complete/reopen/getters |
| `InvoiceLine.java` | One bill line | Quantity, unit price, line total |
| `Billable.java` | Final amount contract | `getTotal()` |
| `Invoice.java` | Billed/estimated invoice | Nights, room charges, add-ons, discount, total |
| `FinancialSummary.java` | P&L snapshot | Revenue, payroll, expenses, income |
| `UserRole.java` | Account role enum | Administrator/receptionist |

### Service files

| File | Main responsibility | Important API |
|---|---|---|
| `Session.java` | Temporary signed-in key | Getters, copy key, close |
| `AccountSummary.java` | Report account metadata | Serial, username, role |
| `RegistrationResult.java` | Initial setup result | Session and referral key |
| `Searchable.java` | Guest search contract | Name/ID methods |
| `AccountService.java` | Account and key management | Setup/register/login/referral/admin verification |
| `HotelService.java` | Hotel booking/billing/finance | Check-in/out, maintenance, rates, P&L |
| `GuestDirectoryService.java` | Search stay history | Name substring, exact ID |
| `AddOnService.java` | Fixed add-on catalog | Display name, price, invoice line |
| `DeveloperConsoleService.java` | Console command policy | Authenticate, execute, passcode, logging |
| `PerformanceService.java` | Activity and Markdown reports | Weekly rows, rollover, report cleanup |
| `ReportBranding.java` | Markdown logo and text fallback | Copy bundled logo, render accessible brand header |
| `ThemePreferenceService.java` | Per-user theme API | Get/set theme |

### Shared branding utilities

| File | Main responsibility | Important API |
|---|---|---|
| `BrandingAssets.java` | Shared logo resource metadata | Resource URL, ASCII header, report image filename |

### Repository files

| File | Main responsibility | Important API |
|---|---|---|
| `Persistable.java` | Key-protected persistence contract | Save/load |
| `AccountRecord.java` | One account's secret metadata | Clone-preserving getters |
| `AccountRegistry.java` | Account list/referral metadata | Find, append, rotate |
| `AccountRepository.java` | Properties account storage | Load/save/encode/decode/atomic replacement |
| `CryptoSupport.java` | Cryptographic primitives | Salt/key derivation/AES-GCM/comparison |
| `EncryptedHotelRepository.java` | Encrypted Java object storage | Envelope, allowlist, validation |
| `PerformanceRepository.java` | Activity properties storage | Event/data records, load/save |
| `ThemePreferenceRepository.java` | Theme properties storage | Load/save, light default |
| `ApplicationLogRepository.java` | Timestamped unlimited logs | Begin session, append action |
| `ConsoleRepository.java` | Developer passcode and rolling logs | Verify/set passcode, append incidents |

### View files

| File | Main responsibility | Important API |
|---|---|---|
| `AuthenticationView.java` | Setup/login/register UI | Three form builders |
| `BrandLogo.java` | JavaFX logo/fallback component | Accessible cropped image or ASCII label |
| `DashboardView.java` | Main role-aware hotel UI | Front desk, invoice, matrix, directory, staff, finance, performance |
| `InvoiceFormatter.java` | Finalized invoice text | Deterministic invoice document with checkout metadata |
| `DeveloperConsoleView.java` | In-window terminal | Open/close/submit/authenticate |
| `ReferralKeyNotice.java` | Referral-key copy dialog | Static `show(...)` |

### Resource and build files

| File | Responsibility |
|---|---|
| `src/main/resources/com/amhotel/view/dashboard.css` | Light/dark dashboard CSS |
| `src/main/resources/com/amhotel/view/brand/AM.png` | Bundled AM Hotel Groups logo used by authentication, invoices, and generated reports |
| `src/main/resources/version-info.properties` | Canonical application version manifest |
| `ApplicationVersion.java` | Shared reader for the canonical version manifest |
| `pom.xml` | Maven dependencies/plugins/compiler/JDK/JavaFX configuration |
| `README.md` | Short project usage and workflow overview |
| `mvnw` | Unix-style Maven wrapper |
| `mvnw.cmd` | Windows Maven wrapper |
| `.mvn/wrapper/maven-wrapper.properties` | Wrapper version/distribution |
| `.gitignore` | Ignores `.vscode` |
| `.vscode/settings.json` | Interactive Java build configuration updates |

## 22. Test file index

| Test file | Scenarios covered |
|---|---|
| `ApplicationControllerTest.java` | Developer console tilde/physical-key recognition |
| `HotelServiceTest.java` | Checkout, discounts, rollback, room restrictions, guest search |
| `InvoiceFormatterTest.java` | Final invoice metadata, amounts, and verified approval presentation |
| `LocalStorageTest.java` | Account persistence, encryption, login, referral key, tamper detection |
| `DeveloperConsoleServiceTest.java` | Reset, refkey/status login gates, help/version/clear, passcode change, audit |
| `ApplicationVersionTest.java` | Manifest/Maven project-version synchronization |
| `PerformanceServiceTest.java` | Weekly counts, monthly rollover, report logo/fallback, report cleanup |
| `ConsoleRepositoryTest.java` | Default/replacement passcode and 100-line rollover |
| `ApplicationLogRepositoryTest.java` | Timestamped unlimited launch logs |
| `ThemePreferenceRepositoryTest.java` | Per-user themes and light default |

## 23. Complete method-level implementation appendix

This section expands the file index into a method-by-method explanation. It includes the exact purpose, inputs, state changes, exceptions, Java standard-library classes, and JavaFX classes used.

### 23.1 Entry and application-lifecycle files

#### `Main.java`

**Package and type**

`Main` is a final class in `com.amhotel`. Its constructor is private, so the class is a launcher rather than an instantiated domain object.

**Imported API**

- `javafx.application.Application`: static `Application.launch(...)` entry used to start a JavaFX application.
- `HotelApplication`: the concrete JavaFX `Application` subclass launched at runtime.

**Method: `private Main()`**

- This prevents accidental construction because all behavior is static.
- It is legal even when no objects of `Main` are intended.

**Method: `public static void main(String[] args)`**

- Receives JVM arguments.
- Calls `Application.launch(HotelApplication.class, args)`.
- JavaFX locates the launcher class, creates `HotelApplication`, calls `init()` if present, and calls `start(Stage)`.
- Keeping `HotelApplication` as the JavaFX subclass avoids the JDK/JavaFX special module entry-point check that can occur with a JavaFX `Application` used directly in some launch environments.

#### `HotelApplication.java`

**Package and type**

`HotelApplication` is a final JavaFX `Application` implementation.

**State**

- `private ApplicationController controller;`

**Method: `public void start(Stage stage)`**

- JavaFX calls this after JavaFX runtime initialization.
- Creates `ApplicationController` with the primary stage.
- Calls `controller.showAuthentication()`, which creates and installs the first scene.
- The stage is therefore owned by the controller for all later scene replacements.

**Method: `public void stop()`**

- JavaFX calls this when the application shuts down.
- Calls `ApplicationController.close()` if a controller exists.
- `close()` writes an application-close audit record and closes the current `Session`.

#### `ApplicationController.java`

**Fields and constructor dependencies**

The final controller owns the primary `Stage`, account service, hotel repository, performance service, developer-console service, application log, theme service, current session, current hotel state, latest referral key, and rollover flag.

The constructor:

- Resolves `System.getProperty("user.home")`.
- Creates `.am-hotel-management-system` below the home directory.
- Creates an `accounts.properties` account repository.
- Creates `hotel-state.bin` hotel repository.
- Begins an application log under `.am-hotel-management-system/logs`.
- Creates a theme repository under `user-preferences.properties`.
- Creates a performance repository under `user-performance.properties`.
- Sets report output below `Documents/AM Reports`.
- Creates a separate `.am-hotel-management-system-console` directory for console data.
- Configures callbacks that allow `DeveloperConsoleService` to access signed-in state without depending on JavaFX.
- Sets the window title, resizability, and minimum dimensions based on available screen bounds.

**Method: `showAuthentication()`**

- Constructs `AuthenticationView` with account login/setup and confirmed-quit callbacks.
- Calls `display(view, 1050, 760)`.
- Runs monthly performance rollover only once with `rolloverChecked`.
- On rollover success, optionally opens an information alert for the generated month.
- On failure, calls `showError(...)` and explicitly says activity counters were not reset.

**Method: `finishFirstSetup(RegistrationResult result)`**

- Creates a new `HotelState`.
- Copies the setup session's data key.
- Saves the initial hotel state through `EncryptedHotelRepository`.
- Clears the copied key in `finally`.
- If saving fails, asks `AccountService.rollbackFirstAdministrator(...)` to remove the newly created sole admin registry, closes the setup session, and explains whether setup can be retried or manual repair is required.
- Saves the plaintext referral key in `latestReferralKey`.
- Shows `ReferralKeyNotice`.
- Calls `openDashboard(...)` to enter the application.
- If dashboard construction fails, closes the session and shows an error.

**Method: `openSavedHotel(Session authenticatedSession)`**

- Copies the session data key.
- Rejects a missing hotel file with `PersistenceException` rather than recreating it.
- Calls `hotelRepository.load(key)`.
- Opens the dashboard with loaded state.
- On failure, closes the session and displays the message.
- Clears the copied key in `finally`.

**Method: `openDashboard(Session activeSession, HotelState state)`**

- Constructs `DashboardView` with all callbacks and services.
- Appends `USER_SIGNED_IN` to the application log.
- Closes an old session if one exists.
- Assigns `session` and `hotel`.
- Calls `display(view, 1200, 820)`.

**Method: `recordAudit(String, String)`**

- Appends an application action to the active launch log.
- Uses `-`-style null handling inside the repository if no session is active.

**Method: `developerStatus()`**

- Produces identity text for the signed-in username/role or “No user signed in.”
- Counts available, occupied, and maintenance rooms with Java streams.
- Includes the active application log path.

**Method: `rotateReferralKey()`**

- Delegates to `AccountService.rotateReferralKey(session)`.
- Stores the returned key in `latestReferralKey`.

**Method: `recordActivity(Action)`**

- Delegates to `PerformanceService.recordAction(session.getUsername(), action)`.

**Method: `currentReferralKey()`**

- Uses `latestReferralKey` if captured in this session.
- Otherwise calls `AccountService.getCurrentReferralKey(session)`.

**Method: `display(Node content, double width, double height)`**

- Creates a `StackPane` root.
- Adds the normal screen content.
- Creates `DeveloperConsoleView` and adds it above the normal content.
- Aligns the console to top center.
- Creates a `Scene` with the requested dimensions.
- Adds a `KEY_TYPED` event filter for tilde.
- Adds a `KEY_PRESSED` event filter for Escape and tilde.
- Installs the scene on the stage and shows/centers it.
- Uses `Platform.runLater(stage::centerOnScreen)` for a second centering pass.

**Static: `isDeveloperConsoleShortcut(KeyEvent)`**

- Recognizes the character or text `~`.
- Recognizes `KeyCode.DEAD_TILDE`.
- Recognizes shifted `BACK_QUOTE`.
- Rejects an unshifted plain grave/backquote.
- This supports keyboards and JavaFX event variants.

**Method: `confirmReset()`**

- Creates a confirmation `Alert`.
- Creates explicit Yes/No `ButtonType` values.
- Calls `showAndWait()` and uses `Optional.filter` to map Yes to true.

**Method: `resetLocalData()`**

- Builds a list of primary state filenames.
- Uses `DirectoryStream<Path>` to find and delete UUID temporary variants.
- Deletes accounts, hotel state, performance, and preference files.
- Calls `PerformanceService.deleteGeneratedReports()`.
- Closes the session and nulls controller state.
- Calls `showAuthentication()`.
- Leaves logs and developer passcode storage intact.

**Method: `showMonthlyReportNotice(YearMonth)`**

- Uses a JavaFX `Alert(AlertType.INFORMATION)`.
- Displays the report month and generated Documents location.
- Explains counters were reset.

**Method: `saveHotel()`**

- Copies the session data key.
- Calls `hotelRepository.save(hotel, key)`.
- Clears the copy in `finally`.

**Method: `logOut()`**

- Saves first.
- Appends `USER_SIGNED_OUT`.
- If either operation throws, shows an error and remains signed in.
- Closes and nulls the session after success.
- Nulls hotel state and displays authentication.

**Method: `showError(String, Throwable)`**

- Creates an error `Alert`.
- Uses the exception message if present; otherwise uses the exception class name.

**Method: `close()`**

- Records `APPLICATION_CLOSED` with the username or null.
- Always closes the session in a `finally`.

### 23.2 Exception files

#### `AccountException.java`

- Extends `RuntimeException`, avoiding checked exception declarations for UI and service callers.
- Constructor only with message.
- Constructor with message and cause.
- Used for credential, account-registry, account-role, and crypto/key-processing failures.
- Serialized with `serialVersionUID = 1L`.

#### `PersistenceException.java`

- Extends `RuntimeException`.
- Constructor only with message.
- Constructor with message and cause.
- Used for file I/O, malformed account/hotel data, encryption/decryption, and report/log failures.
- Serialized with `serialVersionUID = 1L`.

### 23.3 Model files

#### `Person.java`

- Abstract `Serializable` class.
- Fields are final; after construction they cannot be reassigned.
- `requireText(...)` rejects null or whitespace-only values and trims valid values.
- `getFullName()` and `getIdentificationNumber()` expose immutable stored strings.

#### `Guest.java`

- Final class extends `Person`; `serialVersionUID = 1L`.
- Constructor calls `super(fullName, identificationNumber)`.
- Rejects blank contact number.
- Trims contact number.
- `getContactNumber()` returns the saved value.

#### `Department.java`

- Enum values are grouped with display text and initial payroll values.
- Enum constructor receives display name, headcount, and salary.
- Getters expose each value.
- It is used as an `EnumMap` key in `HotelState` and `FinancialSummary`.

#### `StaffDepartment.java`

- `setHeadcount(int)` rejects negative counts.
- `setMonthlySalary(double)` rejects negative/non-finite salary.
- `getMonthlyPayroll()` performs integer count times double salary and does not round.
- `Department` and values are serialized with the hotel state.

#### `RoomStatus.java`

- A plain enum used in switches and stream filters.
- It serializes cleanly in Java object serialization.

#### `Room.java`

- Abstract serializable base class.
- Constructor validates room number and nightly rate.
- `setNightlyRate` uses `Double.isFinite`.
- `checkIn(Stay)` checks status and stay.roomNumber before assigning.
- `checkOut()` clears both current stay and status in sequence.
- `markForMaintenance()` rejects occupied rooms.
- `markAvailable()` rejects occupied rooms.
- Subclasses only override `getRoomType()`.

#### `StandardRoom.java`

- Final subclass of `Room`.
- Constructor delegates room number/rate to `super`.
- `getRoomType()` returns exact string `Standard`.
- `serialVersionUID = 1L`.

#### `DeluxeRoom.java`

- Final subclass of `Room`.
- Constructor delegates room number/rate.
- `getRoomType()` returns `Deluxe`.

#### `SuiteRoom.java`

- Final subclass of `Room`.
- Constructor delegates room number/rate.
- `getRoomType()` returns `Luxury Suite`.
- It is matched by the hotel service both as `"Luxury Suite"` and `"suite"` for user convenience.

#### `HotelState.java`

- Implements `Serializable`.
- Private arrays/maps are final but room objects remain mutable.
- Constructor creates 100 rooms and five staff departments.
- `getRooms()` wraps `rooms` with `Collections.unmodifiableList`.
- `getRoom(int)` converts a 1-based human room number to a zero-based list index.
- `addStay` appends while room/current stay is managed separately.
- `addRevenue` rejects negative, non-finite, or overflowed updated totals.
- `removeRevenue` requires amount within current revenue.
- Expense setters reject negative/non-finite values.
- No method directly recomputes revenue or expenses from stays; those totals are updated explicitly by service/UI operations.

#### `Stay.java`

- `reference` is initialized with `UUID.randomUUID()` for every instance.
- `complete` requires active, non-null future-or-same-date, and invoice.
- `reopenAfterFailedSave` also requires that invoice field identity equals the provided invoice object (`invoice != expectedInvoice` test).
- This object identity check protects a rollback from reopening a different invoice.

#### `InvoiceLine.java`

- Quantity is stored with unit price instead of a separate total field.
- `getLineTotal()` calculates on demand as `quantity * unitPrice`.
- Multiplication may overflow infinity without a separate check, although unit price validation and invoice subtotal validation catch non-finite results at invoice construction.

#### `Billable.java`

- A functional-style contract with one abstract `getTotal()`.
- Makes the final amount available to callers without exposing invoice internals.

#### `Invoice.java`

- Serializes all final values.
- Constructor copies add-ons into `ArrayList`.
- Subtotal is stored once but `getSubtotal()` can recompute if it was serialized/equal to zero.
- The recomputation fallback may be relevant to legacy serialized zeros but is no substitute for constructor validation.
- Discount uses `BigDecimal.valueOf(subtotal)`; this avoids a `double`-based decimal display in rounding.
- `movePointLeft(2)` converts percentage points to fraction.
- `setScale(2, RoundingMode.HALF_UP)` rounds to two decimal places.
- `Math.min(subtotal, roundedDiscount)` prevents an oversized rounded amount.
- `getAddOns()` returns an unmodifiable wrapper.

#### `FinancialSummary.java`

- Constructor copies an `EnumMap` from the supplied payroll map.
- Payroll sum is calculated with `mapToDouble`.
- Fixed and utility totals are held in final fields.
- `getNetIncome()` is precomputed as revenue minus total expenses.

#### `UserRole.java`

- Used in account storage, session state, UI tab building, performance role labels, and checkout authorization.

### 23.4 Service files

#### `Session.java`

- A final `AutoCloseable` object.
- Constructor is package-private, so `Session` should normally be created by `AccountService`.
- Constructor clones the supplied key, preventing callers from owning the same array instance.
- `getUsername()` and `getRole()` expose immutable identity fields.
- `copyDataKey()` returns a clone.
- `close()` fills the private key array with zero bytes using `Arrays.fill`.
- A session does not become logically unusable after close; callers are trusted not to use it. The security benefit is that the key bytes in the session array are zeroed.

#### `AccountSummary.java`

- Java `record` with serial number, username, and role.
- Records generate `equals`, `hashCode`, `toString`, and component accessors.
- It is presentation/reporting metadata only and contains no password or key fields.

#### `RegistrationResult.java`

- Java `record` wrapping a first setup `Session` and referral key.
- Ensures setup logic returns the active session and key together.
- It does not close or clear the key; controller/UI responsibilities handle that.

#### `Searchable<T>.java`

- Generic interface in `com.amhotel.service`.
- `searchByName(String)` and `searchByIdentification(String)` accept partial/exact queries.
- Implemented by `GuestDirectoryService`.

#### `AccountService.java`

**Important fields and constructor**

- One `AccountRepository` dependency.
- Constructor stores the repository but performs no file read.

**`isConfigured()`**

- Delegates to `repository.exists()`.
- Used to choose first setup or sign-in/register UI.

**`rotateReferralKey(Session administrator)`**

- Rejects null/non-administrator sessions.
- Reloads the registry.
- Generates 24-character key and 16-byte salt.
- Converts referral key to `char[]` and UTF-8 bytes.
- Copies the administrator's 32-byte data key.
- Derives referral material with 310,000 PBKDF2 iterations.
- Wraps the data key using the second half.
- Encrypts the plaintext referral display bytes using the data key.
- Replaces referral fields in `AccountRegistry`.
- Clears characters, material, data key, and display bytes in `finally`.

**`createFirstAdministrator(String, char[])`**

- Validates credentials and existing registry.
- Clears the password if setup has already happened.
- Generates referral key/salt/data key.
- Derives referral and password material.
- Creates encrypted referral display and password-wrapped key.
- Saves a registry containing the administrator record.
- Returns `RegistrationResult` with a session and plaintext key.
- Clears every temporary byte/char array in `finally`.

**`rollbackFirstAdministrator(Session)`**

- Only accepts an administrator setup session and a registry containing exactly one administrator with the same username.
- Deletes the account registry only after those checks pass, preventing cleanup from removing a registry that has since changed or gained another account.
- Used when first hotel-state initialization fails, so the user can retry setup without leaving a registered-but-unusable initial account.

**`register(...)`**

- Validates username, password, and role.
- Reloads registry and rejects duplicate usernames with `findAccount`.
- Converts key to chars and derives verifier material.
- Compares with `CryptoSupport.matches`.
- Unwraps the shared data key using referral material.
- Creates a second wrapping key from the account password.
- Saves `AccountRecord`.
- Returns a session for the new role.
- Clears referral, password, and data-key arrays.

**`login(...)`**

- Rejects missing inputs.
- Clears password characters if input validation fails.
- Loads registry and searches case-insensitively.
- Derives 64 bytes using the account salt.
- Compares the first 32 bytes to password verifier.
- Uses last 32 bytes to unwrap the shared hotel key.
- Creates a session with its own key copy.
- Clears the unwrapped key copy and derived material in nested `finally` blocks.

**`verifyAdministratorCredentials(...)`**

- Calls normal login.
- A successful login must have `UserRole.ADMINISTRATOR`.
- Closes the temporary session.
- Clears password chars.
- Converts any `AccountException` to `false`.

**`authenticateAdministrator(...)`**

- Uses the same login and role check but returns an `AdministratorApproval` capability on success.
- The nested capability has a private constructor, so the UI cannot fabricate approval from a username or role string.
- Closes the temporary session and clears the supplied password characters in all cases.
- Returns `null` for rejected credentials or a non-administrator account.

**`getCurrentReferralKey(Session)`**

- Requires an active session.
- Loads display IV/ciphertext.
- Copies the session data key.
- Decrypts display bytes with AES-GCM.
- Constructs a UTF-8 `String`.
- Clears both copied key and plaintext bytes.

**`getAccountSummaries()`**

- Loads the registry.
- Adds a one-based serial number by list position.
- Returns an immutable `List<AccountSummary>`.
- Used for performance report rows.

**Private `validateCredentials(...)`**

- Username regex: `[A-Za-z0-9._-]{3,32}`.
- Password length of at least eight Java `char` units.
- It clears password characters on username/password validation failure.

**Private `clear(byte[])` and `wrapKey`/`unwrapKey`**

- `clear` fills byte arrays with zero.
- `wrapKey` copies second-half wrapping material, encrypts the data key, and clears wrapping bytes.
- `unwrapKey` copies the second-half material, decrypts wrapped data key, and clears wrapping bytes.

#### `HotelService.java`

**`checkIn(...)`**

- Rejects null room type, guest, or date.
- Stream scans active stays for the case-insensitive identification number.
- Stream finds first available matching tier.
- Constructs `Stay(roomNumber, guest, date)`.
- Calls `Room.checkIn`.
- Appends the stay to `HotelState`.
- Throws only unchecked `IllegalArgumentException`/`IllegalStateException`.

**`rollbackCheckIn(...)`**

- Requires the supplied active stay to be the exact stay currently occupying its room.
- Checks the room out, then removes that stay object from hotel history.
- If removal fails, restores the room occupancy before reporting the inconsistency.

**`prepareInvoice(...)`**

- Fetches room and current stay.
- Rejects null check-out and dates before check-in.
- Calls `billedNights`.
- Calculates nights times room nightly rate.
- Constructs `Invoice(nights, roomCharges, addOns, discountPercent)`.

**`finalizeCheckout(...)`**

- Preserves the original `String approvingAdministrator` signature for source compatibility, but does not treat the string as authorization.
- Delegates to `finalizeCheckoutWithApproval(...)` without an approval capability, so a receptionist cannot use this legacy overload to authorize a discount above 25%.

**`finalizeCheckoutWithApproval(...)`**

- Validates the room, active stay, date, invoice, and signed-in role.
- A receptionist discount above 25% requires a non-null `AdministratorApproval` created by `AccountService.authenticateAdministrator(...)`.
- Recalculates room charges and verifies the preview object exactly matches nights and room charges using `Double.compare`.
- Calls `Stay.complete`, `Room.checkOut`, and `HotelState.addRevenue`.
- Returns the same invoice object.

**`persistOrRollback(...)`**

- Runs the persistence callback after the in-memory operation.
- On a runtime persistence failure, runs the paired rollback callback and rethrows the original failure.
- If rollback also fails, attaches that failure as suppressed and throws an explicit in-memory-consistency exception.

**`rollbackCheckout(...)`**

- Requires the room to have no current stay and valid stay/invoice arguments.
- Calls `stay.reopenAfterFailedSave(invoice)`.
- Reassigns the stay to room.
- Removes invoice revenue.

**`estimateInvoice(...)`**

- Requires nights at least 1.
- Requires room to be occupied.
- De-duplicates add-ons using stream `.distinct()` before converting to invoice lines.
- Uses the room's current nightly rate.

**`billedNights(...)`**

- `ChronoUnit.DAYS.between(checkIn, checkOut)`.
- `Math.max(1, days)` ensures same-day/partial stay minimum.

**Administration methods**

- `setRoomInMaintenance` calls `markForMaintenance` or `markAvailable`.
- `setRateForType` updates every room of matching tier.
- `updateDepartment` updates optional headcount and monthly salary fields.
- `getFinancialSummary()` delegates to `getFinancialSummary(YearMonth.now())`.
- The `YearMonth` overload sums totals for completed stays checked out within the requested month, then combines that revenue with current monthly payroll/fixed/utility costs.
- The cumulative `HotelState.totalRevenue` remains maintained for the running ledger but does not feed monthly P&L.
- `getVacancyCounts` returns three values in Standard/Deluxe/Suite order.
- `matchesType` handles `"suite"` and suite display name.

#### `GuestDirectoryService.java`

- Holds `HotelState`.
- Implements `Searchable<Stay>`.
- Name search trims and lowercases with `Locale.ROOT`.
- Blank name query returns empty.
- Uses stream filter with `String.contains`.
- Identification uses `equalsIgnoreCase` after trim.
- Empty ID returns empty.
- Stream result becomes a new list using `.toList()`.

#### `AddOnService.java`

- Enum constructor stores display name and price.
- `getDisplayName` and `getPrice`.
- `toInvoiceLine()` creates quantity 1.
- `toString()` formats two decimals using default locale in `String.format`; UI code adds it to a checkbox.

#### `ThemePreferenceService.java`

- Holds repository.
- `getTheme(username)` simply delegates load.
- `setTheme(username, Theme)` simply delegates save.
- `Theme` enum contains `LIGHT` and `DARK`.

#### `DeveloperConsoleService.java`

- Stores many `Supplier`, `BooleanSupplier`, `Runnable`, and `BiConsumer` callbacks plus optional `Clock`.
- Six overloaded constructors expose convenient defaults for UI/tests.
- Package-private constructor accepts `Clock` for fixed test time.
- `open` begins repository log session.
- `authenticate(char[])` verifies and fills char array with zero in `finally`.
- `execute(String)` normalizes with `trim`.
- Reset logs three possible states: pending confirmation, proceeded/aborted, failed.
- Refkey handles key, signed-out, and no-configuration cases.
- New passcode does not immediately change the repository; it changes UI state to `pendingNewPasscode`.
- Status delegates to status supplier.
- Unknown command sanitizes blank to `(empty)`.
- `setNewPasscode` delegates and clears the char array.
- `cancelNewPasscode` logs aborted.
- `log` resolves username and calls console/application audit.
- `CommandResult` is an immutable record containing output and password-prompt flag.

#### `PerformanceService.java`

- Uses fixed/real `Clock` for deterministic testing.
- `recordAction` validates username/action and adds `Event(username, action, now)`.
- It reloads events before saving so last data is retained.
- `getRows` creates a count array `[checkIns, invoices]` for every supplied account.
- Events outside range or unknown account are ignored.
- `getCurrentWeekRows` uses previous-or-same Monday and next Monday exclusive.
- Active receptionists require a positive total.
- `generateWeeklyReport` uses Sunday-inclusive `end.minusDays(1)` in report text.
- `processMonthRollover` compares month objects and `lastReportedMonth`.
- It writes report before saving retained events/reported month.
- `deleteGeneratedReports` uses exact regex matches and regular-file check.
- `writeReport` builds Markdown with `StringBuilder` and writes UTF-8.
- `weekStart` uses `TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)`.
- `PerformanceRow` has a derived `totalActions()`.

### 23.5 Repository and cryptography files

#### `Persistable.java`

- Generic interface `Persistable<T>`.
- Both methods receive caller-owned `byte[] encryptionKey`.
- This convention keeps key storage out of repository objects.
- `EncryptedHotelRepository` is the sole implementation.

#### `AccountRecord.java`

- Final immutable-style metadata holder.
- Constructor clones every byte array.
- Getters return clones, not internal arrays.
- It stores no plaintext password, only salt/verifier/wrapped key.
- `UserRole` is persisted as `role.name()` in properties.

#### `AccountRegistry.java`

- Constructor clones account list contents and all byte fields.
- Two constructors exist: one legacy/no-display pair and one complete registry.
- `getAccounts()` uses `List.copyOf`.
- `findAccount` performs `equalsIgnoreCase`.
- `withAccount` appends and returns a new immutable-style registry while carrying over optional referral display IV/ciphertext.
- `withReferralKey` overloads replace referral fields.
- The display-key overload also replaces IV/ciphertext.
- `cloneOrNull` makes missing display values remain null.

#### `AccountRepository.java`

**Imports and library use**

- `Properties` provides a simple string properties file.
- `Base64` encodes binary salts, verifiers, and IV/ciphertext.
- `Files`, `Path`, `StandardCopyOption`, `AtomicMoveNotSupportedException`, and `UUID` provide local-file operations.
- `IOException` and invalid input exceptions are converted to `PersistenceException`.

**`exists()`**

- Uses `Files.exists(registryFile)`.
- It only means a file exists, not that it is valid.

**`load()`**

- Returns `null` for missing file.
- Calls `Properties.load(InputStream)`.
- Reads and validates account count.
- Reconstructs each `AccountRecord` and role enum.
- Reads optional referral display pair.
- Rejects one-part display pair.
- Converts malformed enum/value properties to `PersistenceException`.

**`save(AccountRegistry)`**

- Writes account count and indexed account fields.
- Encodes all byte arrays with Base64.
- Writes referral fields.
- Adds display fields only when a pair exists.
- Creates the parent directory.
- Writes UUID temporary file.
- Calls `replaceFile`.
- Deletes temporary file in `finally`.

**Private `required`, `decode`, `optionalDecode`, `encode`**

- `required` rejects missing/blank property values.
- `decode` Base64-decodes a required property.
- `optionalDecode` returns null for missing and decodes existing.
- `encode` returns no-padding Base64 from the JDK encoder.

**Private `replaceFile`**

- First attempts `ATOMIC_MOVE` with `REPLACE_EXISTING`.
- Falls back if atomic move is unsupported.

#### `CryptoSupport.java`

**Constants**

- `SALT_SIZE=16`
- `IV_SIZE=12`
- `KEY_SIZE_BYTES=64`
- `ITERATIONS=310000`
- `SecureRandom` shared instance

**`newSalt()`**

- Allocates 16 bytes and fills with `SecureRandom`.

**`newDataKey()`**

- Allocates 32 bytes and fills with `SecureRandom`.

**`deriveMaterial(char[], salt)`**

- Creates `PBEKeySpec(secret, salt, iterations, 512 bits)`.
- Executes `SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")`.
- Returns encoded 64-byte material.
- Clears password characters in `PBEKeySpec` with `clearPassword`.
- Converts crypto exceptions to `AccountException`.

**`firstHalf` and `secondHalf`**

- Copy ranges `[0,32)` and `[32,64)`.

**`encrypt(byte[], byte[])`**

- Creates random 12-byte IV.
- Initializes `Cipher.getInstance("AES/GCM/NoPadding")` for encryption.
- Uses `GCMParameterSpec(128, iv)`.
- Returns a ciphertext record including the IV.
- AES-GCM ciphertext includes authentication tag from `doFinal`.

**`decrypt(byte[], byte[], byte[])`**

- Uses the same cipher transformation and 128-bit tag.
- `AEADBadTagException` becomes integrity-failed persistence error.
- Other `GeneralSecurityException` becomes generic decryption error.

**`matches`**

- Uses `MessageDigest.isEqual`, designed to reduce timing leak compared with plain byte-array `==`.

**`randomReferralKey`**

- Uses 24 iterations.
- `RANDOM.nextInt(alphabet.length())`.
- Excludes ambiguous characters.

**Nested `EncryptedValue` record**

- Public nested record returns IV and ciphertext component accessors.

#### `EncryptedHotelRepository.java`

**Constants and format**

- Magic `0x414D4854`
- Version 1
- 20 MB max file size
- 12-byte IV
- Minimum file size 28 bytes

**`exists()`**

- Uses `Files.exists`.

**`save(HotelState, byte[])`**

- Serializes state.
- Encrypts it.
- Clears serialized plaintext in `finally`.
- Writes four-byte-aligned `DataOutputStream` fields.
- Uses UUID temporary file and atomic replacement.

**`load(byte[])`**

- Checks `Files.size`.
- Reads magic/version and 12-byte IV.
- Validates ciphertext length equals remaining available bytes.
- Calls AES-GCM decrypt.
- Clears plaintext after deserialization.
- Requires decoded object to be `HotelState`.
- Validates room count and exact room numbering.

**`serialize`**

- Uses `ByteArrayOutputStream` and `ObjectOutputStream`.
- Writes the entire object graph.

**`deserialize`**

- Uses `ByteArrayInputStream` and `ObjectInputStream`.
- Sets `ObjectInputFilter`.

**`filterSavedClass`**

- Rejects depth >50.
- Rejects references >100,000.
- Rejects stream bytes >20 MB.
- Allows primitives.
- Allows arrays when primitive or `Object` or model-package components.
- Allows selected model, string, enum, collection, UUID, Java time, and Class names.
- Rejects unknown types.

**`validateState`**

- Hotel state room count must equal `ROOM_COUNT`.
- Every room number must equal list position plus one.

**`replaceFile`**

- Same atomic-move with fallback pattern as account/properties repositories.

#### `PerformanceRepository.java`

**Nested types**

- `Action`: `CHECK_IN`, `INVOICE_GENERATED`.
- `Event`: username/action/`LocalDateTime`.
- `Data`: immutable list copy of events plus last action/report month.

**`load()`**

- Returns empty data for missing file.
- Reads event count 0–1,000,000.
- Parses username, enum action, and ISO `LocalDateTime`.
- Parses optional last action and year-month.

**`save(Data)`**

- Writes event count and indexed event values.
- Writes optional timestamps only when non-null.
- Uses UUID temporary file and atomic replacement.

#### `ThemePreferenceRepository.java`

**`load(username)`**

- Loads properties.
- Missing key returns `LIGHT`.
- Invalid enum text becomes `PersistenceException`.

**`save(username, theme)`**

- Validates theme.
- Loads existing properties so other users remain.
- Writes `theme.<trimmedUsername>`.
- Uses UUID temporary file and atomic replacement.

**Private `key`**

- Rejects null/blank username.
- Prefixes key with `theme.`.

#### `ApplicationLogRepository.java`

- `FILE_TIME` format includes nanosecond field.
- `LOG_TIME` format has seconds.
- `beginSession` creates directory and only starts one active file per repository object.
- `CREATE_NEW` and collision loop guarantee distinct launch log at fixed same timestamp.
- `appendAction` opens in `CREATE + APPEND` mode.
- `formatEntry` cleans username/action/details.
- `clean` replaces control characters with spaces and removes null/blank cases.
- Logs have no line limit or rollovers.

#### `ConsoleRepository.java`

- Default password is only embedded in code.
- `beginLogSession` creates directory and discovers maximum numbered log.
- `verifyDeveloperPassword` uses default unless replacement properties exists.
- Replacement verification derives material and compares first half.
- `setDeveloperPassword` stores salt/verifier but never plaintext.
- `appendIncident` rolls to next file before 101st line.
- `countLines` streams UTF-8 lines.
- `clean` replaces controls and caps text at 80 characters.
- `replaceFile` uses atomic replacement.

### 23.6 JavaFX view files

#### `AuthenticationView.java`

**Class and imports**

- Extends `BorderPane`.
- JavaFX controls used: `Button`, `ComboBox`, `Label`, `PasswordField`, `Tab`, `TabPane`, `TextField`.
- Layout classes: `BorderPane`, `HBox`, `ScrollPane`, `VBox`, plus `Insets` and `Pos`.
- The shared header displays `BrandLogo` above the title/subtitle on sign-in, registration, and first-administrator setup.
- Java callbacks: `Consumer<Session>`, `Consumer<RegistrationResult>`, and a confirmed-quit `Runnable`.

**Fields**

- `AccountService accounts`
- `Consumer<Session> onLogin`
- `Consumer<RegistrationResult> onFirstSetup`
- `Runnable onQuit`

**Constructor**

- Stores callbacks.
- Applies outer padding and a pale background.
- Creates the title/subtitle heading.
- Calls `accounts.isConfigured`.
- Configured accounts use account tabs; otherwise use first-administrator form.
- Wraps forms in a width-fitting `ScrollPane` and adds a visible Quit button.
- Associates field labels with controls, uses fluid control widths, and requests initial username focus.
- Quit delegates to the controller, which asks for confirmation before exiting.

**`buildAccountTabs()`**

- Creates `TabPane`.
- Adds nonclosable Sign In tab.
- Adds nonclosable Create Account tab.
- Sets maximum width.

**`buildFirstAdministratorForm()`**

- Creates two password fields and one username field.
- Builds vertically stacked, labelled fields that can shrink to narrow windows.
- Password equality is checked in the button handler.
- On mismatch, status text changes and no account call occurs.
- Creates a password char array for setup.
- Calls `onFirstSetup.accept(accounts.createFirstAdministrator(...))`.
- Clears password controls after success.
- Clears chars on runtime exception.
- Displays a warning about referral access.

**`buildSignInForm()`**

- Reads username/password.
- Creates password char array.
- Calls `onLogin.accept(accounts.login(...))`.
- Clears password on success.
- Clears chars on failure and writes exception message.

**`buildRegistrationForm()`**

- Reads all form fields.
- Initializes role combo to `RECEPTIONIST`.
- Custom `ListCell<UserRole>` renders friendly role names.
- Password match check occurs before account registration.
- Calls `accounts.register(...)`.
- Calls login callback with the new session.
- Clears secret and key controls after success.
- Shows referral-key security warning.

**Static UI helpers**

- `fields` builds accessible label/control rows.
- `statusLabel` returns wrapped red text.
- `primaryButton` uses dark navy and white/bold styles.
- `cardStyle` produces white radius/border.
- `roleCell` creates JavaFX `ListCell<UserRole>`.

#### `DeveloperConsoleView.java`

**Class structure**

- Extends `StackPane`.
- Owns `TextArea`, command/password fields, prompt/status labels, command history, and authentication state.

**Constructor**

- Applies semi-transparent stack background and initially hides/manages false.
- Creates terminal title and close button.
- Uses `StackPane` to position close button right and title left.
- Styles TextArea and inputs for monospace green output.
- Registers Enter handlers on command/password fields.
- Adds Up/Down command-history navigation.
- Uses `HBox` and `Priority.ALWAYS` to size inputs.
- Builds terminal `VBox`, adds it to `ScrollPane`, and overlays margins.
- Calls `showCommandInput(false)` initially.

**`isOpen()`**

- Returns JavaFX `isVisible()`.

**`open()`**

- Resets auth/new-passcode/ready state.
- Clears output.
- Appends title.
- Calls `console.open`.
- Requests password focus on the JavaFX Application Thread with `Platform.runLater`.
- On failure disables inputs and appends initialization error.

**`closeConsole()`**

- If passcode-change is pending, asks service to cancel.
- Cancels UI state and hides/unmanages the stack.

**`submit()`**

- Returns immediately if service was not initialized.
- First unauthenticated submission reads/clears password and calls `authenticate`.
- Authenticated mode reads command and calls `execute`.
- New-passcode mode reads/clears password and calls `setNewPasscode`.
- `CommandResult.output` is appended unless the result requests clearing terminal output.
- If passcode prompt is required, switches to password input.
- Exception messages are appended using `messageOf`.

**`showCommandInput(boolean)`**

- Swaps visibility and management flags for command/password.

**`append`**

- Appends a line and newline.
- Moves caret to the end.

**`messageOf`**

- Returns exception message or simple class name.

#### `ReferralKeyNotice.java`

- Final utility class with private constructor.
- Creates `Alert(AlertType.INFORMATION)`.
- Creates read-only `TextField`.
- Creates copy `Button`.
- Creates `ClipboardContent`.
- Calls `Clipboard.getSystemClipboard().setContent(content)`.
- `setContent` boolean drives success/failure label.
- Uses `HBox` and `VBox` layouts.
- Calls `showAndWait`.

#### `DashboardView.java`

**Imports and libraries**

- JavaFX control/layout/print APIs include:
  - `BorderPane`, `GridPane`, `HBox`, `VBox`
  - `Button`, `ComboBox`, `DatePicker`, `Dialog`, `TableView`, `ListView`
  - `TextField`, `PasswordField`, `TextArea`, `Tooltip`, `CheckBox`
- JavaFX printing: `PrinterJob`, `PageLayout`.
- JavaFX data wrapper: `ReadOnlyStringWrapper`.
- Java time: `LocalDate`, `LocalDateTime`, `DayOfWeek`, `TemporalAdjusters`, `DateTimeFormatter`.
- Java collections: `ArrayList`, `EnumMap`, `Locale`, `Map`.
- Java functions: `Consumer`, `Supplier`, `BiConsumer`, `BiFunction`.

**Fields**

- Final callback and service fields for save, logout, key rotation, activity, performance, account summaries, administrator authentication, audit, and theme.
- Final hotel service and guest directory.
- Persistent UI fields for room matrix, invoice text, guest table, finance, room-type/rate fields, and staff maps.
- Performance table fields are nullable until administrator tab construction.

**Constructor**

- Stores callbacks.
- Loads per-user theme.
- Creates `HotelService` and `GuestDirectoryService`.
- Applies padding/style classes.
- Loads external CSS with `getClass().getResource(...).toExternalForm()`.
- Applies theme.
- Builds header and tabs.
- Refreshes room matrix, guest table, and finance.

**`buildHeader()`**

- Creates title/subtitle labels.
- Resolves role display string.
- Sign-out button calls `logOut.run`.
- Uses `HBox`, `Priority.ALWAYS`, and `Pos.CENTER_RIGHT`.

**`buildTabs()`**

- Creates `TabPane`.
- Adds four base tabs.
- Adds three administrator-only tabs.
- Uses helper `tab(title, content)` to disable closing.

**`buildFrontDesk()`**

- Creates room type, date, and guest controls.
- Check-in handler calls `HotelService.checkIn`.
- Calls save and activity/audit.
- Refreshes room, guest, performance views in `finally`.
- Checkout handler opens invoice dialog.
- Output area is editable false.

**`buildPreferences()`**

- Uses `ComboBox<String>` for Light/Dark.
- Applies theme service.
- Records audit.
- Calls `applyTheme`.
- Refreshes room matrix colors.

**`applyTheme()`**

- Removes `theme-dark`.
- Adds it for dark selected theme.

**`showFinalizeInvoice(...)`**

- Parses room and verifies active stay.
- Builds add-on/custom expense `ListView`.
- Builds custom ListCell text.
- Supports add and remove expense controls.
- Builds discount TextField and read-only preview.
- Creates `Dialog<Invoice>`.
- Configures DialogPane, content, width, and OK/CANCEL button types.
- Adds list/discount/date listeners that refresh preview.
- Filters the OK `ActionEvent`.
- For receptionist >25, calls `requestAdministratorApproval`.
- Calls `finalizeCheckoutWithApproval` with the signed-in role and, when needed, the verified approval capability.
- Calls save; rollback on save failure.
- Creates the final invoice text only after save succeeds, using the existing stay UUID, active username, local generation time, and verified approval metadata.
- Records success activity/audit.
- Consumes event on validation or approval failure.
- If checkout completed but later follow-up fails, shows an informational follow-up alert.
- Converts dialog result to invoice.
- Updates output and refreshes UI after close.
- Shows print-capable invoice dialog.

**`prepareInvoicePreview(...)`**

- Parses discount.
- Copies `ListView` items.
- Calls `HotelService.prepareInvoice`.

**`recordSuccessfulActivity(...)`**

- Separately attempts audit and performance activity.
- Suppresses both failures only by collecting and rethrowing with `addSuppressed`.

**`requestAdministratorApproval()`**

- Creates credentials dialog.
- Filters approval ActionEvent.
- Converts password to char array.
- Calls the administrator-authentication callback, which verifies the credentials and returns a typed approval capability.
- Rejects invalid credentials or a non-administrator account and consumes the event.
- Returns the capability to checkout; the administrator username is used in audit details, not as the authorization proof itself.
- Clears password field and char array.

**`showFinalizedInvoice(...)`**

- Creates invoice dialog with the bundled AM Hotel Groups logo and formatted invoice text.
- Creates print and close button types.
- Filters print button ActionEvent.
- Calls `printInvoice`.
- Consumes print event so dialog remains open.

**`printInvoice(...)`**

- Creates `PrinterJob`.
- Rejects unavailable printer.
- Shows printer dialog and handles cancel.
- Calculates characters/line and lines/page from page layout.
- Wraps text.
- Adds the logo to the first printable page and reserves space for it.
- Creates page `VBox` containers with monospaced 10-point `Text` nodes.
- Calls `printPage` for each page.
- Calls `endJob`.

**`wrapInvoiceLines(...)`**

- Splits on all Unicode line breaks.
- Wraps at nearest space or hard maximum.
- Strips leading whitespace on continuation.

**Room matrix methods**

- `buildRoomMatrix` adds help/room grid/summary inside a scroll pane.
- `refreshRoomMatrix` clears and recreates 100 room buttons.
- Uses modulo 10 for matrix columns.
- Uses tier-specific row ranges.
- Installs tooltips.
- Refreshes vacancy, occupied, and maintenance counts.
- `roomTierHeading` applies CSS style.
- `tierRate` finds first room of type and formats nightly rate.
- `handleRoomSelection` allows only admins to modify nonoccupied rooms.

**Guest directory methods**

- `buildGuestDirectory` adds search controls and table.
- `configureGuestTable` defines six/eight table columns.
- `runGuestSearch` delegates to directory service.
- `refreshGuestTable` replaces table items.

**Staff/finance methods**

- `buildStaffManagement` constructs department grid and update callback.
- `buildFinance` constructs cost/rate/key/interim-estimate cards.
- `refreshFinance` formats P&L.
- `updateRateField` updates the nightly rate text for selected type.

**Performance methods**

- `buildUserPerformance` creates two `TableView`s and export button.
- Columns use `ReadOnlyStringWrapper` for string rendering.
- `refreshUserPerformance` calculates Monday and calls service.

**Add-on and formatting helpers**

- `addOnChoices` makes one checkbox per enum value.
- `selectedAddOns` reads `setUserData(service)` values.
- `formatInvoicePreview` builds pre-checkout text without finalization metadata.
- `roomColor` switches status and selected theme.
- `card` builds styled card VBox.
- `formGrid` builds label/control GridPane.
- `tab` creates nonclosable Tab.
- `primaryButton` applies CSS class.
- `parseInt` wraps `Integer.parseInt`.
- `parseMoney` removes commas and validates finite/non-negative.
- `formatMoney` uses `Locale.ROOT` and two decimals.
- `information` shows an information alert.
- `perform` converts runtime exceptions to error alerts.

#### `BrandLogo.java`

- Loads the bundled logo resource and crops its whitespace for JavaFX presentation.
- Returns a white-backed `ImageView` when the PNG is valid.
- Returns a styled ASCII `AM / HOTEL GROUPS` label if the resource is missing or invalid.
- Sets accessible text for the logo component.

#### `InvoiceFormatter.java`

- `format(...)` is a deterministic, JavaFX-independent renderer for finalized checkout invoices.
- Requires stay, room type, checkout date, invoice, active username/role, and generation timestamp.
- Rejects a receptionist invoice with a discount above 25% unless it receives an `AdministratorApproval`.
- Formats an invoice reference from the existing stay UUID; no new invoice counter is persisted.
- Outputs guest/stay data, itemized charges, subtotal, discount, total due, cashier, local generation time, and approval status/approver.
- Uses `Locale.ROOT` and fixed date/time formats so output is stable across system locale settings.

#### `BrandingAssets.java`

- Exposes the classpath logo URL and the managed report-directory image name.
- Provides a plain ASCII logo header shared by text-oriented branding fallbacks.

#### `ReportBranding.java`

- `markdownHeader(reportsDirectory)` copies the bundled PNG to the reports directory and returns a relative Markdown image link plus an ASCII code-block fallback.
- If the resource cannot be loaded/copied, returns an explicit text-only fallback instead of a broken image link.
- `PerformanceService.writeReport` uses this helper so weekly, monthly, and future report generators can reuse the same branding.

### 23.7 Test files

All tests use JUnit Jupiter `@Test`, temporary directories, and JDK assertions. No test is a network test.

#### `ApplicationControllerTest.java`

- Imports JavaFX `KeyCode` and `KeyEvent`.
- Creates a `KEY_TYPED` tilde event with character/text `~`.
- Creates a shifted `BACK_QUOTE` event.
- Creates a `DEAD_TILDE` event.
- Creates an unshifted plain grave event.
- Asserts three variants true and plain grave false.
- This test prevents a keyboard-layout difference from disabling the console shortcut.

#### `HotelServiceTest.java`

- Same-day test uses `LocalDate.of(2026,11,25)`.
- It verifies one-night billing and completed stay.
- Invoice preview test verifies two-night room charges plus custom expense.
- It verifies a receptionist discount over 25% fails without approval.
- It verifies a fabricated approving username is insufficient, then verifies a 30% discount with a real `AdministratorApproval`.
- It checks persistence failure rolls back a check-in and confirms current-month revenue is calculated from invoice checkout dates.
- Full-discount test verifies 100% discount remains zero, not negative.
- Rollback test calls `finalizeCheckout` then `rollbackCheckout`.
- Room restriction test checks duplicate identification and occupied/maintenance rules.
- Search test verifies partial name and exact ID after checkout.

#### `LocalStorageTest.java`

- Uses JUnit `@TempDir`.
- Creates account and hotel repositories under temporary paths.
- Verifies setup account and referral display.
- Reads account properties and checks plaintext referral/password absence.
- Saves hotel object after a suite and completed standard stay.
- Registers receptionist and later reopens hotel with receptionist key.
- Verifies wrong admin credentials false and correct credentials true.
- Rotates referral key and verifies old key fails.
- Registers second administrator with replacement key.
- Flips the final encrypted file byte and expects AES-GCM `PersistenceException`.
- Closes all sessions and clears copied login key.

#### `DeveloperConsoleServiceTest.java`

- Uses `AtomicBoolean` and `AtomicBoolean` reset-run state.
- Reset test ensures pending log exists before reset action.
- It verifies aborted and proceeded entries.
- Refkey test verifies authenticated refkey output and unknown command text.
- Passcode test verifies old passcode invalid and replacement valid.
- It verifies plain passcode text absent from audit file.
- Status test verifies application-audit callback details.

#### `PerformanceServiceTest.java`

- Uses fixed `Clock` values with UTC.
- Sunday and Monday fixtures confirm previous-Sunday action is excluded.
- Weekly report text verifies Monday/Sunday period, account counts, image reference, and ASCII branding; it also checks that the companion logo exists.
- Rollover test verifies November report and duplicate rollover no-op.
- Active receptionist test checks positive event requirement.
- Cleanup test verifies generated report and managed logo deletion, while preserving unrelated files.
- Fallback test verifies reports remain branded in ASCII when the image resource is unavailable.

#### `ConsoleRepositoryTest.java`

- Verifies lowercase default fail and exact uppercase default pass.
- Writes replacement verifier and confirms old passcode fail/new passcode pass.
- Appends 101 incidents and verifies `[1]` has 100 and `[2]` has 1.

#### `ApplicationLogRepositoryTest.java`

- Fixed UTC clock creates predictable filenames.
- 105 appends produce 106 total lines including initial application-start entry.
- Two repository instances with identical fixed timestamp produce two distinct files.
- No numbered rollover is present.

#### `ThemePreferenceRepositoryTest.java`

- Saves dark theme for `frontdesk`.
- Verifies exact theme loads.
- Verifies other username defaults to light.

### 23.8 Build and resource files

#### `pom.xml`

- Uses Maven project model 4.0.0.
- Sets Java release 25, higher than JavaFX runtime's 21.
- The JavaFX dependency versions are both 21.0.4.
- JUnit Jupiter dependency is test-scope.
- Compiler source directory is `src`, not a conventional `src/main/java`.
- Test source directory is `src/test/java`.
- Maven compiler excludes `test/**`.
- Surefire handles JUnit Jupiter.
- JavaFX Maven plugin uses main class `com.amhotel.Main`.

#### Maven wrapper files

- `mvnw` is Unix/shell wrapper script.
- `mvnw.cmd` is Windows batch wrapper.
- Wrapper properties set distributionType `only-script`.
- Wrapper downloads Maven 3.9.9 from Maven Central when needed.
- Wrapper version is 3.3.2.

#### `README.md`

- Describes launch commands and workflow features.
- Documents console commands and reset behavior.
- Documents the initial room mix and account key warning.
- It is a user guide; this codebase file is the implementation reference.

#### `.gitignore`

- Ignores `.vscode/`.
- The final ignore-files section is otherwise effectively minimal.

#### `.vscode/settings.json`

- Sets Java build configuration updates to `interactive`.
- It does not alter runtime or Maven settings.

#### `dashboard.css`

- Root class is `.dashboard-root`.
- Title/subtitle/summary/card/tier classes receive explicit styles.
- Primary button has navy background and white text.
- `.theme-dark` modifies root background and descendants.
- Dark form controls use near-navy backgrounds and pale text.
- Dark tab pane, card, table, scroll pane, and button states are separate.
- Table row selected state uses blue-gray highlight.
- All CSS is loaded from `/com/amhotel/view/dashboard.css` in `DashboardView`.

### 23.9 Exact local storage reference

| Path | Format | Security/state |
|---|---|---|
| `%USERPROFILE%\.am-hotel-management-system\accounts.properties` | Java properties, Base64 binary fields | Account metadata, password verifiers, wrapped key, referral metadata |
| `%USERPROFILE%\.am-hotel-management-system\hotel-state.bin` | AMHT magic/version/AES-GCM envelope | Java object serialization of hotel state inside ciphertext |
| `%USERPROFILE%\.am-hotel-management-system\user-performance.properties` | Java properties | Plain activity metadata |
| `%USERPROFILE%\.am-hotel-management-system\user-preferences.properties` | Java properties | Per-username light/dark selection |
| `%USERPROFILE%\.am-hotel-management-system\logs\...txt` | Plain text | Unlimited application action audit |
| `%USERPROFILE%\.am-hotel-management-system-console\developer-password.properties` | Java properties, salt/verifier | Developer passcode verifier |
| `%USERPROFILE%\.am-hotel-management-system-console\AMHM Console Log - [N].txt` | Plain text | 100-line developer-console audit chunks |
| `%USERPROFILE%\Documents\AM Reports\*.md` | Markdown | Generated weekly/monthly reports with relative logo link and ASCII fallback |
| `%USERPROFILE%\Documents\AM Reports\am-hotel-groups.png` | PNG | Managed companion image copied from the application resource; removed with generated reports |

## 24. Important invariants and edge cases

- Account registry account count is restricted to 10,000.
- Event count is restricted to 1,000,000.
- Hotel file size is restricted to 20 MB.
- Object deserialization depth/references/stream bytes have explicit limits.
- AES-GCM IV is random for each encryption.
- PBKDF2 material is 64 bytes split into 32-byte halves.
- Hotel inventory always must contain exactly 100 rooms.
- Room numbers 1–100 must correspond to list positions 0–99.
- Room 1–50 are Standard.
- Room 51–80 are Deluxe.
- Room 81–100 are Luxury Suites.
- An occupied room cannot be double-booked or moved to maintenance.
- A guest identification may only have one active stay.
- Same-day checkout always charges at least one night.
- Check-out cannot be before check-in.
- Invoice preview and final checkout must match in nights and room charges.
- A receptionist needs a live `AdministratorApproval` capability above 25% discount.
- Invoice discount is structurally capped at 100%.
- Discounted total never becomes negative.
- Saving a hotel state is expected to be atomic.
- Failed check-in persistence removes the in-memory stay and reopens its room.
- A failed checkout save restores the in-memory stay and revenue.
- Dashboard P&L revenue is scoped to the selected checkout month; cumulative revenue remains a separate ledger.
- Failed initial hotel-state creation attempts to delete the matching sole initial administrator so setup can be retried.
- User performance is Monday–Sunday.
- Month rollover retains only events from the current week after reporting.
- Reset preserves application/console audit trails and developer passcode.
- Account passwords and referral display values should not appear in properties/logs.
- Hotel guest text should not appear in plaintext in the AES-GCM binary envelope.
- Java deserialization is restricted to expected model and container types.
