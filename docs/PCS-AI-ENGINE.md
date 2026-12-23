# PCS AI Engine

PCS AI is a deterministic, low-memory Java analysis engine. It does not load a neural
network, use a GPU/VRAM, contact external AI APIs, download models, or execute client code.
It analyzes bounded server observations and movement telemetry from the exact selected replay.

## Active analysis modules

- **AutoTotem timing:** matches totem activation with quick offhand replacement and ignores
  sequences containing a nearby manual offhand swap. Repeated matches remain a signal, not proof.
- **AutoClicker timing:** measures swing interval regularity using the coefficient of variation.
  Human input can be regular too; this remains a weak signal.
- **Inventory macro timing:** measures inventory action interval regularity. It is not proof.
- **AutoCrystal / AutoAnchor bursts:** counts server-observed interactions in short windows.
  Legitimate fast play can produce the same pattern.
- **Movement speed outliers:** compares consecutive replay positions, not velocity impulses.
  It requires a sustained run above a conservative observation threshold. Teleports, world
  changes, large discontinuities, and nearby flight/game-mode/vehicle/riptide exemptions are
  excluded. Effects, vehicles, elytra, server plugins, and unrecorded context can still affect it.
- **Combat context:** summarizes successful attack and swing observations without interpreting
  raw hit counts as proof of automated combat.
- **Action context:** summarizes damage, attacks, swings, inventory, hotbar, block actions,
  crystal/anchor use, sprint/sneak toggles, and movement exemption events.
- **Signal fusion:** combines the strongest finding per independent signal family into a
  manual-review priority index. It is explicitly not a probability or a cheat verdict.

## Memory and CPU bounds

- At most 512 compact AI events per player in the recorder's in-memory timeline.
- Each clip contains at most 512 AI events.
- Event analysis examines at most 512 events in a 60-second window.
- Movement analysis examines at most 512 frames from the selected clip.
- The replay recorder has bounded per-player frame history and a bounded background writer queue.
- Analysis is performed only after an administrator requests the AI report for a selected clip.
- No persistent model, embedding index, GPU context, or network client is allocated.

This is a low-allocation design, not a measured hard process-wide RAM guarantee. Actual memory
depends on online player count, replay configuration, other plugin modules, and JVM overhead.
Measure heap usage on a representative test server before setting a hard RAM claim.

## Replay compatibility

New clips use replay format version 2. New AI event enum values are appended so existing
version-2 event ordinals remain stable. The reader continues to accept version-1 clips
(movement only) and version-2 clips (movement plus server events).

## Coverage and limitations

The AI modules are a subset of the cheat-family catalogue, not a universal detector. Bukkit/Paper
does not expose every client packet or private client state. Some cheat families require packet
integration; others cannot be reliably identified by a server plugin alone.

Every finding describes observed server-side patterns. It is not proof, not a calibrated
probability, and must not trigger an automatic ban. Administrators should review the exact clip,
server conditions, and independent evidence. The AI module does not punish players.
