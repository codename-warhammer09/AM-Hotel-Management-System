package com.amhotel.service;

import com.amhotel.exception.PersistenceException;
import com.amhotel.model.UserRole;
import com.amhotel.repository.PerformanceRepository;
import com.amhotel.repository.PerformanceRepository.Action;
import com.amhotel.repository.PerformanceRepository.Data;
import com.amhotel.repository.PerformanceRepository.Event;
import com.amhotel.util.BrandingAssets;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Tracks desk activity and writes user performance reports. */
public final class PerformanceService {
    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern WEEKLY_REPORT = Pattern.compile(
            "AM User Performance - Week of \\d{4}-\\d{2}-\\d{2}\\.md");
    private static final Pattern MONTHLY_REPORT = Pattern.compile("AM User Activity - \\d{4}-\\d{2}\\.md");
    private final PerformanceRepository repository;
    private final Path reportsDirectory;
    private final Clock clock;

    public PerformanceService(PerformanceRepository repository, Path documentsDirectory) {
        this(repository, documentsDirectory, Clock.systemDefaultZone());
    }

    PerformanceService(PerformanceRepository repository, Path documentsDirectory, Clock clock) {
        this.repository = repository;
        this.reportsDirectory = documentsDirectory.resolve("AM Reports");
        this.clock = clock;
    }

