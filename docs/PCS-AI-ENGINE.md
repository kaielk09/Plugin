# PCS AI Engine — first rule set

The first implementation is a deterministic Java analyzer. It has no model files,
GPU dependency, external API, downloaded cheat binaries, or background worker.

## Current pattern

- **AUTOTOTEM** — looks for a totem activation followed by an offhand totem replacement
  within 1.5 seconds, then checks whether the sequence repeats.
- A single sequence is only a weak signal.
- A nearby manual offhand-swap observation excludes that sequence from the automation count.
- Output is a signal-strength score and an explanation, not a probability or proof.

## Input and memory bounds

- Maximum 512 input events per analysis.
- Only observations from the previous 60 seconds are considered.
- Events are compact timestamp/type pairs.
- No per-player event history is retained by this class; the caller owns the bounded input.

## Important limitation

This first version is a standalone analysis foundation and is not yet connected to Replay
or the AI button in the GUI. Current Replay clips contain movement telemetry only, so a
future event timeline must be recorded before the clip can provide these observations.

## Expanding the knowledge base

Add reviewed behavior patterns, not copied cheat executables or unverified code. Each pattern
must document observable server-side signals, false-positive cases, required event coverage,
and tests. The existing cheat catalogue remains the index of cheat families; it is not a
claim that every family has an active detector.
