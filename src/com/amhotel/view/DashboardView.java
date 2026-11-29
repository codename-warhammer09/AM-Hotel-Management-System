package com.amhotel.view;

import com.amhotel.model.Department;
import com.amhotel.model.FinancialSummary;
import com.amhotel.model.HotelState;
import com.amhotel.model.Invoice;
import com.amhotel.model.Room;
import com.amhotel.model.RoomStatus;
import com.amhotel.model.StaffDepartment;
import com.amhotel.model.Stay;
import com.amhotel.model.UserRole;
import com.amhotel.service.AddOnService;
import com.amhotel.service.AccountSummary;
import com.amhotel.service.GuestDirectoryService;
import com.amhotel.service.HotelService;
import com.amhotel.service.PerformanceService;
import com.amhotel.service.PerformanceService.PerformanceRow;
import com.amhotel.service.Session;
import com.amhotel.repository.PerformanceRepository.Action;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.Consumer;

/**
 * Desk and administrator workspaces; administrative tabs stay out of receptionist sessions.
 */
public final class DashboardView extends BorderPane {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final HotelState hotel;
    private final Session session;
    private final Runnable save;
    private final Runnable logOut;
    private final Supplier<String> rotateReferralKey;
    private final Consumer<Action> recordActivity;
    private final PerformanceService performanceService;
    private final Supplier<List<AccountSummary>> accountSummaries;
    private final HotelService hotelService;
    private final GuestDirectoryService directory;
    private final GridPane roomGrid = new GridPane();
    private final Label roomSummary = new Label();
    private final TextArea invoiceOutput = new TextArea();
    private final TableView<Stay> guestTable = new TableView<>();
    private final TextField searchTerm = new TextField();
    private final ComboBox<String> searchMode = new ComboBox<>();
    private final Label financeSummary = new Label();
    private final TextField fixedExpenses = new TextField();
    private final TextField utilityExpenses = new TextField();
    private final Map<Department, TextField> headcounts = new EnumMap<>(Department.class);
    private final Map<Department, TextField> salaries = new EnumMap<>(Department.class);
    private final Map<Department, Label> payrollLabels = new EnumMap<>(Department.class);
    private final ComboBox<String> rateType = new ComboBox<>();
    private final TextField nightlyRate = new TextField();
    private TableView<PerformanceRow> performanceTable;
    private TableView<AccountSummary> activeReceptionistTable;
    private Label performancePeriod;

    public DashboardView(HotelState hotel, Session session, Runnable save, Runnable logOut,
                         Supplier<String> rotateReferralKey, Consumer<Action> recordActivity,
                         PerformanceService performanceService,
                         Supplier<List<AccountSummary>> accountSummaries) {
        this.hotel = hotel;
        this.session = session;
        this.save = save;
        this.logOut = logOut;
        this.rotateReferralKey = rotateReferralKey;
        this.recordActivity = recordActivity;
        this.performanceService = performanceService;
        this.accountSummaries = accountSummaries;
        hotelService = new HotelService(hotel);
        directory = new GuestDirectoryService(hotel);

        setPadding(new Insets(18));
        setStyle("-fx-background-color: #f3f5f8;");
        setTop(buildHeader());
        setCenter(buildTabs());
        refreshRoomMatrix();
        refreshGuestTable(hotel.getStayHistory());
        refreshFinance();
    }

