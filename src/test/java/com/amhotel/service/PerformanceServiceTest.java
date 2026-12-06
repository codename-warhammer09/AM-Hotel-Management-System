package com.amhotel.service;

import com.amhotel.model.UserRole;
import com.amhotel.repository.PerformanceRepository;
import com.amhotel.util.BrandingAssets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerformanceServiceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void weeklyReportsUseMondayBoundariesAndSeparateCheckInsFromInvoices() throws Exception {
        PerformanceRepository repository = new PerformanceRepository(
                temporaryDirectory.resolve("user-performance.properties"));
        Path documents = temporaryDirectory.resolve("Documents");
        PerformanceService sundayService = service(repository, documents, "2026-11-29T12:00:00Z");
        PerformanceService mondayService = service(repository, documents, "2026-11-30T12:00:00Z");
        sundayService.recordAction("frontdesk", PerformanceRepository.Action.CHECK_IN);
        mondayService.recordAction("hoteladmin", PerformanceRepository.Action.CHECK_IN);
        mondayService.recordAction("hoteladmin", PerformanceRepository.Action.INVOICE_GENERATED);
        List<AccountSummary> accounts = List.of(
                new AccountSummary(1, "hoteladmin", UserRole.ADMINISTRATOR),
                new AccountSummary(2, "frontdesk", UserRole.RECEPTIONIST));

        List<PerformanceService.PerformanceRow> rows = mondayService.getCurrentWeekRows(accounts,
                LocalDateTime.of(2026, 11, 30, 12, 0));
        Path report = mondayService.generateWeeklyReport(accounts, LocalDateTime.of(2026, 11, 30, 12, 0));

        assertEquals(1, rows.get(0).checkIns());
        assertEquals(1, rows.get(0).invoices());
        assertEquals(0, rows.get(1).checkIns());
        assertTrue(Files.readString(report).contains("| 1 | hoteladmin | Administrator | 1 | 1 |"));
        assertTrue(Files.readString(report).contains("Report period:** 2026-11-30 through 2026-12-06"));
        assertTrue(Files.readString(report).contains("![AM Hotel Groups](am-hotel-groups.png)"));
        assertTrue(Files.readString(report).contains("|     HOTEL GROUPS     |"));
        Path copiedLogo = report.getParent().resolve("am-hotel-groups.png");
        assertTrue(Files.exists(copiedLogo));
        try (InputStream bundledLogo = BrandingAssets.logoResource().openStream()) {
            assertArrayEquals(bundledLogo.readAllBytes(), Files.readAllBytes(copiedLogo));
        }
    }

    @Test
    void monthRolloverWritesTheLastActiveMonthOnceBeforeMarkingItReported() throws Exception {
        PerformanceRepository repository = new PerformanceRepository(
                temporaryDirectory.resolve("user-performance.properties"));
        Path documents = temporaryDirectory.resolve("Documents");
        PerformanceService november = service(repository, documents, "2026-11-30T12:00:00Z");
        november.recordAction("frontdesk", PerformanceRepository.Action.CHECK_IN);
        List<AccountSummary> accounts = List.of(new AccountSummary(1, "frontdesk", UserRole.RECEPTIONIST));
        PerformanceService december = service(repository, documents, "2026-12-01T09:30:00Z");

        assertEquals(YearMonth.of(2026, 11), december.processMonthRollover(accounts,
                LocalDateTime.of(2026, 12, 1, 9, 30)).orElseThrow());
        Path report = documents.resolve("AM Reports").resolve("AM User Activity - 2026-11.md");
        String reportText = Files.readString(report);
        assertTrue(reportText.contains("2026-12-01 09:30:00"));
        assertTrue(reportText.contains("| 1 | frontdesk | Receptionist | 1 | 0 |"));
        assertFalse(december.processMonthRollover(accounts,
                LocalDateTime.of(2026, 12, 2, 9, 30)).isPresent());
    }

    @Test
    void weeklyReceptionistListRequiresAnActionInTheCurrentWeek() {
        PerformanceRepository repository = new PerformanceRepository(
                temporaryDirectory.resolve("user-performance.properties"));
        PerformanceService service = service(repository, temporaryDirectory.resolve("Documents"),
                "2026-11-30T12:00:00Z");
        service.recordAction("active", PerformanceRepository.Action.INVOICE_GENERATED);
        List<AccountSummary> accounts = List.of(
                new AccountSummary(1, "active", UserRole.RECEPTIONIST),
                new AccountSummary(2, "quiet", UserRole.RECEPTIONIST),
                new AccountSummary(3, "admin", UserRole.ADMINISTRATOR));

        assertEquals(List.of(accounts.get(0)),
                service.getActiveReceptionistsForCurrentWeek(accounts, LocalDateTime.of(2026, 11, 30, 12, 0)));
    }

    @Test
    void resetRemovesGeneratedReportsButLeavesUnrelatedDocumentsAlone() throws Exception {
        PerformanceRepository repository = new PerformanceRepository(
                temporaryDirectory.resolve("user-performance.properties"));
        Path documents = temporaryDirectory.resolve("Documents");
        PerformanceService service = service(repository, documents, "2026-11-30T12:00:00Z");
        Path reports = documents.resolve("AM Reports");
        Files.createDirectories(reports);
        Path weeklyReport = reports.resolve("AM User Performance - Week of 2026-11-30.md");
        Path unrelated = reports.resolve("notes.md");
        Path brandLogo = reports.resolve("am-hotel-groups.png");
        Files.writeString(weeklyReport, "generated");
        Files.writeString(unrelated, "keep");
        Files.writeString(brandLogo, "generated logo");

        service.deleteGeneratedReports();

        assertFalse(Files.exists(weeklyReport));
        assertFalse(Files.exists(brandLogo));
        assertTrue(Files.exists(unrelated));
    }

    @Test
    void markdownReportBrandingFallsBackToAsciiWhenLogoResourceIsUnavailable() {
        String header = ReportBranding.markdownHeader(temporaryDirectory.resolve("AM Reports"), null);

        assertTrue(header.contains("Logo image unavailable"));
        assertTrue(header.contains("|          AM          |"));
        assertFalse(header.contains("![AM Hotel Groups]"));
    }

    private PerformanceService service(PerformanceRepository repository, Path documents, String instant) {
        Clock clock = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
        return new PerformanceService(repository, documents, clock);
    }
}
