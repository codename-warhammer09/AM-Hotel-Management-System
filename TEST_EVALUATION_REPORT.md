# AM Hotel Management System
## Software Test Evaluation Report

- **Project:** AM Hotel Management System
- **Evaluation date:** 22 December 2026
- **Evaluation type:** Automated software testing and evidence review
- **Test framework:** JUnit Jupiter 5.11.4 with Maven Surefire 3.5.2
- **Build/runtime target:** Java 25; JavaFX 21.0.4
- **Requirements basis:** Phase-I functional and non-functional requirements supplied for this revision
- **Report status:** Results are from the fresh execution recorded on 22 December 2026; requirement traceability has been revised to use the official FR/NFR identifiers supplied by the stakeholder.

> **Traceability note.** FR-1 through FR-12 and NFR-1 through NFR-8 below are the Phase-I identifiers provided for this evaluation. Coverage status is based on the test methods present in the repository and the fresh Maven test run. A passing test establishes only the behavior asserted by that test; it does not by itself prove every clause within a requirement.

## 1. Executive summary

The current automated suite was executed from the project root with `.\mvnw.cmd test`. Maven compiled 52 production source files and 10 test source files, then ran 38 JUnit test methods in 10 test classes. The build succeeded: **38 passed, 0 failed, 0 errored, 0 skipped**.

The suite provides useful unit and integration-level evidence for selected parts of FR-1 through FR-4, FR-7 through FR-8, FR-10 through FR-12, NFR-1 through NFR-2, NFR-5 through NFR-6, and especially the named testability behaviors in NFR-8. Many clauses are only partially covered; FR-6, FR-9, NFR-3, NFR-4, and NFR-7 have no direct automated evidence in this test run. Temporary directories and fixed clocks are used in many file and time-sensitive tests to make outcomes repeatable.

The suite does **not** establish complete end-to-end or user-interface acceptance. In particular, there are no automated JavaFX screen-flow tests, no demonstrated real screenshot evidence, and no direct test coverage for several workflows documented in the project overview. Those limitations are recorded in Sections 6 and 8.

## 2. System under test and evaluation scope

The system is a local JavaFX desktop hotel-operations application. The documented scope includes account setup and sign-in; room assignment and maintenance; domestic and international guest registration; guest history/search; checkout, itemized invoicing and discounts; add-on services; staff/finance data; local encrypted hotel records; application and developer-console logs; and weekly/monthly performance reporting.

This evaluation covers the existing automated JUnit tests in `src/test/java`. It does not claim that every documented user workflow was manually executed. The report distinguishes:

1. **Implemented and exercised:** a JUnit method directly invokes behavior and asserts a result.
2. **Documented but not directly exercised:** functionality appears in project documentation or implementation, but no corresponding automated method was found among the ten test classes.
3. **Not evidenced:** the test run does not establish a UI-level, operational, security-certification, or production claim.

## 3. Phase-I requirements traceability and coverage assessment

Coverage labels refer to automated evidence in the current suite: **Partial** means at least one relevant behavior is tested but one or more material clauses are not; **Not directly tested** means no test directly establishes the stated requirement; **Evidenced for listed cases** means the explicitly named testability cases are exercised, not that the whole system is certified.

### 3.1 Functional requirements

