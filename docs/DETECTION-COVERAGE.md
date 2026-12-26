# PlayerCHEATSstats — detection coverage and cheat catalogue

PlayerCHEATSstats uses evidence-based analysis. A small number of high-confidence checks can cancel the specific invalid action (for example, impossible movement packets or extreme reach hits); most statistical signals remain evidence-only. The optional punishment module is disabled by default and requires corroborated evidence.

## Cheat-family catalogue

The Java registry `CheatCatalog` contains named families, their evidence source, and an honest coverage state. It is a coverage map, not a claim that every family has a complete detector.

Coverage states:
- **SIGNAL_ACTIVE** — the current Paper event layer measures a relevant signal.
- **PARTIAL_SIGNAL** — related patterns can be measured, but they are not sufficient to prove the named cheat.
- **PACKET_INTEGRATION_REQUIRED** — reliable observation needs a read-only packet integration.
- **NOT_RELIABLY_OBSERVABLE** — ordinary Paper events do not provide enough information to make a useful claim.

The catalogue currently includes more than 50 families across combat, aim, movement, mining, world interaction, inventory, automation, network and exploit behaviour. Each entry has a stable id, family, coverage, observed signal and limitation. New entries must not be marked active merely because a name exists.

## Signals measured from Paper 1.21.11 events

| Area | Signals | Evidence notes |
|---|---|---|
| Movement | Sustained speed, hovering, unusual ascent, movement through cobwebs | Movement is evaluated with server-side conditions and exemptions. |
| Combat | Melee reach, attack/swing rate, attack intervals, multi-target timing, hits outside view, repeated hits without line of sight, rapid crystal/anchor interactions, repeated totem pops | Crystal/anchor/totem patterns are weak automation indicators, not proof. |
| Aim | Horizontal and vertical camera snap timing, repeated yaw steps, repeated pitch steps, near-perfect tracking of moving targets | Sensitivity, mouse polling, accessibility devices and skilled play can resemble them. |
| Interaction | Placement rate, repeated interaction rhythm, block-interaction distance, inventory click rate, repeated behind/below placement geometry while moving | Scaffold geometry is a partial signal; legal bridging can look similar. |
| Mining | Server-estimated break speed, instant-break decision, hidden-ore ratio | Ore ratios remain weak evidence. |
| Replay AI | AutoTotem timing, click/inventory rhythm, crystal/anchor bursts, fast mining/placement/interaction bursts, movement outliers | Short bursts and regular rhythms are weak signals; legal building, mining, combat and server conditions can look similar. |
| Behaviour | Per-player baselines and repetitive activity | New players need sufficient samples. |

## Important limitations

- AutoTotem: records totem activation and fast offhand replacement visible through hand-swap/inventory events. Repeated fast replacements are a partial signal only; a manual hotkey swap can look identical.
- AutoCrystal and AutoAnchor: use bursts are measurable; legitimate fast combat can look similar.
- KillAura, TriggerBot, AutoClicker and AimAssist: attack/camera patterns are partial signals, not proof.
- NoFall and AntiKnockback: need complete velocity, collision, landing and damage correlation.
- Blink, Freecam, Ghost Hand, packet spoofing and inventory protocol exploits: require dedicated packet-level observation. Timer currently has only a conservative sustained movement-packet cadence signal, not full client-tick prediction.
- Scaffold: a new geometry signal counts repeated placements behind/below a moving player; legitimate bridging can produce the same pattern, so it remains partial evidence. Tower detection remains limited because legal jump-building overlaps it.
- X-Ray and CaveFinder: discovery ratios are statistical hints only.
- Generic macros and bots: repetitive actions alone do not prove automation.

## Score and evidence policy

1. CSS is an anomaly score, not a probability.
2. Detection Confidence describes measurement quality and observation volume.
3. One weak signal must not be treated as proof.
4. Ping, TPS/MSPT, grace periods, legal game mechanics and server modifications are considered.
5. Individual weak signals are not proof. The optional punishment module is disabled by default and requires high scores plus evidence from multiple independent categories.
6. ALT/IP correlation is not proof of shared ownership. Raw IP addresses must not appear in evidence or reports.

## Packet integration

The optional PacketEvents adapter monitors movement packet cadence and validates movement coordinates and rotations. It cancels structurally impossible values (non-finite values or beyond hard protocol/world bounds) before they reach normal event processing. A Timer-like cadence signal requires five consecutive one-second windows at 24+ movement packets/s; this remains evidence-only and does not directly ban. It requires the separate PacketEvents plugin (2.11.0 or newer; 2.11.0 added Minecraft 1.21.11 support). PacketEvents is a `softdepend`, so the main plugin continues to work without it.

This packet adapter is not a full packet prediction engine. BadPackets subtypes, Blink, Freecam, NoFall, AntiKnockback, packet-order validation, and packet-level interaction validation still need dedicated stateful checks and tests.

## Packet integration roadmap

Further packet-level coverage should be implemented as a separate, optional adapter for the target Paper version. It should observe only protocol metadata required for detection, must not capture raw keystrokes, and should cancel packets only for protocol-impossible values with dedicated regression tests. Packet-only catalogue entries remain marked as requiring integration until actual listeners, tests and compatibility checks exist.