    public void recordAction(String username, Action action) {
        if (username == null || username.isBlank() || action == null) {
            throw new IllegalArgumentException("A username and activity type are required.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Data data = repository.load();
        List<Event> events = new ArrayList<>(data.events());
        events.add(new Event(username, action, now));
        repository.save(new Data(events, now, data.lastReportedMonth()));
    }

    public List<PerformanceRow> getCurrentWeekRows(List<AccountSummary> accounts, LocalDateTime now) {
        LocalDate weekStart = weekStart(now.toLocalDate());
        return getRows(accounts, weekStart, weekStart.plusWeeks(1));
    }

    public List<AccountSummary> getActiveReceptionistsForCurrentWeek(List<AccountSummary> accounts,
                                                                      LocalDateTime now) {
        Map<String, PerformanceRow> rows = new LinkedHashMap<>();
        getCurrentWeekRows(accounts, now).forEach(row -> rows.put(row.username(), row));
        return accounts.stream()
                .filter(account -> account.role() == UserRole.RECEPTIONIST)
                .filter(account -> {
                    PerformanceRow row = rows.get(account.username());
                    return row != null && row.totalActions() > 0;
                })
                .toList();
    }

    public List<PerformanceRow> getRows(List<AccountSummary> accounts, LocalDate startInclusive,
                                       LocalDate endExclusive) {
        Data data = repository.load();
        Map<String, int[]> counts = new LinkedHashMap<>();
        for (AccountSummary account : accounts) {
            counts.put(account.username(), new int[2]);
        }
        for (Event event : data.events()) {
            LocalDate date = event.occurredAt().toLocalDate();
            int[] userCounts = counts.get(event.username());
            if (userCounts == null || date.isBefore(startInclusive) || !date.isBefore(endExclusive)) {
                continue;
            }
            userCounts[event.action() == Action.CHECK_IN ? 0 : 1]++;
        }
        List<PerformanceRow> rows = new ArrayList<>(accounts.size());
        for (AccountSummary account : accounts) {
            int[] userCounts = counts.get(account.username());
            rows.add(new PerformanceRow(account.serialNumber(), account.username(), account.role(),
                    userCounts[0], userCounts[1]));
        }
        return List.copyOf(rows);
    }

    public Path generateWeeklyReport(List<AccountSummary> accounts, LocalDateTime generatedAt) {
        LocalDate start = weekStart(generatedAt.toLocalDate());
        LocalDate end = start.plusWeeks(1);
        String fileName = "AM User Performance - Week of " + start + ".md";
        return writeReport(fileName, "Weekly User Performance", start, end,
                getRows(accounts, start, end), generatedAt);
    }

    public Optional<YearMonth> processMonthRollover(List<AccountSummary> accounts, LocalDateTime now) {
        Data data = repository.load();
        if (data.lastActionAt() == null) {
            return Optional.empty();
        }
        YearMonth lastActiveMonth = YearMonth.from(data.lastActionAt());
        YearMonth currentMonth = YearMonth.from(now);
        if (!lastActiveMonth.isBefore(currentMonth)
                || data.lastReportedMonth() != null && !data.lastReportedMonth().isBefore(lastActiveMonth)) {
            return Optional.empty();
        }

        LocalDate monthStart = lastActiveMonth.atDay(1);
        LocalDate monthEnd = lastActiveMonth.plusMonths(1).atDay(1);
        String fileName = "AM User Activity - " + lastActiveMonth + ".md";
        writeReport(fileName, "Monthly User Activity and Performance", monthStart, monthEnd,
                getRows(accounts, monthStart, monthEnd), now);

        LocalDate retainedWeekStart = weekStart(now.toLocalDate());
        List<Event> remainingEvents = data.events().stream()
                .filter(event -> !event.occurredAt().toLocalDate().isBefore(retainedWeekStart))
                .toList();
        repository.save(new Data(remainingEvents, data.lastActionAt(), lastActiveMonth));
        return Optional.of(lastActiveMonth);
    }

    public void deleteGeneratedReports() {
        if (!Files.isDirectory(reportsDirectory)) {
            return;
        }
        try {
            try (var files = Files.newDirectoryStream(reportsDirectory)) {
                for (Path file : files) {
                    String name = file.getFileName().toString();
                    if (Files.isRegularFile(file)
                            && (WEEKLY_REPORT.matcher(name).matches() || MONTHLY_REPORT.matcher(name).matches())) {
                        Files.deleteIfExists(file);
                    }
                }
            }
            Path reportLogo = reportsDirectory.resolve(BrandingAssets.REPORT_LOGO_FILENAME);
            if (Files.isRegularFile(reportLogo)) {
                Files.deleteIfExists(reportLogo);
            }
        } catch (IOException ex) {
            throw new PersistenceException("Could not remove the application's generated reports.", ex);
        }
    }

    private Path writeReport(String fileName, String title, LocalDate start, LocalDate end,
                             List<PerformanceRow> rows, LocalDateTime generatedAt) {
        StringBuilder markdown = new StringBuilder(ReportBranding.markdownHeader(reportsDirectory))
                .append("# ").append(title).append("\n\n")
                .append("- **Report period:** ").append(start).append(" through ")
                .append(end.minusDays(1)).append("\n")
                .append("- **Generated:** ").append(DATE_TIME_FORMAT.format(generatedAt)).append(" (local time)\n")
                .append("- **Accounts included:** ").append(rows.size()).append("\n\n")
                .append("| Serial | Username | Role | Guest check-ins | Invoices generated |\n")
                .append("| ---: | --- | --- | ---: | ---: |\n");
        for (PerformanceRow row : rows) {
            markdown.append("| ").append(row.serialNumber()).append(" | ").append(row.username())
                    .append(" | ").append(row.role() == UserRole.ADMINISTRATOR ? "Administrator" : "Receptionist")
                    .append(" | ").append(row.checkIns()).append(" | ").append(row.invoices()).append(" |\n");
        }
        markdown.append("\n## Active receptionists\n\n")
                .append("| Serial | Username |\n| ---: | --- |\n");
        rows.stream()
                .filter(row -> row.role() == UserRole.RECEPTIONIST && row.totalActions() > 0)
                .forEach(row -> markdown.append("| ").append(row.serialNumber()).append(" | ")
                        .append(row.username()).append(" |\n"));

        Path report = reportsDirectory.resolve(fileName);
        try {
            Files.createDirectories(reportsDirectory);
            Files.writeString(report, markdown.toString(), StandardCharsets.UTF_8);
            return report;
        } catch (IOException ex) {
            throw new PersistenceException("Could not write the user performance report.", ex);
        }
    }

    private static LocalDate weekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public record PerformanceRow(int serialNumber, String username, UserRole role,
                                 int checkIns, int invoices) {
        public int totalActions() {
            return checkIns + invoices;
        }
    }
}
