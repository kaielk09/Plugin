package pl.code321.playercheatsstats.anticheat;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/** Creates a readable, multi-line Minecraft ban-screen reason. */
public final class BanMessageFormatter {
    private static final DateTimeFormatter DATE = DateTimeFormatter
            .ofPattern("dd.MM.yyyy HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private BanMessageFormatter() { }

    public static String format(String cheat, long detectedAt, int days, int banNumber,
                                String source, String details) {
        String safeCheat = clean(cheat, "Nieznany cheat", 80);
        String safeSource = clean(source, "Konsola", 80);
        String safeDetails = clean(details, "Brak dodatkowych danych", 180);
        String date = DATE.format(Instant.ofEpochMilli(detectedAt));
        return "§c§lZOSTAŁEŚ ZBANOWANY\n"
                + "§8§m--------------------------------\n"
                + "§7Wykrycie: §c" + safeCheat + "\n"
                + "§7Czas wykrycia: §f" + date + "\n"
                + "§7Długość kary: §f" + days + (days == 1 ? " dzień" : " dni") + "\n"
                + "§7Numer bana: §f#" + banNumber + "\n"
                + "§7Zbanował: §f" + safeSource + "\n"
                + "§7Szczegóły: §f" + safeDetails + "\n"
                + "§8§m--------------------------------";
    }

    private static String clean(String value, String fallback, int maxLength) {
        if (value == null || value.isBlank()) return fallback;
        String cleaned = value.replace('§', ' ').replace('\n', ' ').replace('\r', ' ')
                .replaceAll("[\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
        if (cleaned.isEmpty()) return fallback;
        return cleaned.length() <= maxLength ? cleaned : cleaned.substring(0, maxLength - 1) + "…";
    }
}