| Requirement | Status | Automated evidence and uncovered clauses |
|---|---|---|
| FR-1: Account setup | **Partial** | `STO-01` creates the initial administrator and receives a referral key; `STO-03` rolls back initial administrator setup and retries. No test covers username character/length rules, minimum password length, password confirmation, or one-time display of the key. |
| FR-2: Authentication and registration | **Partial** | `STO-01` covers registration, a later login, bad administrator credentials, a wrong referral key, role values, and use of the referral key to register another account. It does not verify username uniqueness/format or demonstrate every registration/authentication UI flow. Sharing/reuse of the data key is exercised indirectly by loading the hotel state after another authorized account logs in. |
| FR-3: Guest check-in | **Partial** | `VAL-01`–`VAL-04` exercise phone/ID normalization and rejection; `HOT-05` exercises duplicate active identity rejection, selected-tier room assignment and maintenance interaction; `HOT-01`, `HOT-02`, and `STO-01` exercise occupancy and stay state/history. Required-field feedback and all check-in UI inputs are not tested. |
| FR-4: Guest checkout | **Partial** | `HOT-01` verifies one-night minimum and room release; `HOT-02` verifies preview totals and finalization; `HOT-05` rejects past checkout; `HOT-04` verifies rollback; `INV-01` verifies itemized invoice output. Missing/invalid room no-mutation behavior and checkout UI are not directly tested. |
| FR-5: Service addons | **Partial** | `HOT-01` includes the Laundry add-on in a same-day checkout total. The suite does not directly verify fixed prices for all three add-ons, duplicate-selection suppression, or meal and airport-transfer invoice inclusion. |
| FR-6: Interim estimates | **Not directly tested** | `HOT-02` verifies a non-finalized checkout invoice preview does not complete the stay or post revenue; it does not establish the administrator-only interim estimate workflow, estimate calculation from room nights plus selected add-ons, or estimate UI. |
| FR-7: Room inventory | **Partial** | `HOT-05` tests occupied/maintenance conflicts and selecting an available room after another is placed in maintenance. Tests do not assert the 50/30/20 inventory counts, room-matrix columns, receptionist read-only access, or administrator UI controls. |
| FR-8: Guest directory | **Partial** | `HOT-06` verifies partial-name and exact-ID searches against a completed stay. Active-stay ID lookup, empty-search behavior, and displayed room/arrival/departure/invoice details are not directly asserted. |
| FR-9: Staff management | **Not directly tested** | No test directly changes department headcount or salary or verifies payroll recalculation. |
| FR-10: Financial management | **Partial** | `HOT-08` verifies gross revenue attribution to the checkout month. The suite does not directly cover editing room rates, fixed/utility costs, payroll totals, total expenses, or net income/deficit calculations. |
| FR-11: Persistence | **Partial** | `STO-01` saves and reloads encrypted active/completed stay data and invoices and rotates referral keys; `STO-02` exercises legacy metadata; `HOT-07` verifies rollback on failed persistence. Initial empty state, missing hotel-file non-recreation, and save-on-sign-out are not directly tested. |
| FR-12: Error handling | **Partial** | `HOT-02`, `HOT-05`, `HOT-07`, `STO-03`, `STO-04`, and `STO-01` cover selected validation exceptions, rollback, malformed account data, setup rollback, and encrypted-data tamper failure. User-facing message clarity and invalid/missing checkout-room state preservation are not directly tested. |

### 3.2 Non-functional requirements

| Requirement | Status | Automated evidence and uncovered clauses |
|---|---|---|
| NFR-1: Security | **Partial** | `CON-01` and `DEV-03` check that the developer passcode is not stored/logged in plaintext; `STO-01` checks account-file secrets/referral key and guest content are absent from plaintext files and that tampering is rejected. The tests do not independently verify PBKDF2-HMAC-SHA256 parameters, AES-GCM configuration, key clearing, or the prescribed production storage directory. |
| NFR-2: Data integrity | **Partial** | `STO-01` verifies encrypted-file tamper detection; `STO-02` checks legacy guest metadata handling. No test asserts state version/format markers, exactly 100 correctly numbered loaded rooms, object deserialization allowlisting, or atomic temporary-file replacement. |
| NFR-3: Usability | **Not directly tested** | There are no JavaFX screen-flow or visual tests for tabs, role-hidden features, understandable validation feedback, or Pakistani Rupee presentation. Invoice text is tested, but its UI usability and currency presentation are not established. |
| NFR-4: Maintainability | **Not directly tested by this suite** | The project has separate model/service/repository/controller/view packages and distinct domain classes, but the automated tests do not enforce package responsibilities, business-rule placement, room inheritance, interface use, or model boundaries. |
| NFR-5: Reliability | **Partial / substantial rule coverage** | `HOT-01` tests same-day checkout; `HOT-05` tests occupied-room/maintenance conflict and duplicate identity rejection; `HOT-07` and `HOT-04` test failure rollback; `STO-01` tests corrupted ciphertext rejection. Invalid/missing checkout-room no-state-change behavior is not directly tested. |
| NFR-6: Portability | **Partial** | The fresh build/test succeeds using the Maven wrapper, Java release 25, and configured JavaFX 21.0.4 dependencies. No multi-OS or multi-runtime launch matrix was run. |
| NFR-7: Performance | **Not directly tested** | No benchmark measures 100-room matrix responsiveness, directory/invoice latency, or loading a 20 MB hotel-state file. |
| NFR-8: Testability | **Evidenced for the named cases** | `HotelServiceTest` independently tests same-day checkout, past dates, duplicate guest identity, maintenance conflicts, guest search and rollback. `LocalStorageTest` uses `@TempDir` and verifies encrypted persistence and corrupted ciphertext rejection. This demonstrates the specifically named testability expectations, not full requirement coverage across all UI workflows. |

### 3.3 Features tested but outside the supplied Phase-I requirements

