# Replay system

PlayerCHEATSstats uses a dormant, data-based replay recorder. It does **not** record video, render scenes, spawn replay entities, or send replay packets while the server is running.

## Capture flow

1. While enabled, the recorder samples each online player's world, position, yaw/pitch, velocity, and on-ground state every configured number of ticks.
2. Samples stay in a bounded in-memory ring buffer. The default history is 20 seconds.
3. When an evidence record is successfully accepted by the evidence manager, the recorder queues a capture for that player.
4. The recorder waits for the configured post-roll (3 seconds by default), copies the relevant immutable samples, and writes a compressed `.pcr` file on a dedicated background writer thread.
5. The clip remains dormant on disk. No playback work happens until a future replay viewer explicitly requests it.

Captures for the same player within 2.5 seconds are grouped to avoid producing a pile of nearly identical files. The writer queue is bounded so disk pressure cannot create an unbounded memory queue.

## Storage

Files are written to `plugins/PlayerCHEATSstats/replays/`. They use a versioned binary format wrapped in GZIP. The default safeguards are:

- 20 seconds before and 3 seconds after the detection
- 2-tick sampling interval (10 samples/second)
- at most 20 clips per player
- 7-day retention
- 256 MB total storage limit

Oldest clips are removed first when a limit is exceeded. Set `replay.enabled: false` to disable sampling and capture completely.

## Current scope and limitations

The first recorder milestone stores movement telemetry only. It is not yet a full visual replay: it does not snapshot block changes, entities, inventory state, damage animation, or client packets. The full-screen ghost camera, timeline controls, and the GUI's **Zobacz** action must be implemented as a separate playback layer that reads a selected `.pcr` file on demand. A Paper plugin alone cannot reproduce every client-side animation or exact packet-time view from these movement samples.

This separation is intentional: recording stays lightweight and dormant, while decoding and rendering are deferred until an administrator asks to inspect a clip.
