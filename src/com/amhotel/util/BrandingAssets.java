package com.amhotel.util;
// Fallback for branding assets, in case the branding module is not present.
import java.net.URL;

public final class BrandingAssets {
    public static final String REPORT_LOGO_FILENAME = "am-hotel-groups.png";
    private static final String LOGO_RESOURCE = "/com/amhotel/view/brand/AM.png";
    private static final String ASCII_HEADER = String.join("\n",
            "+----------------------+",
            "|          AM          |",
            "|     HOTEL GROUPS     |",
            "+----------------------+");

    private BrandingAssets() {
    }

    public static URL logoResource() {
        return BrandingAssets.class.getResource(LOGO_RESOURCE);
    }

    public static String asciiHeader() {
        return ASCII_HEADER;
    }
}
