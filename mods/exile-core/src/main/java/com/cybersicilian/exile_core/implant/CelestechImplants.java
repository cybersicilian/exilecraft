package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.data.ExileXp;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;

/**
 * CelesTech's implants on Core's body (#939). CelesTech keeps its surgery (the implant table, the chair, its zones and
 * body energy); Core sets how strongly each implant works. Every attribute an implant writes is scaled by the health of
 * the body part its zone sits in ({@link com.cybersicilian.exile.rules.implant.ImplantConfig#strength}, the same rule as Core's own implants): cortex and
 * nerves the head, the torso the torso, arms and hands both arms, legs both legs, skeleton and skin the whole body.
 * The learning implant boosts skill XP ({@link ExileXp#boost}) instead of vanilla XP. CelesTech is named by string, so
 * Exile Core needs no CelesTech on its compile path; with its API changed, the bridge logs once and stays off.
 */
public final class CelestechImplants {
    private static final String PKG = "com.crist.celestech.implantes.";
    /** CelesTech's modifier ids: {@code celestech:implante/<family>/<attribute path>}. */
    private static final String PREFIX = "implante/";

    private static volatile boolean ready;
    private static MethodHandle apply, data, installed, familia, active, param, params, spend;
    private static Object learning;
    private static final Map<String, String> ZONE = new HashMap<>();
    /** The last strengths written per player, so CelesTech rewrites its modifiers only when a part's health moved. */
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    private CelestechImplants() {}

    /** Called once with CelesTech loaded: finds its implant API and registers the learning implant's XP boost. */
    public static void init() {
        try {
            MethodHandles.Lookup l = MethodHandles.publicLookup();
            Class<?> util = Class.forName(PKG + "UtilImplantes"), family = Class.forName(PKG + "FamiliaImplante");
            Class<?> upgrade = Class.forName(PKG + "Mejora"), datos = Class.forName(PKG + "DatosImplantes");
            apply = l.findStatic(Class.forName(PKG + "EfectosImplantes"), "aplicar", MethodType.methodType(void.class, Player.class));
            data = l.findStatic(util, "datos", MethodType.methodType(datos, Player.class));
            installed = l.findVirtual(datos, "todoInstalado", MethodType.methodType(List.class));
            familia = l.findVirtual(Class.forName(PKG + "DatosImplantes$Instalado"), "familia", MethodType.methodType(String.class));
            active = l.findStatic(util, "activa", MethodType.methodType(upgrade, Player.class, family));
            param = l.findVirtual(upgrade, "param", MethodType.methodType(double.class, String.class));
            params = l.findVirtual(upgrade, "params", MethodType.methodType(Map.class));
            spend = l.findStatic(Class.forName(PKG + "EnergiaCuerpo"), "gastar", MethodType.methodType(boolean.class, Player.class, double.class));
            MethodHandle id = l.findVirtual(family, "id", MethodType.methodType(String.class));
            MethodHandle zone = l.findVirtual(family, "zona", MethodType.methodType(Class.forName(PKG + "ZonaCuerpo")));
            for (Object f : family.getEnumConstants()) ZONE.put((String) id.invoke(f), ((Enum<?>) zone.invoke(f)).name());
            learning = family.getField("APRENDIZAJE").get(null);
        } catch (Throwable e) {
            ExileCore.LOGGER.error("CelesTech implants stay off Core's body: its implant API changed ({})", e.toString());
            return;
        }
        ready = true;
        ExileXp.boost(CelestechImplants::learningBoost);
    }

    /** Whether the bridge found CelesTech's implant API. */
    public static boolean ready() { return ready; }