Application/developer audit logging, developer-console commands and password management, performance-report generation, report branding, invoice approval attribution, and version-manifest consistency are tested by the suite. They are useful additional evidence, but the supplied Phase-I requirements do not define acceptance criteria for most of these features; they are therefore marked **Ancillary** in the individual case traceability rather than counted as FR/NFR coverage.

## 4. Test approach and execution

### 4.1 Test levels and mechanics

- **Unit tests** exercise focused domain, validation, service, formatting, and repository behavior.
- **Integration-style tests** connect multiple in-process components, including account service, hotel service, and encrypted repository through save/re-login/load.
- **Assertions** check exact values and state transitions (`assertEquals`, `assertTrue`, `assertFalse`, `assertNull`, `assertNotNull`) and expected exceptions (`assertThrows`).
- **Isolation:** filesystem tests generally use JUnit `@TempDir`, avoiding edits to the developer's normal account or hotel data.
- **Determinism:** report/log tests use fixed clocks and explicit dates so weekly boundaries, month rollover, and timestamps are reproducible.
- **No UI automation:** the controller test directly exercises the keyboard-shortcut predicate; it does not launch or click through JavaFX screens.

### 4.2 Command and environment

Command executed from the repository root:

```powershell
.\mvnw.cmd test
```

Maven Wrapper used Maven 3.9.9. The project compiled with Java release 25. The test provider was JUnit Platform via Surefire 3.5.2.

## 5. Test case inventory and results

Each row below represents one `@Test` method. **Actual** refers to the assertions observed passing in the fresh run, not to a separately performed manual test. For exception cases, “rejected” means the test observed the expected exception type.

### 5.1 Controller and input validation

| Test ID | Trace | Test method / scenario | Expected result | Actual result |
|---|---|---|---|---|
| CTRL-01 | Ancillary | `ApplicationControllerTest.consoleShortcutRecognizesTypedAndPhysicalTildeKeys` — typed tilde, shifted back quote, dead-tilde key, and plain back quote. | The first three forms are recognized; an unshifted plain back quote is not. | **PASS** — all four shortcut predicates matched expectations. |
| VAL-01 | FR-3, NFR-8 | `GuestDetailsValidatorTest.normalizesPakistaniMobileFormatsAndRejectsLandlinesAndPlaceholders` — domestic mobile entered with local, `+92`, `0092`, and bare country-code forms; landline and placeholder-like values. | Valid variants normalize to `03001234567`; invalid/placeholder values are rejected. | **PASS** — all normalized values and three invalid-input exceptions matched. |
| VAL-02 | FR-3, NFR-8 | `GuestDetailsValidatorTest.normalizesInternationalNumbersToE164AndRejectsInvalidValues` — international number with `+44` and `0044`, missing country code, and extension suffix. | Accepted numbers normalize to `+442079460958`; missing-prefix and extension inputs are rejected. | **PASS** — both normalized strings and both rejections matched. |
| VAL-03 | FR-3, NFR-8 | `GuestDetailsValidatorTest.normalizesCnicsAndRejectsMalformedOrPlaceholderIdentityNumbers` — formatted and unformatted CNIC/B-Form values, malformed prefix/separators, placeholder ID. | Valid IDs format/normalize consistently; malformed and placeholder values are rejected. | **PASS** — expected normalized forms and three exception assertions passed. |
| VAL-04 | FR-3, FR-8, NFR-8 | `GuestDetailsValidatorTest.requiresPassportForInternationalGuestsAndKeepsPassportFormatsFlexible` — international guest with passport, domestic-ID search normalization, and international guest with CNIC. | International phone and passport are normalized/preserved; category/type remain correct; CNIC is rejected for an international guest. | **PASS** — all object-field, search-normalization, and exception assertions passed. |

### 5.2 Application logs, console repository, and local persistence

