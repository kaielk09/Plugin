package pl.code321.playercheatsstats.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FormatTest {
    @Test
    void suspicionBarUsesRequestedColorBands() {
        assertEquals("&a", Format.suspicionColor(0));
        assertEquals("&a", Format.suspicionColor(59));
        assertEquals("&6", Format.suspicionColor(60));
        assertEquals("&6", Format.suspicionColor(74));
        assertEquals("&c", Format.suspicionColor(75));
        assertEquals("&c", Format.suspicionColor(100));
    }
}
