package com.amhotel.util;
// Reads the canonical application version bundled with the application (in the properties file).
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.regex.Pattern;

/** Reads the canonical application version bundled with the application. */
public final class ApplicationVersion {
    private static final String RESOURCE = "/version-info.properties";
    private static final Pattern VERSION_FORMAT = Pattern.compile("\\d+(?:\\.\\d+)*(?:[-+][A-Za-z0-9.-]+)?");

    private ApplicationVersion() {
    }

    public static String current() {
        Properties properties = new Properties();
        try (InputStream input = ApplicationVersion.class.getResourceAsStream(RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException("Application version resource is missing: " + RESOURCE);
            }
            properties.load(input);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read application version resource: " + RESOURCE, ex);
        }

        String version = properties.getProperty("application.version");
        if (version == null || !VERSION_FORMAT.matcher(version).matches()) {
            throw new IllegalStateException("Application version is missing or invalid in " + RESOURCE);
        }
        return version;
    }
}