| Test ID | Trace | Test method / scenario | Expected result | Actual result |
|---|---|---|---|---|
| LOG-01 | Ancillary | `ApplicationLogRepositoryTest.createsTimestampedSessionLogWithoutEntryLimitOrNumberedRollovers` — begin a fixed-time session and append 105 actions. | One timestamp-named log; header plus 105 entries; action fields and complete readback are present; no numbered rollover. | **PASS** — one log and 106 lines were observed, including expected fields and complete readback. |
| LOG-02 | Ancillary | `ApplicationLogRepositoryTest.createsADistinctTimestampNameForEachLaunchEvenAtTheSameClockInstant` — start two repositories at the same fixed instant. | Each launch gets a distinct file despite identical clock time. | **PASS** — distinct paths and two files were asserted. |
| CON-01 | NFR-1, Ancillary | `ConsoleRepositoryTest.defaultAuthenticationIsCaseSensitiveAndReplacementIsHashed` — verify default passcode case sensitivity, replace it, clear the input array, and inspect stored properties. | Exact default accepted, lowercase rejected; replacement accepted and old one rejected; plaintext replacement absent from file. | **PASS** — all password checks passed and plaintext was absent. |
| CON-02 | Ancillary | `ConsoleRepositoryTest.auditLogsRollOverAfterOneHundredIncidents` — append 101 incidents at fixed time. | First file has 100 entries, second has one, timestamps and latest-log reading are correct. | **PASS** — 100/1 split, formatted prefix, and latest-log content matched. |
| STO-01 | FR-1, FR-2, FR-3, FR-4, FR-11, FR-12, NFR-1, NFR-2, NFR-5, NFR-8 | `LocalStorageTest.accountsAndEncryptedHotelRecordsSurviveASecondLogin` — create administrator, store occupied and completed stays, invoice and reload as receptionist; verify credentials/roles, referral-key rotation, file confidentiality, tamper detection. | Account and stay state persist; invoice values remain correct; passwords/keys and guest name are not plaintext in the checked files; wrong referral key and tampered ciphertext are rejected; rotated key invalidates old key. | **PASS** — all state/value, authorization, confidentiality, rotation, and tamper-detection assertions passed. |
| STO-02 | FR-3, FR-11, NFR-2 | `LocalStorageTest.guestMetadataRoundTripsAndMissingLegacyMetadataDefaultsToUnknown` — persist an international guest and a simulated legacy record with absent category/type metadata. | International metadata round-trips; legacy record receives `UNKNOWN` category/type defaults. | **PASS** — international fields and both legacy defaults matched. |
| STO-03 | FR-1, FR-12, NFR-5 | `LocalStorageTest.failedInitialHotelSetupCanRemoveOnlyItsOwnAdministratorRegistry` — roll back the first administrator and retry setup. | Account registry is removed after rollback and a subsequent setup succeeds. | **PASS** — unconfigured state and successful retry were asserted. |
| STO-04 | FR-12 | `LocalStorageTest.invalidAccountCountIsReportedAsPersistenceFailure` — load properties with `account.count=0`. | Malformed account state raises `PersistenceException`. | **PASS** — expected persistence exception was observed. |

### 5.3 Developer-console command behavior and authorization

| Test ID | Trace | Test method / scenario | Expected result | Actual result |
|---|---|---|---|---|
| DEV-01 | Ancillary | `DeveloperConsoleServiceTest.resetIsAuditedBeforeExecutionAndNoChoiceIsLoggedAsAborted` — reject then accept confirmation. | Rejected reset is logged aborted and not run; accepted reset is logged before reset callback executes. | **PASS** — both audit outcomes and callback ordering were asserted. |
| DEV-02 | Ancillary | `DeveloperConsoleServiceTest.refkeyAndUnknownCommandsProduceVisibleResultsAndAuditEntries` — authenticate, request referral key, and submit unknown command. | Referral key and unknown-command response are visible and each action is audited. | **PASS** — expected outputs and audit entries were present. |
| DEV-03 | NFR-1, Ancillary | `DeveloperConsoleServiceTest.newpwordReplacesTheDefaultAndNeverWritesThePasscodeToTheAuditLog` — authenticate, request new passcode, set replacement. | Replacement works, default no longer works, and new passcode is not written to the incident log. | **PASS** — verification and absence-from-log checks passed. |
| DEV-04 | Ancillary | `DeveloperConsoleServiceTest.statusCommandReturnsApplicationStatusAndIsAudited` — execute `status` with a supplied status callback. | Status callback output is returned and both console/application audits are recorded. | **PASS** — returned status and both audits matched. |
| DEV-05 | Ancillary | `DeveloperConsoleServiceTest.statusRequiresAnActiveUserLogin` — execute without a user, then with a user. | No-login request prompts sign-in and does not call status provider; signed-in request calls it. | **PASS** — both output and callback invocation states matched. |
| DEV-06 | Ancillary | `DeveloperConsoleServiceTest.consolelogShowsTheLatestIncidentFileWithoutAHotelLogin` — authenticate developer console while no hotel user is signed in. | Latest incident log is displayed without requiring a hotel login. | **PASS** — expected heading and authentication/command log entries were present. |
| DEV-07 | Ancillary | `DeveloperConsoleServiceTest.actionlogRequiresAnActiveAdministratorAndReadsOnlyAfterAuthorization` — attempt without user, as receptionist, then as administrator. | Only administrator request reads and displays application log. | **PASS** — log provider had zero calls before authorization and exactly one after. |
| DEV-08 | Ancillary | `DeveloperConsoleServiceTest.refkeyRequiresSignInBeforeRevealingAnActiveKey` — request active key while signed out, then signed in. | Key is withheld before sign-in and revealed after sign-in. | **PASS** — both outputs matched. |
| DEV-09 | Ancillary | `DeveloperConsoleServiceTest.helpAndVersionUseTheCanonicalVersionAndDescribeLoginRequirements` — inspect version/help output and clear command result. | Version uses canonical prefix; help documents commands and access requirements; clear indicates output clearing. | **PASS** — version, help fragments, login requirements, and clear result assertions passed. |

