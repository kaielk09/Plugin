# PlayerCHEATSstats 1.0.0

Panel analizy zachowania graczy dla Paper 1.21.11 (Java 21). Autor: 321 Code Team.
Plugin **nigdy nie banuje, nie kickuje i nie karze**. Wynik to poziom zaobserwowanych anomalii, a nie dowód winy.

## Instalacja
Skompiluj projekt w Kodari (Compile), pobierz jar, wrzuć do `plugins/` i uruchom serwer.

## Komenda
`/playerCHEATSstats <nick>` lub `/pcs <nick>`, uprawnienie `playercheatsstats.view` (domyślnie OP).
Działa też dla graczy offline, którzy mają zapisane dane.

## Wynik (CSS)
- Waga dowodu = istotność × jakość pomiaru × zanik czasowy (połowa po `half-life-days`).
- Kolejne dowody tego samego typu ważą coraz mniej (`repeat-factor`).
- Kategoria = `100 × (1 − e^(−suma / saturation))`.
- Wynik ogólny = najwyższa kategoria plus malejące dodatki z pozostałych.
- Pewność zależy od liczby obserwacji i jakości pomiarów; jest osobną wartością.
- Konta ALT nie wpływają na wynik.

## Ograniczenia detekcji
- Analiza korzysta ze zdarzeń po stronie serwera (bez analizy pakietów), więc nie widzi dokładnych czasów ani wszystkich ruchów klienta.
- Progi są celowo ostrożne. Skuteczność wykrywania konkretnych cheatów **nie została zmierzona** i wymaga testów na serwerze.
- Pluginy zmieniające fizykę (np. własne wyrzutnie, umiejętności) mogą powodować fałszywe sygnały.
- Linkowanie kont opiera się wyłącznie na solonych skrótach IP i nie dowodzi wspólnego właściciela.

## Konfiguracja
`config.yml`, `messages.yml` (pl/en), `analytics.yml`, `database.yml`, `privacy.yml`. Zmiany wymagają restartu.

## API
`Bukkit.getServicesManager().load(PlayerCheatsStatsApi.class)` → `getScore(uuid)`.

## Testy
Automatyczne: punktacja, paski, analiza, baza danych, historia, deduplikacja.

Ręcznie na serwerze: komenda i alias, brak uprawnień, gracz offline, wszystkie zakładki i przyciski,
shift-click/przeciąganie/Q w GUI, raport HTML, restart, wysoki ping, elytra/łódź/lód/woda/mikstury/wind charge.

## Silnik AI — pliki i dokumentacja

Jeżeli przeglądasz repozytorium na telefonie i trudno znaleźć zagnieżdżone foldery, otwórz [indeks plików AI](AI-FILES.md). Zawiera bezpośrednie odnośniki do kodu, testów i dokumentacji.
