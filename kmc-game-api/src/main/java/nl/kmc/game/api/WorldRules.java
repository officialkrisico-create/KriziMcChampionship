package nl.kmc.game.api;

import org.bukkit.World;

import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.Map;

/**
 * Sets gamerules in a way that works on every server version the games run on.
 *
 * <p>Minecraft renamed its gamerules (the old {@code org.bukkit.GameRule.DO_MOB_SPAWNING} became
 * {@code org.bukkit.GameRules.SPAWN_MOBS}, {@code DO_DAYLIGHT_CYCLE} became {@code ADVANCE_TIME} and so on). A game that
 * was built against the old constant but runs on a newer server can die with a {@code NoSuchFieldError} — an
 * {@code Error}, which a normal {@code catch (Exception)} does not even catch. This class looks the rule up by name at
 * run time: first the new name, then the old constant, then the legacy string name, and never throws.
 */
public final class WorldRules {

    /** The rules the games use: new constant name, old constant name, legacy string name. */
    public enum Rule {
        SPAWN_MOBS("SPAWN_MOBS", "DO_MOB_SPAWNING", "doMobSpawning"),
        ADVANCE_TIME("ADVANCE_TIME", "DO_DAYLIGHT_CYCLE", "doDaylightCycle"),
        ADVANCE_WEATHER("ADVANCE_WEATHER", "DO_WEATHER_CYCLE", "doWeatherCycle"),
        KEEP_INVENTORY("KEEP_INVENTORY", "KEEP_INVENTORY", "keepInventory"),
        IMMEDIATE_RESPAWN("IMMEDIATE_RESPAWN", "DO_IMMEDIATE_RESPAWN", "doImmediateRespawn"),
        NATURAL_REGENERATION("NATURAL_HEALTH_REGENERATION", "NATURAL_REGENERATION", "naturalRegeneration"),
        MOB_GRIEFING("MOB_GRIEFING", "MOB_GRIEFING", "mobGriefing");

        final String modern, legacyConstant, legacyName;

        Rule(String modern, String legacyConstant, String legacyName) {
            this.modern = modern;
            this.legacyConstant = legacyConstant;
            this.legacyName = legacyName;
        }
    }

    private static final Map<Rule, Object> RESOLVED = new EnumMap<>(Rule.class);

    private WorldRules() { }

    /** Sets a boolean gamerule. @return true when it was set, false when this server knows no such rule */
    public static boolean set(World world, Rule rule, boolean value) {
        if (world == null) return false;
        try {
            Object key = resolve(rule);
            if (key != null) {
                Method m = World.class.getMethod("setGameRule", Class.forName("org.bukkit.GameRule"), Object.class);
                Object r = m.invoke(world, key, value);
                return !(r instanceof Boolean b) || b;
            }
        } catch (Throwable ignored) { /* fall through to the legacy string name */ }
        Object r = legacy(world, "setGameRuleValue", new Class<?>[]{String.class, String.class}, rule.legacyName, String.valueOf(value));
        return r instanceof Boolean b && b;
    }

    /** The current value of a boolean gamerule, or null when it can not be read. */
    public static Boolean get(World world, Rule rule) {
        if (world == null) return null;
        try {
            Object key = resolve(rule);
            if (key != null) {
                Method m = World.class.getMethod("getGameRuleValue", Class.forName("org.bukkit.GameRule"));
                Object v = m.invoke(world, key);
                if (v instanceof Boolean b) return b;
            }
        } catch (Throwable ignored) { /* fall through */ }
        Object v = legacy(world, "getGameRuleValue", new Class<?>[]{String.class}, rule.legacyName);
        return v instanceof String str ? Boolean.valueOf(str) : null;
    }

    /** The text-based methods are deprecated for removal: called by name, so nothing in the code refers to them. */
    private static Object legacy(World world, String method, Class<?>[] types, Object... args) {
        try {
            return World.class.getMethod(method, types).invoke(world, args);
        } catch (Throwable t) {
            return null;
        }
    }

    /** The server's constant for this rule (new class first, then the old one), or null. */
    private static synchronized Object resolve(Rule rule) {
        if (RESOLVED.containsKey(rule)) return RESOLVED.get(rule);
        Object found = field("org.bukkit.GameRules", rule.modern);
        if (found == null) found = field("org.bukkit.GameRule", rule.legacyConstant);
        RESOLVED.put(rule, found);
        return found;
    }

    private static Object field(String className, String fieldName) {
        try {
            return Class.forName(className).getField(fieldName).get(null);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Which constant names a rule is looked up under (new class, old class): used by the tests. */
    static String[] names(Rule rule) { return new String[]{rule.modern, rule.legacyConstant}; }
}