### 5.4 Hotel service, room, checkout, and financial rules

| Test ID | Trace | Test method / scenario | Expected result | Actual result |
|---|---|---|---|---|
| HOT-01 | FR-3, FR-4, FR-5, NFR-5, NFR-8 | `HotelServiceTest.sameDayCheckoutChargesOneNightAndKeepsTheCompletedStay` — check in and check out on the same date with laundry add-on. | Minimum one billable night; total Rs. 2,500; room becomes available; completed stay and revenue retained. | **PASS** — nights, total, room state, checkout date, and revenue matched. |
| HOT-02 | FR-4; adjacent evidence for FR-6 | `HotelServiceTest.invoicePreviewSupportsCustomExpensesAndDiscountsWithoutCheckingOut` — reject a receptionist 26% discount without approval; preview 30% with custom expense; then finalize with administrator approval. | Unauthorized discount is rejected; preview subtotal Rs. 4,200, discount Rs. 1,260, total Rs. 2,940 without state mutation; approval permits checkout and posts revenue. | **PASS** — calculations, pre-finalization state, rejection, and approved finalization matched. |
| HOT-03 | Ancillary | `HotelServiceTest.fullAdministratorDiscountCannotCreateNegativeRevenue` — administrator applies 100% discount. | Invoice total and resulting revenue are zero, never negative. | **PASS** — zero total and zero revenue asserted. |
| HOT-04 | FR-4, FR-11, NFR-5, NFR-8 | `HotelServiceTest.failedCheckoutSaveCanRestoreTheActiveStayAndRevenue` — finalize checkout, then invoke rollback. | Stay becomes active again, room occupied, and posted revenue removed. | **PASS** — all rollback state assertions passed. |
| HOT-05 | FR-3, FR-4, FR-7, NFR-5, NFR-8 | `HotelServiceTest.occupiedAndMaintenanceRoomsCannotBeDoubleBookedOrCheckedOutInThePast` — attempt duplicate guest check-in, past checkout, maintenance on occupied room; maintain room 52 and check in again. | Duplicate active identity, past date, and maintenance conflict are rejected; maintenance room is skipped and room 53 is assigned. | **PASS** — expected exceptions and room status/assignment matched. |
| HOT-06 | FR-8, NFR-8 | `HotelServiceTest.guestDirectoryFindsPastVisitsByPartialNameAndExactIdentification` — complete a stay and search history. | Partial name and normalized exact ID each find the completed stay and its checkout date. | **PASS** — both searches returned the expected record. |
| HOT-07 | FR-3, FR-11, FR-12, NFR-5, NFR-8 | `HotelServiceTest.failedPersistenceRollsBackCheckInAndRevenueState` — make persistence callback throw during check-in operation. | Exception propagates and room, current stay, history, and revenue are rolled back. | **PASS** — expected failure and all restored-state assertions passed. |
| HOT-08 | FR-10 | `HotelServiceTest.financialSummaryUsesRevenueFromRequestedCheckoutMonth` — stays cross September/October and both check out in October. | Total revenue is Rs. 6,000 and month summary attributes all Rs. 6,000 to October, none to September. | **PASS** — total and month-specific revenue matched. |

### 5.5 Performance reporting, version consistency, and invoice formatting

