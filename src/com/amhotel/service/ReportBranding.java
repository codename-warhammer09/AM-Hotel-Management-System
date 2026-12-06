package com.amhotel.service;

import com.amhotel.util.BrandingAssets;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class ReportBranding {
    private ReportBranding() {
    }

    public static String markdownHeader(Path reportsDirectory) {
        return markdownHeader(reportsDirectory, BrandingAssets.logoResource());
    }

    static String markdownHeader(Path reportsDirectory, URL logoResource) {
        if (logoResource == null) {
            return asciiFallback("Logo image unavailable; the ASCII brand mark is shown.");
        }
        try {
            Files.createDirectories(reportsDirectory);
            try (var logo = logoResource.openStream()) {
                Files.copy(logo, reportsDirectory.resolve(BrandingAssets.REPORT_LOGO_FILENAME),
                        StandardCopyOption.REPLACE_EXISTING);
            }
            return "![AM Hotel Groups](" + BrandingAssets.REPORT_LOGO_FILENAME + ")\n\n"
                    + "```text\n" + BrandingAssets.asciiHeader() + "\n```\n\n";
        } catch (IOException ex) {
            return asciiFallback("Logo image could not be copied; the ASCII brand mark is shown.");
        }
    }

    private static String asciiFallback(String note) {
        return "> " + note + "\n\n```text\n" + BrandingAssets.asciiHeader() + "\n```\n\n";
    }
}
