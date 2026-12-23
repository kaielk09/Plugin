# PlayerCHEATSstats — detection coverage

PlayerCHEATSstats is a passive, evidence-based analytics plugin. It does not cancel gameplay events, change player movement, kick, ban, or punish players.

## Currently instrumented signals

| Area | Signals recorded | Important limitations |
|---|---|---|
| Movement | Sustained horizontal speed, hovering patterns, unusual ascent | Must account for effects, vehicles, liquids, elytra, knockback, server plugins and latency. |
| Combat | Attack intervals, high swing rate, repeated reach anomalies, multi-target timing, hits outside view | Bukkit events are not a complete packet timeline; latency and target movement can distort distances. |
| Aim | Repeated rotation-step patterns, snap-followed attacks, repeated very-low-angle hits on moving targets | Mouse DPI, sensitivity, frame rate and ordinary skilled play can resemble patterns. |
| Interaction | Placement rate, repeated interaction intervals, distant block interaction, inventory click rate | Client-side macros and server plugins can produce similar event sequences. |
| Mining | Break-time anomalies and hidden-ore ratios | Tool, enchantments, effects, haste, server configuration, veins and world generation matter. Ore ratios are weak evidence. |
| Behaviour | Per-player baselines, repeated activity patterns, deviations from historical rates | New players need sufficient samples; distance is not treated as a cheat signal by itself. |

## Other cheat families: current support status

These families must not be reported as detected unless a trustworthy signal is available:

- NoFall / anti-knockback: needs carefully correlated damage, velocity and landing observations; server plugins can alter these.
- Timer / packet-rate manipulation: Bukkit's high-level events do not expose enough packet timing to prove this reliably.
- Scaffold / bridging automation: placement patterns alone are not proof; requires movement, aim, placement-face and block-timing context.
- Nuker / fast-break variants: block-break events alone do not reveal all client-side actions; only measured break timing and mining patterns are currently scored.
- ChestStealer / inventory automation: click-rate observations are weak indicators, not proof.
- X-Ray: ore discovery ratios are only weak statistical signals; resource packs, seeds, caves and exploration routes can explain them.
- Freecam, ghost-hand, inventory exploits and packet spoofing: cannot be reliably confirmed from ordinary Bukkit events alone.
- AutoFish, AutoTotem, AutoSoup, macros and keybind automation: require longer contextual patterns and may be indistinguishable from legitimate repetitive play.

## Evidence policy

1. CSS is an anomaly score, not a probability that someone cheats.
2. Detection Confidence describes the quality and quantity of observations.
3. One event or one weak signal must never be treated as proof.
4. Ping, TPS/MSPT, grace periods, legal game mechanics and server modifications must be considered.
5. The plugin is monitor-only. No automatic punishments or gameplay interference.
6. ALT/IP correlation is not proof of shared ownership. The privacy configuration controls the existing salted-hash correlation; raw IP addresses must not be shown in evidence or reports.

## What is needed for broader coverage

Some families need a carefully reviewed packet-observation integration compatible with the target Paper version. That integration should be read-only, avoid raw packet/keystroke capture, and never cancel or modify packets. Without reliable packet-level context, the plugin should mark those families as unsupported or informational rather than invent detections.