| Test ID | Trace | Test method / scenario | Expected result | Actual result |
|---|---|---|---|---|
| PERF-01 | Ancillary | `PerformanceServiceTest.weeklyReportsUseMondayBoundariesAndSeparateCheckInsFromInvoices` — record Sunday and Monday activity around week boundary; generate report. | Monday begins a new reporting week; check-ins and invoices are separate; report period and branding/logo are correct. | **PASS** — counters, `2026-11-30` through `2026-12-06` period, Markdown branding, and copied logo bytes matched. |
| PERF-02 | Ancillary | `PerformanceServiceTest.monthRolloverWritesTheLastActiveMonthOnceBeforeMarkingItReported` — record November activity and process rollover on December 1, then again December 2. | November report contains activity and generation time; first rollover reports November, second does not duplicate it. | **PASS** — report content and one-time rollover assertions passed. |
| PERF-03 | Ancillary | `PerformanceServiceTest.weeklyReceptionistListRequiresAnActionInTheCurrentWeek` — compare active receptionist, inactive receptionist, and administrator. | Only receptionist with current-week activity is listed. | **PASS** — returned account list matched exactly. |
| PERF-04 | Ancillary | `PerformanceServiceTest.resetRemovesGeneratedReportsButLeavesUnrelatedDocumentsAlone` — create generated report, logo, and unrelated Markdown file. | Generated artifacts are removed; unrelated file remains. | **PASS** — both removal and preservation assertions passed. |
| PERF-05 | Ancillary | `PerformanceServiceTest.markdownReportBrandingFallsBackToAsciiWhenLogoResourceIsUnavailable` — build branding header without a logo resource. | Fallback notice and ASCII branding are included, with no image link. | **PASS** — all fallback-content assertions passed. |
| VER-01 | NFR-6 | `ApplicationVersionTest.manifestVersionMatchesMavenProjectVersion` — parse Maven project version and compare to application manifest. | Manifest and project versions are equal. | **PASS** — version equality assertion passed. |
| INV-01 | FR-4, Ancillary | `InvoiceFormatterTest.includesReferenceUserTimestampItemizationAndNotRequiredApproval` — format a 10% receptionist invoice. | Branded invoice includes stay-derived reference, user, timestamp, line item, subtotal, discount, total, and “Not required” approval. | **PASS** — every checked field and amount (Rs. 5,100.00 subtotal, Rs. 510.00 discount, Rs. 4,590.00 total) appeared. |
| INV-02 | FR-4, Ancillary | `InvoiceFormatterTest.includesVerifiedApproverAndRejectsMissingApprovalForHighReceptionistDiscount` — format a 30% receptionist discount with and without verified administrator approval. | Verified approver is attributed; missing approval is rejected. | **PASS** — approver attribution and missing-approval exception matched. |

## 6. Valid/invalid input and boundary-value analysis

This section reports boundaries actually exercised by the JUnit suite and contrasts them with Phase-I limits that have no direct test. “Not tested” is not evidence that invalid data is accepted; it means the behavior is not established by this execution.

| Requirement / dimension | Tested valid values or boundary | Tested invalid values or transition | Coverage and remaining boundary |
|---|---|---|---|
| FR-1 username | None of the 3-character or 32-character limits is tested. | Invalid character, 2-character, and 33-character usernames are not tested. | Add minimum, maximum, and just-outside values, plus allowed punctuation. |
| FR-1 password/confirmation | Valid passwords used in setup and registration are longer than 8 characters. | No 7/8-character boundary or mismatched-confirmation case. | Minimum length and confirmation behavior remain unverified. |
| FR-2 username uniqueness | Registration of another account is demonstrated. | Duplicate username registration is not tested. | Add exact collision and case-sensitivity policy cases. |
| FR-2 authentication/referral | Correct login and valid key registration are demonstrated. | Bad administrator credential and invalid/old referral keys are rejected. | General incorrect login username/password combinations and locked/edge states are not exhaustively tested. |
| FR-3 domestic phone | Local, `+92`, `0092`, and bare country-code forms normalize to `03001234567`. | Landline and placeholder-like mobile strings are rejected. | Country/prefix and length-adjacent values remain incomplete. |
| FR-3 international phone | `+44` and `0044` forms normalize to `+442079460958`. | Missing country code and extension suffix are rejected. | No full international digit-length boundary suite. |
| FR-3 domestic ID / passport | Formatted/unformatted CNIC and B-Form normalize; flexible passport value is preserved. | Invalid CNIC prefix/separators, placeholder ID, and CNIC for an international guest are rejected. | Valid CNIC edge ranges and international passport minimum/maximum content are not specified by tests. |
| FR-3 duplicate active guest | A second check-in with the same ID while the first stay is active is rejected. | N/A | Duplicate-identity conflict is exercised; behavior after checkout is not specifically tested. |
| FR-4 checkout dates | Same-day checkout counts as one night; later checkout totals are asserted. | Checkout before arrival is rejected. | Same-day and past-date boundaries covered; no maximum stay or invalid-room boundary. |
| FR-5 add-ons | Laundry is added to the same-day invoice; custom “Room service” line is included in another preview. | Duplicate-selection handling is not tested. | The price of each fixed meal/laundry/transfer option and duplicate suppression remain unverified. |
| FR-7 inventory | Available room assigned; after room 52 is placed in maintenance, room 53 is selected. | Occupied room cannot be put into maintenance; duplicate active guest check-in is rejected. | 50/30/20 exact inventory totals, first/last room boundaries, and all-rooms-unavailable behavior are not tested. |
| FR-8 empty search | Partial name and exact normalized ID against completed history are tested. | Empty query behavior is not tested. | No test ensures empty search produces no broad results or covers active-stay ID lookup. |
| FR-9 staff values | None. | Negative/zero headcount and salary boundaries not tested. | Payroll recalculation and input bounds have no direct test evidence. |
| FR-10 financial values | Monthly gross revenue is assigned to October based on checkout date. | Expense, rate, payroll, net-income, or deficit boundaries are not tested. | Financial-management boundary analysis is outstanding. |
| FR-11/12 persistence | Valid save/load and legacy metadata round-trip; failed setup rollback is exercised. | Malformed account count and modified encrypted bytes are rejected. | Missing hotel-state handling, file size maximum, and write interruption/atomic replacement boundaries are not tested. |
| NFR-1/2 secret and integrity data | Account/referral secrets and guest content are absent from selected plaintext checks; encrypted state is saved and loaded. | Tampered encrypted bytes are rejected. | Tests do not inspect PBKDF2 parameters, AES-GCM markers/version, allowed deserialization types, 100-room invariant, or in-memory key clearing. |
| Ancillary log capacity | Application log stores 105 actions without numbered rollover. | Console log rolls after 100 entries: 100 in file 1 and one in file 2 for 101 incidents. | These are tests of ancillary logging behavior, not stated FR/NFR acceptance criteria. |
| Ancillary reporting period/logo | Sunday/Monday boundary and November/December rollover are deterministic; bundled and missing-logo paths are tested. | Repeated rollover does not produce another report. | No leap-year or timezone/DST boundary tests. |
| NFR-7 performance/file size | None. | None. | No timing measurement for 100 rooms or loading a 20 MB file. |

