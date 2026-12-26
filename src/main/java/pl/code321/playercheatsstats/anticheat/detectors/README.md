# AntiCheat detector modules

This package is the central index for real, server-observable detection signals.

- `DetectorRegistry` indexes every current `AnomalyType` and exposes lookup by ID/category.
- Each entry maps to a signal that an existing analyzer actually emits.
- The registry deliberately does not invent 900 aliases and call them working detectors.
- Paper cannot reliably observe client-only visuals (for example ESP or FullBright), and a server-side signal is not automatically proof of cheating.
- Automatic punishment must continue to require corroborating evidence and the configured decision policy.

Current indexed signal count is derived from `AnomalyType.values().length`; it changes automatically when a real signal is added. The 900+ target should be reached by adding independently implemented, tested detectors with their own observable inputs—not by generating empty classes or duplicate names.
