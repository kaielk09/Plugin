package pl.code321.playercheatsstats.anticheat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BanMessageFormatterTest {
    @Test
    void includesCheatTimeDurationAndIssuer() {
        String message = BanMessageFormatter.format("Fly", 1_798_000_000_000L, 7, 1,
                "PlayerCHEATSStats AntiCheat", "Impossible ascent");
        assertTrue(message.contains("Fly"));
        assertTrue(message.contains("Czas wykrycia"));
        assertTrue(message.contains("Długość kary: §f7 dni"));
        assertTrue(message.contains("Zbanował: §fPlayerCHEATSStats AntiCheat"));
        assertTrue(message.contains("Impossible ascent"));
    }

    @Test
    void stripsInjectedFormattingAndNewLinesFromDetails() {
        String message = BanMessageFormatter.format("Speed", 1_798_000_000_000L, 8, 2,
                "Console", "§cInjected\nnext line");
        assertFalse(message.contains("§cInjected"));
        assertFalse(message.contains("\nnext line"));
        assertTrue(message.contains("Injected next line"));
    }

    @Test
    void handlesMissingFields() {
        String message = BanMessageFormatter.format(null, 1_798_000_000_000L, 20, 3,
                null, null);
        assertTrue(message.contains("Nieznany cheat"));
        assertTrue(message.contains("Konsola"));
        assertTrue(message.contains("Brak dodatkowych danych"));
    }
}