## 7. Object interactions and business-rule verification

The following interactions have automated evidence:

- **Account service ↔ account repository ↔ encrypted hotel repository:** account setup, referral-key issuance/rotation, registration and login are combined with hotel-state persistence and a later load.
- **Hotel service ↔ room/stay/invoice model:** check-in, room occupancy, invoice preview, checkout, revenue and history are checked as related state changes.
- **Checkout ↔ authorization:** receptionist discount limits and verified administrator approval are exercised in service and invoice-formatting tests.
- **Service ↔ persistence failure:** failed check-in persistence restores room/history/revenue; checkout rollback restores the active stay and room state.
- **Developer console ↔ repositories/callbacks:** incident logging, confirmation ordering, password replacement, login requirements, administrator-only action-log reading, and audit callbacks are asserted.
- **Performance service ↔ repository/filesystem:** activity is recorded, grouped by reporting periods, exported to Markdown, and used for one-time month rollover.
- **Invoice formatter ↔ stay/account approval data:** invoice references, active user, generation timestamp, itemization, discount amounts, and approver attribution are verified.
- **Model/input validation ↔ guest workflows:** domestic/international guest metadata and normalization rules are checked, including serialized legacy metadata behavior.

These tests provide focused evidence of important object interactions, but they do not exercise the complete JavaFX event flow end to end.

## 8. Execution evidence

### 8.1 Fresh run summary

The following is a compact transcription of the Maven/Surefire output from the fresh run on **2026-12-22**:

```text
Command: .\mvnw.cmd test
Maven: 3.9.9
Building am-hotel-management-system 1.0
Compiling 52 source files with javac [debug release 25]
Compiling 10 test source files

Running com.amhotel.controller.ApplicationControllerTest   Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
Running com.amhotel.model.GuestDetailsValidatorTest        Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
Running com.amhotel.repository.ApplicationLogRepositoryTest Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
Running com.amhotel.repository.ConsoleRepositoryTest       Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
Running com.amhotel.repository.LocalStorageTest            Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
Running com.amhotel.service.DeveloperConsoleServiceTest    Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
Running com.amhotel.service.HotelServiceTest               Tests run: 8, Failures: 0, Errors: 0, Skipped: 0
Running com.amhotel.service.PerformanceServiceTest         Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
Running com.amhotel.util.ApplicationVersionTest            Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
Running com.amhotel.view.InvoiceFormatterTest              Tests run: 2, Failures: 0, Errors: 0, Skipped: 0

Results:
Tests run: 38, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
Total time: 38.273 s
Finished at: 2026-12-22T04:03:37+05:00
```

