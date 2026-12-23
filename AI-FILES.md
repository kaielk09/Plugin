# Indeks plików AI

To jest bezpośrednia mapa plików silnika AI w projekcie PlayerCHEATSstats.

## Kod główny
- [AIAnalyzer.java](src/main/java/pl/code321/playercheatsstats/ai/AIAnalyzer.java) — analiza zdarzeń z nagrania.
- [package-info.java](src/main/java/pl/code321/playercheatsstats/ai/package-info.java) — opis pakietu AI.

## Replay
- [ReplayManager.java](src/main/java/pl/code321/playercheatsstats/replay/ReplayManager.java) — rejestrowanie i przechowywanie danych.
- [ReplayClip.java](src/main/java/pl/code321/playercheatsstats/replay/ReplayClip.java) — model klipu.
- [ReplayClipReader.java](src/main/java/pl/code321/playercheatsstats/replay/ReplayClipReader.java) — odczyt klipów.
- [ReplayFrame.java](src/main/java/pl/code321/playercheatsstats/replay/ReplayFrame.java) — próbka ruchu.

## Testy i dokumentacja
- [AIAnalyzerTest.java](src/test/java/pl/code321/playercheatsstats/ai/AIAnalyzerTest.java) — testy reguł analizy.
- [PCS-AI-ENGINE.md](docs/PCS-AI-ENGINE.md) — opis działania i ograniczeń.
- [REPLAY-SYSTEM.md](docs/REPLAY-SYSTEM.md) — opis systemu Replay.

> Uwaga: silnik analizuje wyłącznie dane zarejestrowane przez serwer. Wynik jest materiałem pomocniczym dla administratora, a nie dowodem ani automatyczną decyzją o karze.
