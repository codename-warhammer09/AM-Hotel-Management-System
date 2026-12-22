package com.amhotel.view;

import com.amhotel.model.Department;
import com.amhotel.model.FinancialSummary;
import com.amhotel.model.GuestCategory;
import com.amhotel.model.GuestDetailsValidator;
import com.amhotel.model.IdentificationType;
import com.amhotel.model.HotelState;
import com.amhotel.model.Invoice;
import com.amhotel.model.InvoiceLine;
import com.amhotel.model.Room;
import com.amhotel.model.RoomStatus;
import com.amhotel.model.StaffDepartment;
import com.amhotel.model.Stay;
import com.amhotel.model.UserRole;
import com.amhotel.service.AddOnService;
import com.amhotel.service.AccountService;
import com.amhotel.service.AccountSummary;
import com.amhotel.service.GuestDirectoryService;
import com.amhotel.service.HotelService;
import com.amhotel.service.PerformanceService;
import com.amhotel.service.PerformanceService.PerformanceRow;
import com.amhotel.service.Session;
import com.amhotel.repository.PerformanceRepository.Action;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.print.PageLayout;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.scene.text.TextFlow;
import javafx.stage.Screen;
import javafx.stage.Window;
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
import java.util.Arrays;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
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
    private final BiFunction<String, char[], AccountService.AdministratorApproval> authenticateAdministrator;
    private final BiConsumer<String, String> recordAudit;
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
        Supplier<String> rotateReferralKey, Consumer<Action> recordActivity, PerformanceService performanceService,
        Supplier<List<AccountSummary>> accountSummaries, BiFunction<String, char[], 
        AccountService.AdministratorApproval> authenticateAdministrator, BiConsumer<String, String> recordAudit)
    {
        this.hotel = hotel;
        this.session = session;
        this.save = save;
        this.logOut = logOut;
        this.rotateReferralKey = rotateReferralKey;
        this.recordActivity = recordActivity;
        this.performanceService = performanceService;
        this.accountSummaries = accountSummaries;
        this.authenticateAdministrator = authenticateAdministrator;
        this.recordAudit = recordAudit;
        hotelService = new HotelService(hotel);
        directory = new GuestDirectoryService(hotel);

        setPadding(new Insets(18));
        getStyleClass().add("dashboard-root");
        getStylesheets().add(getClass().getResource("/com/amhotel/view/css/dashboard.css").toExternalForm());
        setTop(buildHeader());
        setCenter(buildTabs());
        refreshRoomMatrix();
        refreshGuestTable(hotel.getStayHistory());
        refreshFinance();
    }

    private Node buildHeader() {
        Label title = new Label("AM HOTEL MANAGEMENT SYSTEM");
        title.getStyleClass().add("dashboard-title");
        
        String roleName = session.getRole() == UserRole.ADMINISTRATOR ? "Administrator" : "Receptionist";
        
        Label signedIn = new Label("Signed in as " + session.getUsername() + "  ·  " + roleName);
        signedIn.getStyleClass().add("dashboard-subtitle");
        
        Button logout = new Button("Sign out");
        logout.getStyleClass().add("white-button");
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
        tabs.getTabs().add(tab("Preferences", buildPreferences()));
        
        if (session.getRole() == UserRole.ADMINISTRATOR) {
            tabs.getTabs().add(tab("Staff", buildStaffManagement()));
            tabs.getTabs().add(tab("Finance & Rates", buildFinance()));
            tabs.getTabs().add(tab("User Performance", buildUserPerformance()));
        
        }
        return tabs;
    }

    private Node buildFrontDesk() {
        ComboBox<String> roomType = new ComboBox<>();
        roomType.getItems().setAll("Standard", "Deluxe", "Luxury Suite");
        roomType.setValue("Standard");

        ComboBox<GuestCategory> guestCategory = new ComboBox<>();
        guestCategory.getItems().setAll(GuestCategory.DOMESTIC, GuestCategory.INTERNATIONAL);
        guestCategory.setValue(GuestCategory.DOMESTIC);

        ComboBox<IdentificationType> identificationType = new ComboBox<>();
        updateIdentificationTypes(guestCategory.getValue(), identificationType);
        
        DatePicker checkInDate = new DatePicker(LocalDate.now());
        
        TextField guestName = new TextField();
        TextField contact = new TextField();
        TextField identification = new TextField();
        updateIdentificationEditor(identification, identificationType.getValue());
        contact.setPromptText("0300-1234567");
        guestCategory.valueProperty().addListener((observable, previous, selected) -> {
            updateIdentificationTypes(selected, identificationType);
            identification.clear();
            contact.setPromptText(selected == GuestCategory.INTERNATIONAL
                    ? "+442079460958" : "0300-1234567");
        });
        identificationType.valueProperty().addListener((observable, previous, selected) ->
                updateIdentificationEditor(identification, selected));
        
        GridPane checkInForm = formGrid(
            new String[]{"Guest category", "Preferred room", "Check-in date", "Guest full name",
                    "Contact number", "ID type", "Identification number"},
            new Node[]{guestCategory, roomType, checkInDate, guestName, contact, identificationType,
                    identification}
        );
        
        Button checkIn = primaryButton("Check in guest");
        checkIn.setOnAction(event -> perform(() -> {
            Stay stay = hotelService.checkIn(roomType.getValue(),
                new com.amhotel.model.Guest(guestName.getText(), contact.getText(), identification.getText(),
                        guestCategory.getValue(), identificationType.getValue()),
                checkInDate.getValue()
            );
            hotelService.persistOrRollback(save, () -> hotelService.rollbackCheckIn(stay));
            invoiceOutput.setText("Check-in complete. " + stay.getGuest().getFullName()
                + " is assigned to Room " + stay.getRoomNumber() + " (" + roomType.getValue() + ")."
            );
            
            guestName.clear();
            contact.clear();
            identification.clear();
            
            try {
                recordSuccessfulActivity(Action.CHECK_IN, "CHECK_IN", "Guest " + stay.getGuest().getFullName()
                        + " assigned to room " + stay.getRoomNumber() + " on "
                        + DATE_FORMAT.format(stay.getCheckInDate()));
            } finally {
                refreshRoomMatrix();
                refreshGuestTable(hotel.getStayHistory());
                refreshUserPerformance();
            }
        }));

        TextField roomNumber = new TextField();
        roomNumber.setPromptText("Room number (1-100)");
        
        DatePicker checkOutDate = new DatePicker(LocalDate.now());
        
        HBox addOnChoices = addOnChoices();
        
        GridPane checkOutForm = formGrid(
            new String[]{"Room to check out", "Check-out date"},
            new Node[]{roomNumber, checkOutDate}
        );
        
        Button checkOut = primaryButton("Check out and prepare invoice");
        checkOut.setOnAction(event -> perform(() -> showFinalizeInvoice(roomNumber, checkOutDate, addOnChoices)));

        invoiceOutput.setEditable(false);
        invoiceOutput.setWrapText(true);
        invoiceOutput.setPrefRowCount(7);
        
        VBox checkInCard = card("Guest check-in", checkInForm, checkIn);
        
        VBox checkOutCard = card("Guest check-out", checkOutForm,
            new Label("Optional add-on services"), addOnChoices, checkOut);
        
        VBox outputCard = card("Latest invoice or desk update", invoiceOutput);
        
        VBox content = new VBox(16, checkInCard, checkOutCard, outputCard);
        content.setPadding(new Insets(18));
        
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(false);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("dashboard-scroll");
        
        return scroll;
    }

    private Node buildPreferences() {
        Label message = new Label("There are no configurable preferences available right now.");
        message.setWrapText(true);
        
        VBox content = new VBox(14, card("Preferences", message));
        content.setPadding(new Insets(22));
        
        return content;
    }

    private void showFinalizeInvoice(TextField roomNumberField, DatePicker checkOutDate, HBox addOnChoices) {
        int roomNumber = parseInt(roomNumberField.getText(), "Room number");
        
        Stay stay = hotel.getRoom(roomNumber).getCurrentStay();
        if (stay == null) {
            throw new IllegalStateException("That room has no active guest.");
        }

        ListView<InvoiceLine> expenses = new ListView<>();
        expenses.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(InvoiceLine line, boolean empty) {
                super.updateItem(line, empty);
                setText(empty || line == null ? null : line.getDescription() + " — Rs. "
                        + formatMoney(line.getLineTotal()));
            }
        });
        expenses.getItems().setAll(selectedAddOns(addOnChoices).stream()
                .map(AddOnService::toInvoiceLine).toList());
        expenses.setPrefHeight(105);

        TextField expenseName = new TextField();
        expenseName.setPromptText("Expense name");
        
        TextField expenseAmount = new TextField();
        expenseAmount.setPromptText("Amount (Rs.)");
        
        Button addExpense = new Button("Add expense");
        addExpense.setOnAction(event -> perform(() -> {
            InvoiceLine line = new InvoiceLine(expenseName.getText(), 1,
                parseMoney(expenseAmount.getText(), "Expense amount"));
            expenses.getItems().add(line);
            expenseName.clear();
            expenseAmount.clear();
        }));

        Button removeExpense = new Button("Remove selected");
        removeExpense.setOnAction(event -> {
            int selected = expenses.getSelectionModel().getSelectedIndex();
            if (selected >= 0) {
                expenses.getItems().remove(selected);
            }
        });

        HBox expenseEntry = new HBox(8, expenseName, expenseAmount, addExpense, removeExpense);
        
        HBox.setHgrow(expenseName, Priority.ALWAYS);

        TextField discount = new TextField("0");
        discount.setPromptText("Discount percentage");
        
        TextArea preview = new TextArea();
        preview.setEditable(false);
        preview.setWrapText(true);
        preview.setPrefRowCount(16);
        
        Label validationMessage = new Label();
        validationMessage.setWrapText(true);

        VBox content = new VBox(10,
            new Label("Itemized expenses (select a line to remove it)"),
            expenses, expenseEntry,
            new HBox(8, new Label("Discount (%)"), discount),
            new Label("Invoice preview"), preview, validationMessage
        );
        content.setPadding(new Insets(8));

        Dialog<Invoice> dialog = new Dialog<>();
        dialog.setTitle("Finalize Invoice");
        dialog.setHeaderText("Review all charges before checking out the guest");
        
        DialogPane pane = dialog.getDialogPane();
        pane.setContent(content);
        pane.setPrefWidth(760);
        
        ButtonType finalize = new ButtonType("Finalize Invoice", ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().setAll(finalize, ButtonType.CANCEL);
        
        Button finalizeButton = (Button) pane.lookupButton(finalize);
        
        Invoice[] finalizedInvoice = new Invoice[1];
        String[] finalizedInvoiceText = new String[1];

        Runnable refreshPreview = () -> {
            try {
                Invoice invoice = prepareInvoicePreview(roomNumber, checkOutDate.getValue(), expenses, discount);
                preview.setText(formatInvoicePreview(stay, checkOutDate.getValue(), invoice));
                validationMessage.setText("");
                finalizeButton.setDisable(false);
            } catch (RuntimeException ex) {
                preview.clear();
                validationMessage.setText(ex.getMessage());
                finalizeButton.setDisable(true);
            }
        };
        expenses.getItems().addListener((javafx.collections.ListChangeListener<InvoiceLine>) change ->
                refreshPreview.run());
        discount.textProperty().addListener((observable, oldValue, newValue) -> refreshPreview.run());
        checkOutDate.valueProperty().addListener((observable, oldValue, newValue) -> refreshPreview.run());
        refreshPreview.run();

        finalizeButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                Invoice invoice = prepareInvoicePreview(roomNumber, checkOutDate.getValue(), expenses, discount);
                AccountService.AdministratorApproval approval = null;
                if (session.getRole() == UserRole.RECEPTIONIST && invoice.getDiscountPercent() > 25) {
                    approval = requestAdministratorApproval();
                    if (approval == null) {
                        validationMessage.setText("Administrator approval is required to finalize this discount.");
                        event.consume();
                        return;
                    }
                }
                hotelService.finalizeCheckoutWithApproval(roomNumber, checkOutDate.getValue(), invoice,
                        session.getRole(), approval);
                try {
                    save.run();
                } catch (RuntimeException saveFailure) {
                    try {
                        hotelService.rollbackCheckout(roomNumber, stay, invoice);
                    } catch (RuntimeException rollbackFailure) {
                        saveFailure.addSuppressed(rollbackFailure);
                    }
                    throw saveFailure;
                }
                finalizedInvoiceText[0] = InvoiceFormatter.format(stay,
                        hotel.getRoom(roomNumber).getRoomType(), checkOutDate.getValue(), invoice,
                        session.getUsername(), LocalDateTime.now(), session.getRole(), approval);
                finalizedInvoice[0] = invoice;
                recordSuccessfulActivity(Action.INVOICE_GENERATED, "CHECKOUT_FINALIZED",
                        "Room " + roomNumber + ", subtotal Rs. "
                        + formatMoney(invoice.getSubtotal()) + ", discount " + invoice.getDiscountPercent()
                        + "% (Rs. " + formatMoney(invoice.getDiscountAmount()) + "), amount due Rs. "
                        + formatMoney(invoice.getTotal()) + (approval == null ? ""
                        : ", approved by " + approval.getUsername()));
            } catch (RuntimeException ex) {
                validationMessage.setText(ex.getMessage());
                if (finalizedInvoice[0] != null) {
                    information("Invoice finalized", "The guest is checked out, but a follow-up action failed: "
                            + ex.getMessage());
                } else {
                    event.consume();
                }
            }
        });

        dialog.setResultConverter(button -> button == finalize ? finalizedInvoice[0] : null);
        dialog.showAndWait().ifPresent(invoice -> {
            invoiceOutput.setText(finalizedInvoiceText[0]);
            roomNumberField.clear();
            addOnChoices.getChildren().stream().filter(CheckBox.class::isInstance)
                    .map(CheckBox.class::cast).forEach(checkBox -> checkBox.setSelected(false));
            refreshRoomMatrix();
            refreshGuestTable(hotel.getStayHistory());
            refreshFinance();
            refreshUserPerformance();
            showFinalizedInvoice(finalizedInvoiceText[0]);
        });
    }

    private Invoice prepareInvoicePreview(int roomNumber, LocalDate checkOutDate, ListView<InvoiceLine> expenses, 
        TextField discount) 
    {
        double discountPercent = parseMoney(discount.getText(), "Discount percentage");
        return hotelService.prepareInvoice(roomNumber, checkOutDate,
                List.copyOf(expenses.getItems()), discountPercent);
    }

    private void recordSuccessfulActivity(Action performanceAction, String auditAction, String details) {
        RuntimeException failure = null;
        try {
            recordAudit.accept(auditAction, details);
        } catch (RuntimeException ex) {
            failure = ex;
        }
        try {
            recordActivity.accept(performanceAction);
        } catch (RuntimeException ex) {
            if (failure == null) {
                failure = ex;
            } else {
                failure.addSuppressed(ex);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    private AccountService.AdministratorApproval requestAdministratorApproval() {
        Dialog<AccountService.AdministratorApproval> dialog = new Dialog<>();
        dialog.setTitle("Administrator approval required");
        dialog.setHeaderText("Enter administrator credentials to approve this discount");
        TextField username = new TextField();
        PasswordField password = new PasswordField();
        Label message = new Label();
        GridPane fields = formGrid(new String[]{"Administrator username", "Administrator password"},
                new Node[]{username, password});
        VBox content = new VBox(10, fields, message);
        content.setPadding(new Insets(8));
        DialogPane pane = dialog.getDialogPane();
        pane.setContent(content);
        ButtonType approve = new ButtonType("Approve discount", ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().setAll(approve, ButtonType.CANCEL);
        Button approveButton = (Button) pane.lookupButton(approve);
        AccountService.AdministratorApproval[] approval = new AccountService.AdministratorApproval[1];
        approveButton.addEventFilter(ActionEvent.ACTION, event -> {
            char[] secret = password.getText().toCharArray();
            try {
                approval[0] = authenticateAdministrator.apply(username.getText(), secret);
                if (approval[0] == null) {
                    message.setText("Administrator username or password is incorrect.");
                    event.consume();
                    return;
                }
            } finally {
                Arrays.fill(secret, '\0');
                password.clear();
            }
        });
        dialog.setResultConverter(button -> button == approve ? approval[0] : null);
        return dialog.showAndWait().orElse(null);
    }

    private void showFinalizedInvoice(String invoiceText) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Finalized Invoice");
        dialog.setHeaderText("Guest checkout is complete");
        Window owner = getScene().getWindow();
        Rectangle2D ownerBounds = new Rectangle2D(owner.getX(), owner.getY(), owner.getWidth(), owner.getHeight());
        Rectangle2D screenBounds = Screen.getScreensForRectangle(ownerBounds).stream()
                .findFirst()
                .orElse(Screen.getPrimary())
                .getVisualBounds();
        double dialogWidth = Math.min(720, screenBounds.getWidth() * 0.9);
        double viewportWidth = Math.max(180, Math.min(660, dialogWidth - 48));
        double viewportHeight = Math.max(160, Math.min(420, screenBounds.getHeight() - 220));

        Text invoiceTextNode = new Text(invoiceText);
        invoiceTextNode.setFont(Font.font("Monospaced", 12));
        TextFlow content = new TextFlow(invoiceTextNode);
        content.setTextAlignment(TextAlignment.CENTER);
        VBox invoiceContent = new VBox(12, BrandLogo.create(Math.min(230, viewportWidth * 0.6)), content);
        invoiceContent.setAlignment(Pos.TOP_CENTER);
        ScrollPane invoicePreview = new ScrollPane(invoiceContent);
        invoicePreview.setFitToWidth(true);
        invoicePreview.setPrefViewportWidth(viewportWidth);
        invoicePreview.setPrefViewportHeight(viewportHeight);
        invoicePreview.setMaxHeight(viewportHeight);
        DialogPane dialogPane = dialog.getDialogPane();
        dialogPane.setContent(invoicePreview);
        dialogPane.setPrefWidth(dialogWidth);
        dialogPane.setMaxHeight(screenBounds.getHeight() - 80);
        ButtonType print = new ButtonType("Print invoice", ButtonBar.ButtonData.OTHER);
        dialogPane.getButtonTypes().setAll(print, ButtonType.CLOSE);
        Button printButton = (Button) dialogPane.lookupButton(print);
        printButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                printInvoice(invoiceText);
            } catch (RuntimeException ex) {
                information("Invoice printing failed", ex.getMessage());
            }
            event.consume();
        });
        dialog.initOwner(owner);
        dialog.setResizable(true);
        dialog.showAndWait();
    }

    private void printInvoice(String invoiceText) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            throw new IllegalStateException("No printer is available.");
        }
        if (!job.showPrintDialog(getScene().getWindow())) {
            job.cancelJob();
            return;
        }
        PageLayout layout = job.getJobSettings().getPageLayout();
        int charactersPerLine = Math.max(24, (int) (layout.getPrintableWidth() / 6.2));
        int linesPerPage = Math.max(1, (int) (layout.getPrintableHeight() / 14) - 2);
        int firstPageLines = Math.max(1, linesPerPage - 8);
        List<String> lines = wrapInvoiceLines(invoiceText, charactersPerLine);
        int start = 0;
        boolean firstPage = true;
        while (start < lines.size()) {
            int pageLines = firstPage ? firstPageLines : linesPerPage;
            int end = Math.min(lines.size(), start + pageLines);
            VBox page = new VBox(8);
            page.setPrefWidth(layout.getPrintableWidth());
            if (firstPage) {
                HBox logoHeader = new HBox(BrandLogo.create(150));
                logoHeader.setAlignment(Pos.CENTER);
                page.getChildren().add(logoHeader);
            }
            Text pageText = new Text(String.join(System.lineSeparator(), lines.subList(start, end)));
            pageText.setFont(Font.font("Monospaced", 10));
            pageText.setWrappingWidth(layout.getPrintableWidth());
            pageText.setTextAlignment(TextAlignment.CENTER);
            page.getChildren().add(pageText);
            if (!job.printPage(page)) {
                job.cancelJob();
                throw new IllegalStateException("The invoice could not be sent to the printer.");
            }
            start = end;
            firstPage = false;
        }
        if (!job.endJob()) {
            throw new IllegalStateException("The invoice could not be sent to the printer.");
        }
    }

    private static List<String> wrapInvoiceLines(String invoiceText, int maxLength) {
        List<String> lines = new ArrayList<>();
        for (String line : invoiceText.split("\\R", -1)) {
            String remaining = line;
            while (remaining.length() > maxLength) {
                int splitAt = remaining.lastIndexOf(' ', maxLength);
                if (splitAt < 1) {
                    splitAt = maxLength;
                }
                lines.add(remaining.substring(0, splitAt));
                remaining = remaining.substring(splitAt).stripLeading();
            }
            lines.add(remaining);
        }
        return lines;
    }

    private Node buildRoomMatrix() {
        roomGrid.setHgap(7);
        roomGrid.setVgap(7);
        roomGrid.setPadding(new Insets(12, 0, 16, 0));
        roomSummary.getStyleClass().add("dashboard-emphasis");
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
            Map<Department, Integer> previousHeadcounts = new EnumMap<>(Department.class);
            Map<Department, Double> previousSalaries = new EnumMap<>(Department.class);
            for (Department department : Department.values()) {
                int count = parseInt(headcounts.get(department).getText(), "Staff count");
                if (count < 0) {
                    throw new IllegalArgumentException("Staff count cannot be negative.");
                }
                newHeadcounts.put(department, count);
                newSalaries.put(department, parseMoney(salaries.get(department).getText(), "Monthly salary"));
                StaffDepartment staff = hotel.getDepartments().get(department);
                previousHeadcounts.put(department, staff.getHeadcount());
                previousSalaries.put(department, staff.getMonthlySalary());
            }
            for (Department department : Department.values()) {
                hotelService.updateDepartment(department, newHeadcounts.get(department), newSalaries.get(department));
                payrollLabels.get(department).setText(formatMoney(
                        hotel.getDepartments().get(department).getMonthlyPayroll()));
            }
            hotelService.persistOrRollback(save, () -> {
                for (Department department : Department.values()) {
                    hotelService.updateDepartment(department, previousHeadcounts.get(department),
                            previousSalaries.get(department));
                    payrollLabels.get(department).setText(formatMoney(
                            hotel.getDepartments().get(department).getMonthlyPayroll()));
                }
            });
            refreshFinance();
            recordAudit.accept("STAFF_METRICS_UPDATED", "Department headcounts and salaries updated");
        }));
        Label note = new Label("Payroll is calculated automatically from each department's count and monthly rate.");
        VBox content = new VBox(18, grid, update, note);
        content.setPadding(new Insets(22));
        return content;
    }

    private Node buildFinance() {
        Label summary = financeSummary;
        summary.setWrapText(true);
        summary.getStyleClass().add("dashboard-summary");
        fixedExpenses.setText(formatMoney(hotel.getFixedExpenses()));
        utilityExpenses.setText(formatMoney(hotel.getUtilityExpenses()));
        GridPane expenseForm = formGrid(
                new String[]{"Fixed rent and maintenance (Rs.)", "Utility expenses (Rs.)"},
                new Node[]{fixedExpenses, utilityExpenses});
        Button updateExpenses = primaryButton("Update operating costs");
        updateExpenses.setOnAction(event -> perform(() -> {
            double fixed = parseMoney(fixedExpenses.getText(), "Fixed expenses");
            double utilities = parseMoney(utilityExpenses.getText(), "Utility expenses");
            double previousFixed = hotel.getFixedExpenses();
            double previousUtilities = hotel.getUtilityExpenses();
            hotel.setFixedExpenses(fixed);
            hotel.setUtilityExpenses(utilities);
            hotelService.persistOrRollback(save, () -> {
                hotel.setFixedExpenses(previousFixed);
                hotel.setUtilityExpenses(previousUtilities);
            });
            refreshFinance();
            recordAudit.accept("OPERATING_COSTS_UPDATED", "Fixed expenses Rs. " + formatMoney(fixed)
                    + ", utilities Rs. " + formatMoney(utilities));
        }));

        rateType.getItems().setAll("Standard", "Deluxe", "Luxury Suite");
        rateType.setValue("Standard");
        rateType.setOnAction(event -> updateRateField());
        updateRateField();
        GridPane rateForm = formGrid(new String[]{"Room tier", "Rate per night (Rs.)"},
                new Node[]{rateType, nightlyRate});
        Button updateRate = primaryButton("Update tier price");
        updateRate.setOnAction(event -> perform(() -> {
            List<Double> previousRates = hotel.getRooms().stream().map(Room::getNightlyRate).toList();
            hotelService.setRateForType(rateType.getValue(), parseMoney(nightlyRate.getText(), "Nightly rate"));
            hotelService.persistOrRollback(save, () -> {
                for (int index = 0; index < hotel.getRooms().size(); index++) {
                    hotel.getRooms().get(index).setNightlyRate(previousRates.get(index));
                }
            });
            refreshRoomMatrix();
            updateRateField();
            recordAudit.accept("ROOM_RATE_UPDATED", rateType.getValue() + " rate Rs. "
                    + formatMoney(parseMoney(nightlyRate.getText(), "Nightly rate")));
        }));

        Button rotateKey = new Button("Rotate account referral key");
        rotateKey.setOnAction(event -> perform(() -> {
            String newKey = rotateReferralKey.get();
            ReferralKeyNotice.show("New referral key", "The previous key no longer works", newKey);
            recordAudit.accept("REFERRAL_KEY_ROTATED", "Account referral key rotated");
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
        TableColumn<Stay, String> category = new TableColumn<>("Category");
        category.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().getGuest().getCategory().toString()));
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
        guestTable.getColumns().setAll(List.of(guest, category, room, identification, contact,
                arrival, departure, total));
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
        label.getStyleClass().add("dashboard-tier-heading");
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
                RoomStatus previousStatus = room.getStatus();
                hotelService.setRoomInMaintenance(room.getRoomNumber(), !currentlyMaintenance);
                hotelService.persistOrRollback(save, () -> hotelService.setRoomInMaintenance(
                        room.getRoomNumber(), previousStatus == RoomStatus.MAINTENANCE));
                refreshRoomMatrix();
                recordAudit.accept("ROOM_STATUS_UPDATED", "Room " + room.getRoomNumber() + " set to "
                        + (currentlyMaintenance ? "AVAILABLE" : "MAINTENANCE"));
            });
        });
    }

    private void refreshFinance() {
        FinancialSummary summary = hotelService.getFinancialSummary();
        StringBuilder text = new StringBuilder("Room and service revenue this month: Rs. ")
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

    private String formatInvoicePreview(Stay stay, LocalDate checkOutDate, Invoice invoice) {
        StringBuilder result = new StringBuilder("CHECKOUT INVOICE PREVIEW\n")
                .append("----------------------------------------------\n")
                .append("Guest: ").append(stay.getGuest().getFullName()).append('\n')
                .append("ID / passport: ").append(stay.getGuest().getIdentificationNumber()).append('\n')
                .append("Room: ").append(stay.getRoomNumber()).append(" (")
                .append(hotel.getRoom(stay.getRoomNumber()).getRoomType()).append(")\n")
                .append("Stay: ").append(invoice.getNights()).append(" night(s), ")
                .append(DATE_FORMAT.format(stay.getCheckInDate())).append(" to ")
                .append(DATE_FORMAT.format(checkOutDate)).append("\n\n")
                .append("Room charges: Rs. ").append(formatMoney(invoice.getRoomCharges())).append('\n');
        invoice.getAddOns().forEach(line -> result.append(line.getDescription()).append(" x ")
                .append(line.getQuantity()).append(": Rs. ").append(formatMoney(line.getLineTotal())).append('\n'));
        result.append("----------------------------------------------\nSUBTOTAL: Rs. ")
                .append(formatMoney(invoice.getSubtotal())).append('\n');
        if (invoice.getDiscountPercent() > 0) {
            result.append("Discount (").append(formatMoney(invoice.getDiscountPercent())).append("%): -Rs. ")
                    .append(formatMoney(invoice.getDiscountAmount())).append('\n');
        }
        return result.append("TOTAL DUE: Rs. ")
                .append(formatMoney(invoice.getTotal())).toString();
    }

    private String roomColor(RoomStatus status) {
        return switch (status) {
            case AVAILABLE -> "-fx-background-color: #ffffff; -fx-border-color: #14191f; "
                    + "-fx-text-fill: #14191f;";
            case OCCUPIED -> "-fx-background-color: #14191f; -fx-border-color: #ffffff; "
                    + "-fx-text-fill: #ffffff;";
            case MAINTENANCE -> "-fx-background-color: #39485c; -fx-border-color: #ffffff; "
                    + "-fx-text-fill: #ffffff;";
        };
    }

    private static VBox card(String title, Node... content) {
        Label heading = new Label(title);
        heading.getStyleClass().add("dashboard-card-title");
        List<Node> children = new ArrayList<>();
        children.add(heading);
        children.addAll(List.of(content));
        VBox card = new VBox(12);
        card.getChildren().setAll(children);
        card.setPadding(new Insets(16));
        card.getStyleClass().add("dashboard-card");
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

    private static void updateIdentificationTypes(GuestCategory category,
                                                  ComboBox<IdentificationType> identificationType) {
        if (category == GuestCategory.DOMESTIC) {
            identificationType.getItems().setAll(IdentificationType.CNIC, IdentificationType.B_FORM);
            identificationType.setValue(IdentificationType.CNIC);
        } else {
            identificationType.getItems().setAll(IdentificationType.PASSPORT);
            identificationType.setValue(IdentificationType.PASSPORT);
        }
    }

    private static void updateIdentificationEditor(TextField field, IdentificationType type) {
        boolean nationalIdentity = type == IdentificationType.CNIC || type == IdentificationType.B_FORM;
        field.setTextFormatter(nationalIdentity ? cnicTextFormatter() : null);
        field.setPromptText(nationalIdentity ? "XXXXX-XXXXXXX-X" : "Passport number");
    }

    private static TextFormatter<String> cnicTextFormatter() {
        return new TextFormatter<>(change -> {
            String proposedText = change.getControlNewText();
            String digits = proposedText.replaceAll("[^0-9]", "");
            int caretDigits = proposedText.substring(0,
                    Math.min(change.getCaretPosition(), proposedText.length()))
                    .replaceAll("[^0-9]", "").length();
            int anchorDigits = proposedText.substring(0,
                    Math.min(change.getAnchor(), proposedText.length()))
                    .replaceAll("[^0-9]", "").length();
            String masked = GuestDetailsValidator.formatCnicInput(digits);
            change.setRange(0, change.getControlText().length());
            change.setText(masked);
            change.setCaretPosition(maskedCaretPosition(caretDigits));
            change.setAnchor(maskedCaretPosition(anchorDigits));
            return change;
        });
    }

    private static int maskedCaretPosition(int digitsBeforeCaret) {
        return digitsBeforeCaret + (digitsBeforeCaret > 5 ? 1 : 0)
                + (digitsBeforeCaret > 12 ? 1 : 0);
    }

    private static Tab tab(String title, Node content) {
        Tab tab = new Tab(title, content);
        tab.setClosable(false);
        return tab;
    }

    private static Button primaryButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("primary-button");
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