Maven emitted environment/dependency warnings concerning restricted native access in Jansi, a deprecated `sun.misc.Unsafe` call in Guava, and platform-default UTF-8 encoding. They did not prevent compilation or test execution. This report does not treat those warnings as test failures.

### 8.2 Persistent machine-readable and text evidence

Surefire wrote per-suite reports under `target/surefire-reports/`. The `.txt` files provide suite totals; the `TEST-*.xml` files provide machine-readable test execution details. These are generated build outputs and may be replaced by a later run.

Examples:

- `target/surefire-reports/com.amhotel.service.HotelServiceTest.txt`
- `target/surefire-reports/TEST-com.amhotel.service.HotelServiceTest.xml`
- `target/surefire-reports/com.amhotel.repository.LocalStorageTest.txt`
- `target/surefire-reports/TEST-com.amhotel.repository.LocalStorageTest.xml`

### 8.3 Screenshot/evidence limitations

No screenshots are included. The tests are command-line JUnit tests, not a screenshot-based UI test suite. The command transcript above and Surefire reports are the available evidence of successful execution. Screenshots should only be added if the UI is separately run and captured; this report does not claim visual/manual verification.

## 9. Coverage limitations and recommended follow-up

1. **Complete FR-1/FR-2 validation tests.** Test username lengths 2/3/32/33 and allowed/disallowed characters; password lengths 7/8; mismatched confirmation; duplicate usernames; and wrong username/password sign-in.
2. **Complete FR-3/FR-4 cases.** Assert required-field validation and user-visible feedback, first-available assignment for each tier, missing/invalid-room checkout leaves state unchanged, and active identity behavior before and after checkout.
3. **Add FR-5/FR-6 tests.** Verify fixed prices for meals, laundry, and airport transfer; duplicate-selection suppression; invoice totals; and the administrator-only estimate using room nights and add-ons without changing revenue or completing the stay.
4. **Add FR-7/FR-8 acceptance tests.** Assert 50 Standard, 30 Deluxe, and 20 Luxury Suite rooms; matrix contents and role read-only/edit permissions; empty search behavior; active and completed ID lookups; and directory display fields.
5. **Add FR-9/FR-10 calculations.** Verify headcount/salary updates recalculate payroll, then cover room-rate changes, fixed/utility costs, gross revenue, total expenses, and positive/negative net income boundaries.
6. **Complete FR-11/FR-12 and NFR-1/NFR-2 integrity cases.** Test initial state has no sample stays, missing hotel data is never recreated, sign-out saves, user-facing error messages, file-size/version/format markers, 100-room invariant, object allowlisting, atomic replacement, and in-memory key clearing. Avoid asserting a particular cryptographic primitive solely from ciphertext outcomes; inspect configuration/test hooks for PBKDF2-HMAC-SHA256 and AES-GCM behavior.
7. **Add NFR-3/NFR-4/NFR-6/NFR-7 evidence.** Exercise JavaFX tabs and role-based visibility, validation feedback and PKR display; add architecture checks/review evidence for responsibility boundaries; run supported-platform launch checks; and benchmark the 100-room matrix, local searches/invoices, and 20 MB load target.
8. **Preserve and label submission evidence.** Archive the Maven output and Surefire XML/text reports. If academic marking requires screenshots, capture actual application screens separately and associate each with a test ID/date; do not treat this command-line suite as screenshot evidence.
9. **Avoid overclaiming security.** Current assertions demonstrate selected secret non-disclosure and corruption detection, not cryptographic conformance, penetration resistance, or a complete security audit.

## 10. Overall conclusion

For the current automated test inventory, the system passed all **38 of 38** test methods in the fresh Maven run. Against the supplied Phase-I requirements, the suite directly demonstrates selected guest validation, booking/checkout reliability rules, limited add-on inclusion, guest-history search, account/persistence interactions, encrypted-data tamper rejection, and the specific NFR-8 testability cases. FR-1 through FR-4, FR-7 through FR-8, and FR-10 through FR-12 remain only partially evidenced; FR-5 has limited evidence, while FR-6 and FR-9 and NFR-3, NFR-4, and NFR-7 lack direct tests. NFR-1, NFR-2, NFR-5, and NFR-6 are partially evidenced.

This is a positive automated component/integration test result, not evidence that every Phase-I requirement is satisfied or that the graphical application has passed end-to-end acceptance. The traceability IDs now match the supplied Phase-I numbering; final academic acceptance should be based on closing the listed functional, usability, performance, portability, and data-integrity test gaps as required by the course rubric.
