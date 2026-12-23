# PlayerCHEATSstats — detection coverage

PlayerCHEATSstats is a passive, evidence-based analytics plugin. It does not cancel gameplay events, change player movement, kick, ban, or punish players.

## Signals measured from Paper 1.21.11 events

| Area | Signals | Evidence notes |
|---|---|---|
| Movement | Sustained speed, hovering, unusual ascent, movement through cobwebs | Cobweb speed uses a separate window and accounts for movement-speed attribute and Weaving. Extreme measured excess is marked critical. |
| Combat | Melee reach, attack/swing rate, attack intervals, multi-target timing, hits outside view, repeated hits without line of sight, rapid crystal/anchor interactions, repeated totem pops | Reach uses the target bounding box, item attack-range component, ping and target velocity. Occluded hits require repeated hits on the same target. Crystal/anchor/totem patterns are weak automation indicators, not proof of AutoCrystal, AutoAnchor or AutoTotem. |
| Aim | Horizontal and vertical camera snap timing, repeated yaw steps, repeated pitch steps, near-perfect tracking of moving targets | Pitch-only movement is now measured as well as yaw. Patterns need repeated samples; sensitivity, mouse polling, accessibility devices and skilled play can resemble them. |
| Interaction | Placement rate, repeated interaction rhythm, block-interaction distance to the nearest point of the collision box (with bounded ping tolerance), inventory click rate | These are statistical signals, not proof of Scaffold or automation. |
| Mining | Server-estimated break speed, instant-break decision, hidden-ore ratio | Break-time estimates include tool, enchantments and potion effects through Paper's Block#getBreakSpeed. Extreme instant breaks require a slow server estimate and low ping. Ore ratios remain weak evidence. |
| Behaviour | Per-player baselines and repetitive activity | New players need sufficient samples; distance alone is not treated as a cheat signal. |

## Signal families not reliably provable with ordinary Bukkit events

The plugin must not claim confirmed detection for these without a trustworthy additional signal:

- NoFall and anti-knockback: need a complete correlation of velocity, collision, landing and damage; server plugins can change these.
- Timer and packet-rate manipulation: high-level Bukkit events do not expose enough packet timing.
- Scaffold: placement patterns can be produced by normal bridging and need more context than BlockPlaceEvent alone.
- Freecam, ghost-hand, packet spoofing and inventory protocol exploits: ordinary Bukkit events do not expose enough client protocol state.
- AutoTotem: Bukkit can observe a totem activation but cannot reliably see client-side offhand replacement timing; repeated pops are only a weak signal. AutoCrystal and AutoAnchor: repeated use events are measurable, but legitimate fast combat can look similar; the plugin labels these as patterns, not confirmed cheats.
- AutoFish, AutoSoup and generic macros: repetitive actions alone are not proof.
- X-Ray: ore discovery ratios are statistical hints only; caves, world generation, resource packs and exploration routes affect them.

## Score and evidence policy

1. CSS is an anomaly score, not a probability.
2. Detection Confidence describes measurement quality and observation volume.
3. One weak signal must not be treated as proof.
4. Ping, TPS/MSPT, grace periods, legal game mechanics and server modifications are considered.
5. The plugin is monitor-only and never automatically punishes players.
6. ALT/IP correlation is not proof of shared ownership. Raw IP addresses must not appear in evidence or reports.

## Further coverage

Broader coverage for packet-timing and client-protocol cheats requires a read-only packet observation integration compatible with the target Paper version. It must not capture raw keystrokes or alter/cancel packets. Until that exists, those families remain explicitly unsupported rather than being guessed from unrelated events.
