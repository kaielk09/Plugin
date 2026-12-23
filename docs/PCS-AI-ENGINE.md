# PCS AI Engine

PCS AI is a deterministic Java rule engine. It does not use a GPU, VRAM, external AI API,
downloaded models, or copied cheat executables. It analyzes bounded observations captured by
the server and the movement telemetry stored in a selected Replay clip.

## Implemented analysis rules

- **AutoTotem timing:** a totem activation followed by a fast offhand replacement; known manual
  offhand swap events are excluded. One occurrence is only a weak signal.
- **AutoClicker timing:** looks for unusually regular player swing intervals. Regular human
  input can produce similar timing, so this is only a weak signal.
- **Inventory macro timing:** looks for unusually regular inventory click intervals. It is not
  proof of automation.
- **AutoCrystal / AutoAnchor bursts:** counts server-observed valid interactions in short
  windows. Fast legitimate gameplay can produce bursts too.
- **Movement telemetry:** reports sample count, duration and velocity statistics. It does not
  independently label movement as cheating.
- **Action context:** summarizes received damage, attacks, swings, inventory actions, hotbar
  changes, block interactions, placements, breaks, crystal uses and anchor uses around a clip.

## Resource bounds

- Maximum 512 compact AI events per player in the in-memory timeline.
- Analysis considers at most 512 events and a 60-second event window.
- Replay movement samples remain separately bounded by replay configuration.
- No model loading, GPU use, or external network request is performed by PCS AI.

The 100 MB RAM target is a design goal, not a measured guarantee. Actual usage depends on
player count, the rest of the plugin, JVM overhead and replay configuration; profile it on a
test server before claiming a hard process-wide memory limit.

## Replay format

New clips use format version 2 and include bounded event observations. The reader continues to
accept version 1 clips, which contain movement samples only.

## Coverage and limitations

The current active AI patterns are a subset of the cheat-family catalogue. The catalogue is
not the same as an active detector. Bukkit/Paper events do not expose every client packet or
private client state, so some families require a packet-level integration and others cannot
be reliably observed by a server plugin.

A finding describes an observed pattern, not a probability that the player is cheating and not
proof. Do not automatically punish a player from one AI finding; review the clip and independent
evidence. This implementation does not issue bans.