    private Node buildHeader() {
        Label title = new Label("AM HOTEL MANAGEMENT SYSTEM");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #17324d;");
        String roleName = session.getRole() == UserRole.ADMINISTRATOR ? "Administrator" : "Receptionist";
        Label signedIn = new Label("Signed in as " + session.getUsername() + "  ·  " + roleName);
        signedIn.setStyle("-fx-text-fill: #526579;");
        Button logout = new Button("Sign out");
        logout.setOnAction(event -> logOut.run());
        HBox right = new HBox(14, signedIn, logout);
        right.setAlignment(Pos.CENTER_RIGHT);
        HBox header = new HBox(title, right);
        HBox.setHgrow(right, Priority.ALWAYS);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(0, 0, 18, 0));
        return header;
    }

    private TabPane buildTabs() {
        TabPane tabs = new TabPane();
        tabs.getTabs().add(tab("Front Desk", buildFrontDesk()));
        tabs.getTabs().add(tab("Room Matrix", buildRoomMatrix()));
        tabs.getTabs().add(tab("Guest Directory", buildGuestDirectory()));
        if (session.getRole() == UserRole.ADMINISTRATOR) {
            tabs.getTabs().add(tab("Staff", buildStaffManagement()));
            tabs.getTabs().add(tab("Finance & Rates", buildFinance()));
            tabs.getTabs().add(tab("User Performance", buildUserPerformance()));
        }
        return tabs;
    }

    private VBox buildFrontDesk() {
        ComboBox<String> roomType = new ComboBox<>();
        roomType.getItems().setAll("Standard", "Deluxe", "Luxury Suite");
        roomType.setValue("Standard");
        DatePicker checkInDate = new DatePicker(LocalDate.now());
        TextField guestName = new TextField();
        TextField contact = new TextField();
        TextField identification = new TextField();
        GridPane checkInForm = formGrid(
                new String[]{"Preferred room", "Check-in date", "Guest full name", "Contact number", "ID / passport"},
                new Node[]{roomType, checkInDate, guestName, contact, identification});
        Button checkIn = primaryButton("Check in guest");
        checkIn.setOnAction(event -> perform(() -> {
            Stay stay = hotelService.checkIn(roomType.getValue(),
                    new com.amhotel.model.Guest(guestName.getText(), contact.getText(), identification.getText()),
                    checkInDate.getValue());
            recordActivity.accept(Action.CHECK_IN);
            save.run();
            invoiceOutput.setText("Check-in complete. " + stay.getGuest().getFullName()
                    + " is assigned to Room " + stay.getRoomNumber() + " (" + roomType.getValue() + ").");
            guestName.clear();
            contact.clear();
            identification.clear();
            refreshRoomMatrix();
            refreshGuestTable(hotel.getStayHistory());
            refreshUserPerformance();
        }));

        TextField roomNumber = new TextField();
        roomNumber.setPromptText("Room number (1-100)");
        DatePicker checkOutDate = new DatePicker(LocalDate.now());
        HBox addOnChoices = addOnChoices();
        GridPane checkOutForm = formGrid(
                new String[]{"Room to check out", "Check-out date"},
                new Node[]{roomNumber, checkOutDate});
        Button checkOut = primaryButton("Check out and prepare invoice");
        checkOut.setOnAction(event -> perform(() -> {
            int number = parseInt(roomNumber.getText(), "Room number");
            Invoice invoice = hotelService.checkOut(number, checkOutDate.getValue(), selectedAddOns(addOnChoices));
            Stay stay = hotel.getStayHistory().stream()
                    .filter(candidate -> candidate.getRoomNumber() == number
                            && candidate.getCheckOutDate() != null
                            && candidate.getInvoice() == invoice)
                    .findFirst().orElseThrow();
            recordActivity.accept(Action.INVOICE_GENERATED);
            save.run();
            invoiceOutput.setText(formatInvoice(stay));
            roomNumber.clear();
            refreshRoomMatrix();
            refreshGuestTable(hotel.getStayHistory());
            refreshFinance();
            refreshUserPerformance();
        }));

        invoiceOutput.setEditable(false);
        invoiceOutput.setWrapText(true);
        invoiceOutput.setPrefRowCount(7);
        VBox checkInCard = card("Guest check-in", checkInForm, checkIn);
        VBox checkOutCard = card("Guest check-out", checkOutForm,
                new Label("Optional add-on services"), addOnChoices, checkOut);
        VBox outputCard = card("Latest invoice or desk update", invoiceOutput);
        VBox content = new VBox(16, checkInCard, checkOutCard, outputCard);
        content.setPadding(new Insets(18));
        return content;
    }

    private Node buildRoomMatrix() {
        roomGrid.setHgap(7);
        roomGrid.setVgap(7);
        roomGrid.setPadding(new Insets(12, 0, 16, 0));
        roomSummary.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #17324d;");
        Label help = new Label(session.getRole() == UserRole.ADMINISTRATOR
                ? "Select an available room to place it into maintenance, or restore a maintenance room."
                : "Select a room to view its current details.");
        VBox content = new VBox(10, help, roomGrid, roomSummary);
        content.setPadding(new Insets(18));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        return scroll;
    }

    private Node buildGuestDirectory() {
        searchMode.getItems().setAll("Name contains", "Exact ID / passport");
        searchMode.setValue("Name contains");
        searchTerm.setPromptText("Enter a name or identification number");
        Button search = new Button("Search");
        search.setOnAction(event -> runGuestSearch());
        searchTerm.setOnAction(event -> runGuestSearch());
        HBox searchBar = new HBox(10, searchMode, searchTerm, search);
        HBox.setHgrow(searchTerm, Priority.ALWAYS);
        configureGuestTable();
        VBox content = new VBox(14, searchBar, guestTable);
        VBox.setVgrow(guestTable, Priority.ALWAYS);
        content.setPadding(new Insets(18));
        return content;
    }

    private Node buildStaffManagement() {
        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(12);
        grid.addRow(0, new Label("Department"), new Label("Active count"),
                new Label("Monthly salary per person"), new Label("Monthly payroll"));
        int row = 1;
        for (Department department : Department.values()) {
            StaffDepartment staff = hotel.getDepartments().get(department);
            TextField count = new TextField(Integer.toString(staff.getHeadcount()));
            TextField salary = new TextField(formatMoney(staff.getMonthlySalary()));
            Label payroll = new Label(formatMoney(staff.getMonthlyPayroll()));
            headcounts.put(department, count);
            salaries.put(department, salary);
            payrollLabels.put(department, payroll);
            count.setPrefColumnCount(8);
            salary.setPrefColumnCount(12);
            grid.addRow(row++, new Label(department.getDisplayName()), count, salary, payroll);
        }
        Button update = primaryButton("Update staff metrics");
        update.setOnAction(event -> perform(() -> {
            Map<Department, Integer> newHeadcounts = new EnumMap<>(Department.class);
            Map<Department, Double> newSalaries = new EnumMap<>(Department.class);
            for (Department department : Department.values()) {
                int count = parseInt(headcounts.get(department).getText(), "Staff count");
                if (count < 0) {
                    throw new IllegalArgumentException("Staff count cannot be negative.");
                }
                newHeadcounts.put(department, count);
                newSalaries.put(department, parseMoney(salaries.get(department).getText(), "Monthly salary"));
            }
            for (Department department : Department.values()) {
                hotelService.updateDepartment(department, newHeadcounts.get(department), newSalaries.get(department));
                payrollLabels.get(department).setText(formatMoney(
                        hotel.getDepartments().get(department).getMonthlyPayroll()));
            }
            save.run();
            refreshFinance();
        }));
        Label note = new Label("Payroll is calculated automatically from each department's count and monthly rate.");
        VBox content = new VBox(18, grid, update, note);
        content.setPadding(new Insets(22));
        return content;
    }

    private Node buildFinance() {
        Label summary = financeSummary;
        summary.setWrapText(true);
        summary.setStyle("-fx-font-size: 14px; -fx-text-fill: #17324d;");
        fixedExpenses.setText(formatMoney(hotel.getFixedExpenses()));
        utilityExpenses.setText(formatMoney(hotel.getUtilityExpenses()));
        GridPane expenseForm = formGrid(
                new String[]{"Fixed rent and maintenance (Rs.)", "Utility expenses (Rs.)"},
                new Node[]{fixedExpenses, utilityExpenses});
        Button updateExpenses = primaryButton("Update operating costs");
        updateExpenses.setOnAction(event -> perform(() -> {
            double fixed = parseMoney(fixedExpenses.getText(), "Fixed expenses");
            double utilities = parseMoney(utilityExpenses.getText(), "Utility expenses");
            hotel.setFixedExpenses(fixed);
            hotel.setUtilityExpenses(utilities);
            save.run();
            refreshFinance();
        }));

        rateType.getItems().setAll("Standard", "Deluxe", "Luxury Suite");
        rateType.setValue("Standard");
        rateType.setOnAction(event -> updateRateField());
        updateRateField();
        GridPane rateForm = formGrid(new String[]{"Room tier", "Rate per night (Rs.)"},
                new Node[]{rateType, nightlyRate});
        Button updateRate = primaryButton("Update tier price");
        updateRate.setOnAction(event -> perform(() -> {
            hotelService.setRateForType(rateType.getValue(), parseMoney(nightlyRate.getText(), "Nightly rate"));
            save.run();
            refreshRoomMatrix();
            updateRateField();
        }));

        Button rotateKey = new Button("Rotate account referral key");
        rotateKey.setOnAction(event -> perform(() -> {
            String newKey = rotateReferralKey.get();
            ReferralKeyNotice.show("New referral key", "The previous key no longer works", newKey);
        }));

        TextField estimateRoom = new TextField();
        estimateRoom.setPromptText("Room number");
        TextField estimateNights = new TextField();
        estimateNights.setPromptText("Nights");
        HBox estimateForm = new HBox(10, estimateRoom, estimateNights);
        HBox estimateAddOns = addOnChoices();
        Button estimate = new Button("Estimate interim invoice");
        estimate.setOnAction(event -> perform(() -> {
            Invoice invoice = hotelService.estimateInvoice(parseInt(estimateRoom.getText(), "Room number"),
                    parseInt(estimateNights.getText(), "Number of nights"), selectedAddOns(estimateAddOns));
            invoiceOutput.setText("Interim estimate: " + invoice.getNights() + " night(s), room charges Rs. "
                    + formatMoney(invoice.getRoomCharges()) + ", add-ons Rs. "
                    + formatMoney(invoice.getTotal() - invoice.getRoomCharges()) + ", total Rs. "
                    + formatMoney(invoice.getTotal()));
            estimateAddOns.getChildren().stream().filter(CheckBox.class::isInstance)
                    .map(CheckBox.class::cast).forEach(checkBox -> checkBox.setSelected(false));
        }));
        VBox content = new VBox(16,
                card("Profit and loss overview", summary),
                card("Operating costs", expenseForm, updateExpenses),
                card("Room tier prices", rateForm, updateRate),
                card("Account access", new Label("A new key invalidates the previous referral key."),
                        rotateKey),
                card("Interim bill estimator", estimateForm, estimateAddOns, estimate, invoiceOutput));
        content.setPadding(new Insets(18));
        return new ScrollPane(content);
    }

    private Node buildUserPerformance() {
        performanceTable = new TableView<>();
        TableColumn<PerformanceRow, String> serial = new TableColumn<>("Serial");
        serial.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                Integer.toString(cell.getValue().serialNumber())));
        TableColumn<PerformanceRow, String> username = new TableColumn<>("Username");
        username.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().username()));
        TableColumn<PerformanceRow, String> role = new TableColumn<>("Role");
        role.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().role() == UserRole.ADMINISTRATOR ? "Administrator" : "Receptionist"));
        TableColumn<PerformanceRow, String> checkIns = new TableColumn<>("Guests checked in");
        checkIns.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                Integer.toString(cell.getValue().checkIns())));
        TableColumn<PerformanceRow, String> invoices = new TableColumn<>("Invoices generated");
        invoices.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                Integer.toString(cell.getValue().invoices())));
        performanceTable.getColumns().setAll(List.of(serial, username, role, checkIns, invoices));
        performanceTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        activeReceptionistTable = new TableView<>();
        TableColumn<AccountSummary, String> receptionistSerial = new TableColumn<>("Serial");
        receptionistSerial.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                Integer.toString(cell.getValue().serialNumber())));
        TableColumn<AccountSummary, String> receptionistUsername = new TableColumn<>("Username");
        receptionistUsername.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().username()));
        activeReceptionistTable.getColumns().setAll(List.of(receptionistSerial, receptionistUsername));
        activeReceptionistTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        performancePeriod = new Label();
        Button export = primaryButton("Export this week's report (.md)");
        export.setOnAction(event -> perform(() -> {
            var report = performanceService.generateWeeklyReport(accountSummaries.get(), LocalDateTime.now());
            information("Performance report created", report.toString());
        }));
        refreshUserPerformance();
        VBox content = new VBox(14,
                performancePeriod,
                card("User performance for the current week", performanceTable, export),
                card("Active receptionists", activeReceptionistTable));
        content.setPadding(new Insets(18));
        return content;
    }

    private void refreshUserPerformance() {
        if (performanceTable == null || activeReceptionistTable == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDate weekStart = now.toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<AccountSummary> accounts = accountSummaries.get();
        performanceTable.getItems().setAll(performanceService.getCurrentWeekRows(accounts, now));
        activeReceptionistTable.getItems().setAll(
                performanceService.getActiveReceptionistsForCurrentWeek(accounts, now));
        performancePeriod.setText("Week of " + DATE_FORMAT.format(weekStart)
                + " (Monday–Sunday). Counts include successful check-ins and completed invoices.");
    }

    private HBox addOnChoices() {
        HBox choices = new HBox(12);
        for (AddOnService service : AddOnService.values()) {
            CheckBox checkBox = new CheckBox(service.toString());
            checkBox.setUserData(service);
            choices.getChildren().add(checkBox);
        }
        return choices;
    }

    private List<AddOnService> selectedAddOns(HBox choices) {
        List<AddOnService> selected = new ArrayList<>();
        for (Node node : choices.getChildren()) {
            if (node instanceof CheckBox checkBox && checkBox.isSelected()) {
                selected.add((AddOnService) checkBox.getUserData());
            }
        }
        return selected;
    }

    private void configureGuestTable() {
        TableColumn<Stay, String> guest = new TableColumn<>("Guest");
        guest.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().getGuest().getFullName()));
        TableColumn<Stay, String> room = new TableColumn<>("Room");
        room.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                Integer.toString(cell.getValue().getRoomNumber())));
        TableColumn<Stay, String> identification = new TableColumn<>("ID / passport");
        identification.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getGuest().getIdentificationNumber()));
        TableColumn<Stay, String> contact = new TableColumn<>("Contact");
        contact.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getGuest().getContactNumber()));
        TableColumn<Stay, String> arrival = new TableColumn<>("Check-in");
        arrival.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                DATE_FORMAT.format(cell.getValue().getCheckInDate())));
        TableColumn<Stay, String> departure = new TableColumn<>("Check-out");
        departure.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getCheckOutDate() == null ? "Active"
                        : DATE_FORMAT.format(cell.getValue().getCheckOutDate())));
        TableColumn<Stay, String> total = new TableColumn<>("Invoice total");
        total.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getInvoice() == null ? "—" : "Rs. " + formatMoney(cell.getValue().getInvoice().getTotal())));
        guestTable.getColumns().setAll(List.of(guest, room, identification, contact, arrival, departure, total));
        guestTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
    }

    private void runGuestSearch() {
        if ("Exact ID / passport".equals(searchMode.getValue())) {
            refreshGuestTable(directory.searchByIdentification(searchTerm.getText()));
        } else {
            refreshGuestTable(directory.searchByName(searchTerm.getText()));
        }
    }

    private void refreshGuestTable(List<Stay> stays) {
        guestTable.getItems().setAll(stays);
    }

    private void refreshRoomMatrix() {
        roomGrid.getChildren().clear();
        roomGrid.add(roomTierHeading("STANDARD ROOMS  ·  Rs. " + tierRate("Standard") + " per night"), 0, 0, 10, 1);
        roomGrid.add(roomTierHeading("DELUXE ROOMS  ·  Rs. " + tierRate("Deluxe") + " per night"), 0, 6, 10, 1);
        roomGrid.add(roomTierHeading("LUXURY SUITES  ·  Rs. " + tierRate("Luxury Suite") + " per night"), 0, 10, 10, 1);
        for (Room room : hotel.getRooms()) {
            Button roomButton = new Button("R" + room.getRoomNumber());
            roomButton.setMinSize(74, 34);
            roomButton.setMaxWidth(Double.MAX_VALUE);
            roomButton.setStyle(roomColor(room.getStatus()));
            String description = "Room " + room.getRoomNumber() + " · " + room.getRoomType()
                    + " · " + room.getStatus() + " · Rs. " + formatMoney(room.getNightlyRate());
            if (room.getCurrentStay() != null) {
                description += " · " + room.getCurrentStay().getGuest().getFullName();
            }
            Tooltip.install(roomButton, new Tooltip(description));
            roomButton.setOnAction(event -> handleRoomSelection(room));
            int matrixRow = room.getRoomNumber() <= 50
                    ? 1 + (room.getRoomNumber() - 1) / 10
                    : room.getRoomNumber() <= 80
                    ? 7 + (room.getRoomNumber() - 51) / 10
                    : 11 + (room.getRoomNumber() - 81) / 10;
            roomGrid.add(roomButton, (room.getRoomNumber() - 1) % 10, matrixRow);
        }
        List<Integer> vacancy = hotelService.getVacancyCounts();
        int totalVacant = vacancy.stream().mapToInt(Integer::intValue).sum();
        long occupied = hotel.getRooms().stream().filter(room -> room.getStatus() == RoomStatus.OCCUPIED).count();
        long maintenance = hotel.getRooms().stream().filter(room -> room.getStatus() == RoomStatus.MAINTENANCE).count();
        roomSummary.setText("Available — Standard " + vacancy.get(0) + "/50 · Deluxe " + vacancy.get(1)
                + "/30 · Luxury Suites " + vacancy.get(2) + "/20 · Total " + totalVacant + "/100     Occupied " + occupied
                + "     Maintenance " + maintenance);
    }

    private static Label roomTierHeading(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-weight: bold; -fx-text-fill: #17324d; -fx-padding: 7 0 2 0;");
        return label;
    }

    private String tierRate(String type) {
        return formatMoney(hotel.getRooms().stream()
                .filter(room -> room.getRoomType().equalsIgnoreCase(type))
                .findFirst().orElseThrow().getNightlyRate());
    }

    private void handleRoomSelection(Room room) {
        if (session.getRole() != UserRole.ADMINISTRATOR || room.getStatus() == RoomStatus.OCCUPIED) {
            String guest = room.getCurrentStay() == null ? "" : "\nGuest: "
                    + room.getCurrentStay().getGuest().getFullName();
            information("Room " + room.getRoomNumber(),
                    room.getRoomType() + "\nStatus: " + room.getStatus() + "\nRate: Rs. "
                            + formatMoney(room.getNightlyRate()) + guest);
            return;
        }
        boolean currentlyMaintenance = room.getStatus() == RoomStatus.MAINTENANCE;
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Room status");
        confirmation.setHeaderText("Room " + room.getRoomNumber() + " is " + room.getStatus());
        confirmation.setContentText(currentlyMaintenance
                ? "Return this room to the available inventory?"
                : "Mark this room as unavailable for maintenance?");
        confirmation.showAndWait().filter(button -> button == javafx.scene.control.ButtonType.OK).ifPresent(button -> {
            perform(() -> {
                hotelService.setRoomInMaintenance(room.getRoomNumber(), !currentlyMaintenance);
                save.run();
                refreshRoomMatrix();
            });
        });
    }

    private void refreshFinance() {
        FinancialSummary summary = hotelService.getFinancialSummary();
        StringBuilder text = new StringBuilder("Room and service revenue: Rs. ")
                .append(formatMoney(summary.getGrossRevenue())).append("\nDepartment payroll:");
        summary.getPayrollByDepartment().forEach((department, amount) ->
                text.append("\n  ").append(department.getDisplayName()).append(": Rs. ").append(formatMoney(amount)));
        text.append("\nTotal monthly payroll: Rs. ").append(formatMoney(summary.getPayroll()))
                .append("\nFixed expenses: Rs. ")
                .append(formatMoney(summary.getFixedExpenses())).append("\nUtilities: Rs. ")
                .append(formatMoney(summary.getUtilityExpenses())).append("\nTotal expenses: Rs. ")
                .append(formatMoney(summary.getTotalExpenses())).append("\n")
                .append(summary.getNetIncome() >= 0 ? "Net income surplus: Rs. " : "Net operational deficit: Rs. ")
                .append(formatMoney(summary.getNetIncome()));
        financeSummary.setText(text.toString());
    }

    private void updateRateField() {
        if (rateType.getValue() == null) {
            return;
        }
        Room exemplar = hotel.getRooms().stream()
                .filter(room -> room.getRoomType().equalsIgnoreCase(rateType.getValue())
                        || "Luxury Suite".equals(rateType.getValue()) && "Luxury Suite".equals(room.getRoomType()))
                .findFirst().orElse(null);
        if (exemplar != null) {
            nightlyRate.setText(formatMoney(exemplar.getNightlyRate()));
        }
    }

    private String formatInvoice(Stay stay) {
        Invoice invoice = stay.getInvoice();
        StringBuilder result = new StringBuilder("AM HOTEL GROUP — GUEST INVOICE\n")
                .append("----------------------------------------------\n")
                .append("Guest: ").append(stay.getGuest().getFullName()).append('\n')
                .append("ID / passport: ").append(stay.getGuest().getIdentificationNumber()).append('\n')
                .append("Room: ").append(stay.getRoomNumber()).append(" (")
                .append(hotel.getRoom(stay.getRoomNumber()).getRoomType()).append(")\n")
                .append("Stay: ").append(invoice.getNights()).append(" night(s), ")
                .append(DATE_FORMAT.format(stay.getCheckInDate())).append(" to ")
                .append(DATE_FORMAT.format(stay.getCheckOutDate())).append("\n\n")
                .append("Room charges: Rs. ").append(formatMoney(invoice.getRoomCharges())).append('\n');
        invoice.getAddOns().forEach(line -> result.append(line.getDescription()).append(" x ")
                .append(line.getQuantity()).append(": Rs. ").append(formatMoney(line.getLineTotal())).append('\n'));
        return result.append("----------------------------------------------\nTOTAL DUE: Rs. ")
                .append(formatMoney(invoice.getTotal())).toString();
    }

    private static String roomColor(RoomStatus status) {
        return switch (status) {
            case AVAILABLE -> "-fx-background-color: #d7f0df; -fx-border-color: #70a883;";
            case OCCUPIED -> "-fx-background-color: #f7d9d7; -fx-border-color: #c97770;";
            case MAINTENANCE -> "-fx-background-color: #fff0c2; -fx-border-color: #c7a64d;";
        };
    }

    private static VBox card(String title, Node... content) {
        Label heading = new Label(title);
        heading.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #17324d;");
        List<Node> children = new ArrayList<>();
        children.add(heading);
        children.addAll(List.of(content));
        VBox card = new VBox(12);
        card.getChildren().setAll(children);
        card.setPadding(new Insets(16));
        card.setStyle("-fx-background-color: white; -fx-background-radius: 8px; "
                + "-fx-border-color: #d7e0e8; -fx-border-radius: 8px;");
        return card;
    }

    private static GridPane formGrid(String[] labels, Node[] controls) {
        GridPane grid = new GridPane();
        grid.setHgap(18);
        grid.setVgap(10);
        for (int row = 0; row < labels.length; row++) {
            Label label = new Label(labels[row]);
            controls[row].setStyle("-fx-pref-width: 290px;");
            grid.addRow(row, label, controls[row]);
        }
        return grid;
    }

    private static Tab tab(String title, Node content) {
        Tab tab = new Tab(title, content);
        tab.setClosable(false);
        return tab;
    }

    private static Button primaryButton(String text) {
        Button button = new Button(text);
        button.setStyle("-fx-background-color: #17324d; -fx-text-fill: white; -fx-font-weight: bold;");
        return button;
    }

    private static int parseInt(String value, String label) {
        try {
            return Integer.parseInt(value.trim());
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(label + " must be a whole number.");
        }
    }

    private static double parseMoney(String value, String label) {
        try {
            double amount = Double.parseDouble(value.trim().replace(",", ""));
            if (!Double.isFinite(amount) || amount < 0) {
                throw new NumberFormatException();
            }
            return amount;
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(label + " must be a valid non-negative amount.");
        }
    }

    private static String formatMoney(double amount) {
        return String.format(Locale.ROOT, "%,.2f", amount);
    }

    private static void information(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private static void perform(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Please check the details");
            alert.setHeaderText(ex.getMessage());
            alert.showAndWait();
        }
    }
}
