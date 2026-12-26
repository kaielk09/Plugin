# PCS AI Engine

PCS AI is a deterministic, low-memory Java analysis engine. It does not load a neural
network, use a GPU/VRAM, contact external AI APIs, download models, or execute client code.
It analyzes bounded server observations and movement telemetry from the exact selected replay.

## Active analysis modules

- **AutoTotem timing:** matches totem activation with quick offhand replacement and ignores
  sequences containing a nearby manual offhand swap. Repeated matches remain a signal, not proof.
- **AutoClicker timing:** evaluates bounded swing intervals with both coefficient of variation
  and robust median absolute deviation (MAD). Invalid/very long intervals are excluded, and a
  stable cadence remains only a weak signal because human input and server tick timing can be regular.
- **Inventory macro timing:** uses the same robust timing statistics for inventory actions.
  It is not proof and is not promoted by timing alone.
- **AutoCrystal / AutoAnchor bursts:** counts server-observed interactions in short windows.
  Legitimate fast play can produce the same pattern.
- **Fast mining bursts:** counts block-break events in short windows. Efficient tools, haste,
  farms and legitimate mining can produce the same pattern; this is review evidence only.
- **Fast placement bursts:** counts block-place events in short windows. Bridging, building and
  server mechanics can produce the same pattern; it is not a Scaffold verdict.
- **Fast interaction bursts:** counts block-interaction events in short windows. Repeated
  legitimate use can look similar.
- **Signal fusion:** mining and placement bursts share an action-tempo domain so related
  signals do not get counted as independent proof.
- **Movement speed outliers:** compares consecutive replay positions, not velocity impulses.
  It requires a sustained run above a conservative observation threshold. Teleports, world
  changes, large discontinuities, and nearby flight/game-mode/vehicle/riptide exemptions are
  excluded. Damage/knockback, velocity changes, respawns, effects, vehicles, elytra, server plugins,
  and unrecorded context can still affect it.
- **Combat context:** summarizes successful attack and swing observations without interpreting
  raw hit counts as proof of automated combat.
- **Action context:** summarizes damage, attacks, swings, inventory, hotbar, block actions,
  crystal/anchor use, sprint/sneak toggles, and movement exemption events.
- **Signal fusion:** combines only positive findings and keeps correlated patterns in one domain
  (for example, AutoCrystal and AutoAnchor). Secondary independent domains contribute less than
  the strongest signal; two weak signals do not automatically become a repeated/high-priority
  verdict. The index is explicitly not a probability or a cheat verdict.

## Memory and CPU bounds

- At most 512 compact AI events per player in the recorder's in-memory timeline.
- Each clip contains at most 512 AI events.
- Event analysis examines at most 512 events in a 60-second window.
- Movement analysis examines at most 512 frames from the selected clip.
- The replay recorder has bounded per-player frame history and a bounded background writer queue.
- Analysis is performed only after an administrator requests the AI report for a selected clip.
- Replay decoding and the bounded analysis run on the existing single replay worker thread;
  no additional AI thread pool is created and Paper's main thread only updates the GUI.
- No persistent model, embedding index, GPU context, or network client is allocated.

This is a low-allocation design, not a measured hard process-wide RAM guarantee. Actual memory
depends on online player count, replay configuration, other plugin modules, and JVM overhead.
Measure heap usage on a representative test server before setting a hard RAM claim.

## Replay compatibility

New clips use replay format version 2. New AI event enum values (including velocity and respawn
context) are appended so existing version-2 event ordinals remain stable. The reader continues to accept version-1 clips
(movement only) and version-2 clips (movement plus server events).

## Coverage and limitations

The AI modules are a subset of the cheat-family catalogue, not a universal detector. Bukkit/Paper
does not expose every client packet or private client state. Some cheat families require packet
integration; others cannot be reliably identified by a server plugin alone.

Every finding describes observed server-side patterns. It is not proof, not a calibrated
probability, and must not trigger an automatic ban. Administrators should review the exact clip,
server conditions, and independent evidence. The AI module does not punish players.
