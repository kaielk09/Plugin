# Performance and memory notes

This document describes the memory/CPU safeguards in PlayerCHEATSstats. It does not claim a fixed RAM figure: actual usage depends on online player count, server event rate, JVM heap, other plugins, database size, and open GUI viewers.

## Optimizations in this pass

- Movement surroundings checks now return a primitive bit mask instead of allocating a new boolean array for every movement event. The same support, special-physics, and cobweb conditions are evaluated.
- Profile requests for the same UUID are coalesced while a database load is already in progress. Multiple admins/API consumers share one in-flight result instead of enqueueing duplicate full profile queries.
- GUI refreshes flush the same player's counters at most once per second even if multiple admins have that profile open. The normal detection sampling and scheduled flushes remain enabled.
- GUI auto-refresh now respects the configured interval up to 60 seconds. The default remains 2 seconds; setting a longer interval reduces repeated UI/database work without changing detection.
- Report generation uses a dedicated single-worker executor with a queue of eight jobs rather than the shared common pool. This prevents report spam from creating an unbounded number of concurrent background jobs.
- The build workflow cancels superseded builds on the same ref so multiple commits do not compete to publish the same JAR.

## Existing bounds retained

- Player session state is removed on quit.
- Player name cache is capped at 5,000 names.
- Loaded evidence, history, and session queries have explicit limits.
- Database work uses a bounded queue (configured in `database.yml`).
- Replay movement history is a bounded per-player ring-like deque; clip writing/loading uses a dedicated bounded queue.
- Replay files have per-player count, age, and total-storage limits.
- GUI click handling has a debounce and each menu allows only one profile refresh at a time.

## Detection preservation

This pass does not disable a detection module, raise a detection threshold, shorten an analysis window, reduce replay sampling frequency, or reduce evidence/history limits. The movement bit-mask change preserves the previous conditions. Profile-load coalescing shares identical concurrent reads; it does not skip detection or evidence writes.

## Measuring real RAM use

The plugin runs inside the Minecraft server JVM, so a server's total RAM figure includes Paper, worlds/chunks, entities, other plugins, JVM heap and native memory. A plugin cannot reliably report its own retained heap without a profiler. For a meaningful before/after comparison, use the same server build, player count, world, plugins, and activity level, and compare a Java Flight Recorder or heap histogram after warm-up. Do not infer plugin memory from the JAR file size.
