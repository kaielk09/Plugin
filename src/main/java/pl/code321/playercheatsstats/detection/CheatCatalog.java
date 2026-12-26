package pl.code321.playercheatsstats.detection;

import java.util.List;

/**
 * Honest coverage catalogue. A catalogue entry is not itself a detector:
 * status describes what the current Paper event layer can observe.
 */
public final class CheatCatalog {
    /** Uses the same six categories as the existing inventory GUI. */
    public enum Family {
        COMBAT, AIM, MOVEMENT, INTERACTION, MINING, BEHAVIOR
    }

    public enum Coverage {
        SIGNAL_ACTIVE, PARTIAL_SIGNAL, PACKET_INTEGRATION_REQUIRED, NOT_RELIABLY_OBSERVABLE
    }

    public record Entry(String id, String displayName, Family family, Coverage coverage,
                        String observedSignal, String limitation) { }

    private static final List<Entry> ENTRIES = List.of(
        e("killaura","KillAura",Family.COMBAT,Coverage.PARTIAL_SIGNAL,"attack rate, target switching, hit direction","No authoritative client attack-intent data in Bukkit."),
        e("triggerbot","TriggerBot",Family.COMBAT,Coverage.PARTIAL_SIGNAL,"attack timing after target visibility changes","Legitimate reaction times overlap."),
        e("autoclicker","AutoClicker",Family.COMBAT,Coverage.PARTIAL_SIGNAL,"swing and attack interval distributions","Mouse input is not visible to the server."),
        e("reach","Reach",Family.COMBAT,Coverage.SIGNAL_ACTIVE,"distance to target bounding box","Latency and target movement require tolerance."),
        e("aimassist","AimAssist",Family.AIM,Coverage.PARTIAL_SIGNAL,"yaw/pitch steps and target tracking","Sensitivity and input hardware vary."),
        e("aimbot","Aimbot",Family.AIM,Coverage.PARTIAL_SIGNAL,"snap and tracking anomalies","No single camera pattern proves automation."),
        e("velocity","Velocity / AntiKnockback",Family.MOVEMENT,Coverage.NOT_RELIABLY_OBSERVABLE,"damage and velocity correlation is incomplete","Other plugins and movement mechanics modify velocity."),
        e("antiknockback","AntiKnockback",Family.MOVEMENT,Coverage.NOT_RELIABLY_OBSERVABLE,"partial damage/velocity context","Needs packet and physics correlation."),
        e("noslow","NoSlow",Family.MOVEMENT,Coverage.PARTIAL_SIGNAL,"movement while using slowing items","Server mechanics and effects alter expected speed."),
        e("speed","Speed",Family.MOVEMENT,Coverage.SIGNAL_ACTIVE,"sustained movement excess","Must account for effects, attributes and terrain."),
        e("fly","Fly",Family.MOVEMENT,Coverage.PARTIAL_SIGNAL,"hover and ascent patterns","Flight permissions and special movement need exemptions."),
        e("flight","Flight",Family.MOVEMENT,Coverage.PARTIAL_SIGNAL,"vertical movement consistency","Not every flight mode is distinguishable from legal movement."),
        e("jesus","Jesus",Family.MOVEMENT,Coverage.PARTIAL_SIGNAL,"movement over fluid surfaces","Boats, effects and server mechanics can resemble it."),
        e("spider","Spider",Family.MOVEMENT,Coverage.PARTIAL_SIGNAL,"repeated unusual ascent near walls","Climbing and collision changes are confounders."),
        e("step","Step",Family.MOVEMENT,Coverage.PARTIAL_SIGNAL,"vertical displacement patterns","Slabs, stairs and server step settings matter."),
        e("nofall","NoFall",Family.MOVEMENT,Coverage.NOT_RELIABLY_OBSERVABLE,"landing and damage context","Damage may be changed by plugins or game rules."),
        e("timer","Timer",Family.MOVEMENT,Coverage.PACKET_INTEGRATION_REQUIRED,"packet and tick cadence","Bukkit event cadence is insufficient."),
        e("blink","Blink",Family.MOVEMENT,Coverage.PACKET_INTEGRATION_REQUIRED,"movement packet gaps and bursts","Requires packet-level observation."),
        e("desync","Desync",Family.MOVEMENT,Coverage.PACKET_INTEGRATION_REQUIRED,"client/server movement divergence","Requires packet-level state."),
        e("scaffold","Scaffold",Family.INTERACTION,Coverage.PARTIAL_SIGNAL,"repeated block placement behind/below a moving player","Legitimate bridging can produce the same geometry; never use this signal alone for punishment."),
        e("tower","Tower",Family.MOVEMENT,Coverage.PARTIAL_SIGNAL,"vertical placement/movement sequences","Block types and jump mechanics matter."),
        e("fastplace","FastPlace",Family.INTERACTION,Coverage.PARTIAL_SIGNAL,"block placement intervals","Creative mode and server settings matter."),
        e("fastbreak","FastBreak",Family.MINING,Coverage.SIGNAL_ACTIVE,"estimated versus observed break duration","Tool, haste, effects and block state are accounted for."),
        e("nuker","Nuker",Family.MINING,Coverage.PARTIAL_SIGNAL,"break density and spatial clustering","Explosions, haste and efficient mining overlap."),
        e("xray","X-Ray",Family.MINING,Coverage.PARTIAL_SIGNAL,"hidden ore discovery ratios","World generation and exploration create false positives."),
        e("cavefinder","CaveFinder",Family.MINING,Coverage.PARTIAL_SIGNAL,"ore and cave discovery distribution","Statistical evidence only."),
        e("autototem","AutoTotem",Family.COMBAT,Coverage.PARTIAL_SIGNAL,"totem pop followed by fast server-visible offhand replacement","Manual hotkey swaps can look identical; packet/client intent is unavailable."),
        e("autocrystal","AutoCrystal",Family.COMBAT,Coverage.PARTIAL_SIGNAL,"crystal placement/use bursts","Fast legitimate combat overlaps."),
        e("autoanchor","AutoAnchor",Family.COMBAT,Coverage.PARTIAL_SIGNAL,"anchor interaction bursts","Fast legitimate combat overlaps."),
        e("autorespawn","AutoRespawn",Family.BEHAVIOR,Coverage.PACKET_INTEGRATION_REQUIRED,"respawn request timing","Needs packet/event timing correlation."),
        e("autopot","AutoPotion",Family.BEHAVIOR,Coverage.PARTIAL_SIGNAL,"potion use timing and combat context","Server cannot see the client's automation source."),
        e("autosoup","AutoSoup",Family.BEHAVIOR,Coverage.PARTIAL_SIGNAL,"consumption and inventory patterns","Legitimate rapid inventory actions overlap."),
        e("autofish","AutoFish",Family.BEHAVIOR,Coverage.PARTIAL_SIGNAL,"repetitive fishing event timing","Fishing conditions and macros overlap."),
        e("autoeat","AutoEat",Family.BEHAVIOR,Coverage.PARTIAL_SIGNAL,"food use timing and saturation context","Server cannot observe client intent."),
        e("inventorymove","InventoryMove",Family.INTERACTION,Coverage.PACKET_INTEGRATION_REQUIRED,"movement while inventory UI is open","Requires reliable inventory packet state."),
        e("inventorymacro","Inventory Macro",Family.INTERACTION,Coverage.PARTIAL_SIGNAL,"click cadence and repeated slot patterns","Human repetition can look similar."),
        e("fastloot","FastLoot",Family.INTERACTION,Coverage.PARTIAL_SIGNAL,"container click cadence","Container type and latency matter."),
        e("dupe","Duplication Exploits",Family.INTERACTION,Coverage.PACKET_INTEGRATION_REQUIRED,"inventory transaction consistency","Requires protocol and server transaction instrumentation."),
        e("freecam","Freecam",Family.MOVEMENT,Coverage.PACKET_INTEGRATION_REQUIRED,"camera/movement packet divergence","Not visible in ordinary Bukkit events."),
        e("ghosthand","Ghost Hand",Family.INTERACTION,Coverage.PACKET_INTEGRATION_REQUIRED,"block interaction packet context","Requires packet-level interaction validation."),
        e("phase","Phase",Family.MOVEMENT,Coverage.PARTIAL_SIGNAL,"collision and position anomalies","Vehicles, portals and custom collision alter results."),
        e("nofire","NoFire",Family.BEHAVIOR,Coverage.NOT_RELIABLY_OBSERVABLE,"fire damage context","Fire resistance and plugin damage changes overlap."),
        e("nofweb","Cobweb Bypass",Family.MOVEMENT,Coverage.SIGNAL_ACTIVE,"movement speed in cobwebs","Weaving and movement attributes are accounted for."),
        e("elytrafly","Elytra Movement",Family.MOVEMENT,Coverage.PARTIAL_SIGNAL,"glide trajectory and speed context","Legal rockets and server mechanics vary."),
        e("entityspeed","Entity Speed",Family.MOVEMENT,Coverage.PARTIAL_SIGNAL,"movement while mounted","Vehicle physics vary by server."),
        e("baritone","Pathing Bot",Family.BEHAVIOR,Coverage.PARTIAL_SIGNAL,"long-term repetitive route patterns","Legitimate farming and travel can overlap."),
        e("macro","Generic Macro",Family.BEHAVIOR,Coverage.PARTIAL_SIGNAL,"repetitive action sequences","No direct access to client macro software."),
        e("derp","Derp / Rotation Spoof",Family.AIM,Coverage.PACKET_INTEGRATION_REQUIRED,"rotation packet consistency","Requires packet-level rotation observations."),
        e("badpackets","BadPackets",Family.MOVEMENT,Coverage.PACKET_INTEGRATION_REQUIRED,"protocol order and malformed packet patterns","Requires a packet listener."),
        e("crasher","Packet Crash Attempts",Family.MOVEMENT,Coverage.PACKET_INTEGRATION_REQUIRED,"rate-limited malformed protocol patterns","Requires safe packet validation; never execute payloads."),
        e("scamtrade","Trade / Transaction Abuse",Family.INTERACTION,Coverage.PACKET_INTEGRATION_REQUIRED,"inventory transaction state","Needs protocol-aware transaction tracking."),
        e("fastbow","FastBow",Family.COMBAT,Coverage.PARTIAL_SIGNAL,"projectile charge/use timing","Item and server mechanics vary."),
        e("projectileaim","Projectile Aim Assist",Family.AIM,Coverage.PARTIAL_SIGNAL,"projectile trajectory and target tracking","Skill and prediction overlap."),
        e("autoclickblock","Auto Block",Family.COMBAT,Coverage.PARTIAL_SIGNAL,"block/use timing during combat","Combat style and item mechanics vary."),
        e("regen","Regeneration Manipulation",Family.BEHAVIOR,Coverage.PACKET_INTEGRATION_REQUIRED,"health update and action timing","Needs protocol-aware timing; potion/effect context required."),
        e("speedmine","SpeedMine",Family.MINING,Coverage.SIGNAL_ACTIVE,"break speed against server estimate","Already represented by fast-break signals."),
        e("instamine","InstantMine",Family.MINING,Coverage.PARTIAL_SIGNAL,"instant-break versus expected hardness","Creative and special tools must be excluded."),
        e("orevision","Ore Vision",Family.MINING,Coverage.PARTIAL_SIGNAL,"ore discovery distribution","Same limitations as X-Ray."),
        e("autobuild","AutoBuild",Family.INTERACTION,Coverage.PARTIAL_SIGNAL,"placement geometry and cadence","Blueprint building can be legitimate."),
        e("reachplace","Block Reach",Family.INTERACTION,Coverage.SIGNAL_ACTIVE,"distance to nearest collision-box point","Legal interaction range and ping tolerance apply."),
        e("fastinteract","FastInteract",Family.INTERACTION,Coverage.PARTIAL_SIGNAL,"interaction intervals","High tick rate and latency affect timing."),
        e("autocraft","AutoCraft",Family.BEHAVIOR,Coverage.PARTIAL_SIGNAL,"crafting transaction cadence","Crafting speed and macros overlap."),
        e("autoclickgui","GUI Automation",Family.INTERACTION,Coverage.PARTIAL_SIGNAL,"inventory click patterns","No direct view of client automation."),
        e("antiobfuscation","Client State Spoof",Family.MOVEMENT,Coverage.PACKET_INTEGRATION_REQUIRED,"client/server state mismatch","Requires packet-level state validation.")
    );

    private CheatCatalog() { }

    private static Entry e(String id, String name, Family family, Coverage coverage,
                           String signal, String limitation) {
        return new Entry(id, name, family, coverage, signal, limitation);
    }

    public static List<Entry> entries() { return ENTRIES; }
}