    /** {@code mod} as it works on {@code player}'s body: its amount times the strength of the part its family sits in. */
    public static AttributeModifier scaled(Player player, AttributeModifier mod) {
        if (!ready || !(player instanceof ServerPlayer sp)) return mod;
        String path = mod.id().getPath();
        if (!path.startsWith(PREFIX)) return mod;
        int end = path.indexOf('/', PREFIX.length());
        String zone = ZONE.get(end < 0 ? path.substring(PREFIX.length()) : path.substring(PREFIX.length(), end));
        double s = zone == null ? 1 : strength(ExileBody.health(sp), zone);
        return s >= 1 ? mod : new AttributeModifier(mod.id(), mod.amount() * s, mod.operation());
    }

    /** Once a second: when a part's health has moved, CelesTech rewrites its implants' modifiers (through {@link #scaled}). */
    public static void tick(ServerPlayer player) {
        if (!ready || count(player) == 0) {
            LAST.remove(player.getUUID());
            return;
        }
        BodyHealth body = ExileBody.health(player);
        long key = 0;
        for (String zone : new String[] {"CORTEZA", "TORSO", "BRAZOS", "PIERNAS", "PIEL"}) {
            key = key * 101 + Math.round(strength(body, zone) * 100);
        }
        Long last = LAST.put(player.getUUID(), key);
        if (last != null && last == key) return;
        try {
            apply.invoke((Player) player);
        } catch (Throwable t) {
            throw new IllegalStateException("CelesTech implant rewrite failed", t);
        }
    }

    /** How many CelesTech implants the player has installed (Cybernetics' credit, the head check). */
    public static int count(Player player) { return installed(player).size(); }

    /** Whether a CelesTech implant sits in the player's head (cortex or nerves). */
    public static boolean inHead(Player player) {
        for (Object i : installed(player)) {
            String zone = ZONE.get(familyOf(i));
            if ("CORTEZA".equals(zone) || "NERVIOSO".equals(zone)) return true;
        }
        return false;
    }

    private static List<?> installed(Player player) {
        if (!ready) return List.of();
        try {
            return (List<?>) installed.invoke(data.invoke(player));
        } catch (Throwable t) {
            throw new IllegalStateException("CelesTech implant read failed", t);
        }
    }

    private static String familyOf(Object installedImplant) {
        try {
            return (String) familia.invoke(installedImplant);
        } catch (Throwable t) {
            throw new IllegalStateException("CelesTech implant read failed", t);
        }
    }

    /**
     * The learning implant's skill XP multiplier: its {@code xp} percent, at its head's strength, paid from body energy
     * per award as CelesTech paid per vanilla XP pickup ({@code _uso}). 1 without it, or with the core flat.
     */
    @SuppressWarnings("unchecked")
    private static double learningBoost(ServerPlayer player) {
        try {
            Object upgrade = active.invoke((Player) player, learning);
            if (upgrade == null) return 1;
            double xp = (double) param.invoke(upgrade, "xp");
            if (xp <= 0) return 1;
            Double cost = ((Map<String, Double>) params.invoke(upgrade)).get("_uso");
            if (!(boolean) spend.invoke((Player) player, cost == null ? 0.0 : cost)) return 1;
            return 1 + xp / 100 * strength(ExileBody.health(player), "CORTEZA");
        } catch (Throwable t) {
            throw new IllegalStateException("CelesTech learning implant failed", t);
        }
    }

    /** The share an implant in CelesTech's {@code zone} works at, by its Core body part's health. */
    static double strength(BodyHealth body, String zone) {
        return ImplantSettings.rules().strength(switch (zone) {
            case "CORTEZA", "NERVIOSO" -> Implants.healthFraction(body, BodyPart.HEAD);
            case "TORSO" -> Implants.healthFraction(body, BodyPart.TORSO);
            case "BRAZOS", "MANOS" -> mean(body, BodyPart.LEFT_ARM, BodyPart.RIGHT_ARM);
            case "PIERNAS" -> mean(body, BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG);
            default -> mean(body, BodyPart.values());   // skeleton and skin run through the whole body
        });
    }

    private static double mean(BodyHealth body, BodyPart... parts) {
        double sum = 0;
        for (BodyPart p : parts) sum += Implants.healthFraction(body, p);
        return sum / parts.length;
    }
}
