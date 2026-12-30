package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.data.ExileXp;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * CelesTech's implants on Core's body (#939, #3389). CelesTech keeps its surgery (the implant table, the chair, its
 * zones and body energy); Core sets how strongly each implant works and exposes installed implants to the mirror and
 * {@code /exile implant list}. Every attribute an implant writes is scaled by the health of the body part its zone sits
 * in ({@link com.cybersicilian.exile.rules.implant.ImplantConfig#strength}, the same rule as Core's own implants):
 * cortex and nerves the head, the torso the torso, arms and hands both arms, legs both legs, skeleton and skin the
 * whole body. The learning implant boosts skill XP ({@link ExileXp#boost}) instead of vanilla XP. CelesTech is named
 * by string, so Exile Core needs no CelesTech on its compile path; with its API changed, the bridge logs once and stays off.
 */
public final class CelestechImplants {
    private static final String PKG = "com.crist.celestech.implantes.";
    /** CelesTech's modifier ids: {@code celestech:implante/<family>/<attribute path>}. */
    private static final String PREFIX = "implante/";

    /** One installed CelesTech implant surfaced for the mirror and {@code /exile implant list} (#3389). */
    public record Entry(String familyId, int tier, String zone, Component name) {}

    private static volatile boolean ready;
    private static MethodHandle apply, data, installed, familia, active, param, params, spend, installedTier, upgradeTier;
    private static Object learning;
    private static MethodHandle energy, capacity, charge;
    private static final Map<String, String> ZONE = new HashMap<>();
    private static final Map<String, Object> FAMILIES = new HashMap<>();
    /** The last strengths written per player, so CelesTech rewrites its modifiers only when a part's health moved. */
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();
    /**
     * The player whose surgery CelesTech is checking. Its socket rule ({@code ReglasZona.abiertos}) takes only the chair's
     * level, so the mixins that know the patient set it around the check ({@link #beginSurgery}).
     */
    private static final ThreadLocal<Player> PATIENT = new ThreadLocal<>();
    /** CelesTech's sockets per zone ({@code ReglasZona.ZOCALOS}); its chair screen draws this many. */
    private static int zoneSockets = 3;

    private CelestechImplants() {}

    /** Called once with CelesTech loaded: finds its implant API and registers the learning implant's XP boost. */
    public static void init() {
        try {
            MethodHandles.Lookup l = MethodHandles.publicLookup();
            Class<?> util = Class.forName(PKG + "UtilImplantes"), family = Class.forName(PKG + "FamiliaImplante");
            Class<?> upgrade = Class.forName(PKG + "Mejora"), datos = Class.forName(PKG + "DatosImplantes");
            Class<?> instCls = Class.forName(PKG + "DatosImplantes$Instalado");
            apply = l.findStatic(Class.forName(PKG + "EfectosImplantes"), "aplicar", MethodType.methodType(void.class, Player.class));
            data = l.findStatic(util, "datos", MethodType.methodType(datos, Player.class));
            installed = l.findVirtual(datos, "todoInstalado", MethodType.methodType(List.class));
            familia = l.findVirtual(instCls, "familia", MethodType.methodType(String.class));
            active = l.findStatic(util, "activa", MethodType.methodType(upgrade, Player.class, family));
            param = l.findVirtual(upgrade, "param", MethodType.methodType(double.class, String.class));
            params = l.findVirtual(upgrade, "params", MethodType.methodType(Map.class));
            spend = l.findStatic(Class.forName(PKG + "EnergiaCuerpo"), "gastar", MethodType.methodType(boolean.class, Player.class, double.class));
            MethodHandle id = l.findVirtual(family, "id", MethodType.methodType(String.class));
            MethodHandle zone = l.findVirtual(family, "zona", MethodType.methodType(Class.forName(PKG + "ZonaCuerpo")));
            for (Object f : family.getEnumConstants()) {
                String fid = (String) id.invoke(f);
                ZONE.put(fid, ((Enum<?>) zone.invoke(f)).name());
                FAMILIES.put(fid, f);
            }
            learning = family.getField("APRENDIZAJE").get(null);
            installedTier = optionalInt(l, instCls, "nivel", "grado", "tier", "level");
            upgradeTier = optionalInt(l, upgrade, "nivel", "grado", "tier", "level");
            zoneSockets = Class.forName("com.crist.celestech.silla.ReglasZona").getField("ZOCALOS").getInt(null);
        } catch (Throwable e) {
            ExileCore.LOGGER.error("CelesTech implants stay off Core's body: its implant API changed ({})", e.toString());
            return;
        }
        // Keep attribute and surgery support even if a future power API changes.
        try {
            var power = Class.forName(PKG + "EnergiaCuerpo");
            var l = MethodHandles.publicLookup();
            var read = MethodType.methodType(double.class, Player.class);
            energy = l.findStatic(power, "energia", read);
            capacity = l.findStatic(power, "capacidad", read);
            charge = l.findStatic(power, "cargar", MethodType.methodType(double.class, Player.class, double.class));
        } catch (ReflectiveOperationException unavailable) {
            ExileCore.LOGGER.warn("Implant power API unavailable: {}", unavailable.toString());
        }
        ready = true;
        ExileXp.boost(CelestechImplants::learningBoost);
    }

    private static MethodHandle optionalInt(MethodHandles.Lookup l, Class<?> owner, String... names) {
        for (String n : names) {
            try { return l.findVirtual(owner, n, MethodType.methodType(int.class)); }
            catch (ReflectiveOperationException ignored) {}
        }
        return null;
    }

    /** Whether the bridge found CelesTech's implant API. */
    public static boolean ready() { return ready; }

    /** Marks {@code patient} as the one CelesTech's next socket checks on this thread are for. */
    public static void beginSurgery(Player patient) { PATIENT.set(patient); }

    /** Ends {@link #beginSurgery}: checks fall back to CelesTech's own number. */
    public static void endSurgery() { PATIENT.remove(); }

    /**
     * The sockets open in each CelesTech zone for the patient being checked (#3389): {@code opened}, what the chair's
     * level opens, plus the frame's {@code frame_slots} once it is fitted, never past CelesTech's three. Without a known
     * patient, CelesTech's own number.
     */
    public static int sockets(int opened) {
        Player patient = PATIENT.get();
        return patient == null ? opened : sockets(patient, opened);
    }

    /** {@link #sockets(int)} for {@code patient}. On a client it reads the frame flag the server synced (ImplantData.Sync). */
    public static int sockets(Player patient, int opened) {
        return ImplantSettings.rules().sockets(opened, zoneSockets, Implants.data(patient).loadout().frame());
    }

    /** {@code mod} as it works on {@code player}'s body: its amount times the strength of the part its family sits in. */
    public static AttributeModifier scaled(Player player, AttributeModifier mod) {
        if (!ready || !(player instanceof ServerPlayer sp)) return mod;
        String path = mod.id().getPath();
        if (!path.startsWith(PREFIX)) return mod;
        int end = path.indexOf('/', PREFIX.length());
        String zone = ZONE.get(end < 0 ? path.substring(PREFIX.length()) : path.substring(PREFIX.length(), end));
        double s = zone == null || CyberneticsPerks.isHardenedShielded(sp) ? 1 : strength(ExileBody.health(sp), zone);
        return s >= 1 ? mod : new AttributeModifier(mod.id(), mod.amount() * s, mod.operation());
    }

    /** Once a second: when a part's health has moved, CelesTech rewrites its implants' modifiers (through {@link #scaled}). */
    public static void tick(ServerPlayer player) {
        if (!ready || count(player) == 0) {
            LAST.remove(player.getUUID());
            return;
        }
        BodyHealth body = ExileBody.health(player);
        long key = com.cybersicilian.exile_core.skills.FieldMedicine.standby(player) ? 2
                : CyberneticsPerks.isHardenedShielded(player) ? 1 : 0;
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

    static double stored(ServerPlayer player) {
        if (!ready || energy == null) return 0;
        try {
            return (double) energy.invoke((Player)player);
        } catch (Throwable t) {
            throw new IllegalStateException("CelesTech energy read failed",t);
        }
    }

    static double limit(ServerPlayer player) {
        if (!ready || capacity == null) return 0;
        try {
            return (double) capacity.invoke((Player)player);
        } catch (Throwable t) {
            throw new IllegalStateException("CelesTech capacity read failed",t);
        }
    }

    static boolean canCharge() {
        return ready && charge != null;
    }

    static double supply(ServerPlayer player,int amount) {
        if (!canCharge() || amount<=0) return 0;
        try {
            return (double) charge.invoke((Player)player,(double)amount);
        } catch (Throwable t) {
            throw new IllegalStateException("CelesTech charge failed",t);
        }
    }

    /** The installed family must be switched on, functional and supplied with energy. */
    static boolean powered(Player player,String id) {
        if (!ready || !FAMILIES.containsKey(id)) return false;
        try {
            return active.invoke(player,FAMILIES.get(id)) != null;
        } catch (Throwable t) {
            throw new IllegalStateException("CelesTech implant lookup failed",t);
        }
    }

    public static void refresh(ServerPlayer p) {
        LAST.remove(p.getUUID());
        tick(p);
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

    /** CelesTech implants installed on {@code player} whose zone sits in {@code part} (#3389). */
    public static List<Entry> installedIn(Player player, BodyPart part) {
        List<?> all = installed(player);
        if (all.isEmpty()) return List.of();
        List<Entry> out = new ArrayList<>();
        for (Object i : all) {
            String fid = familyOf(i);
            String zone = ZONE.getOrDefault(fid, "");
            if (!inPart(zone, part)) continue;
            int tier = tierOf(player, i, fid);
            out.add(new Entry(fid, tier, zone, displayName(fid, tier)));
        }
        return out;
    }

    /** Whether a CelesTech {@code zone} maps to {@code part} for the mirror and list readout. */
    static boolean inPart(String zone, BodyPart part) {
        return switch (zone) {
            case "CORTEZA", "NERVIOSO" -> part == BodyPart.HEAD;
            case "TORSO" -> part == BodyPart.TORSO;
            case "BRAZOS", "MANOS" -> part == BodyPart.LEFT_ARM || part == BodyPart.RIGHT_ARM;
            case "PIERNAS" -> part == BodyPart.LEFT_LEG || part == BodyPart.RIGHT_LEG;
            default -> !zone.isEmpty() && part == BodyPart.TORSO;
        };
    }

    private static int tierOf(Player player, Object installedImplant, String fid) {
        try {
            if (installedTier != null) return Math.max(1, (int) installedTier.invoke(installedImplant));
            Object fam = FAMILIES.get(fid);
            if (upgradeTier != null && fam != null) {
                Object upg = active.invoke(player, fam);
                if (upg != null) return Math.max(1, (int) upgradeTier.invoke(upg));
            }
        } catch (Throwable ignored) {}
        return 1;
    }

    private static Component displayName(String fid, int tier) {
        return item(fid, tier).map(Item::getDescription).orElseGet(() -> Component.literal(fid.replace('_', ' ')));
    }

    /** The CelesTech item that is family {@code fid} at {@code tier} (its tier I item when that tier has none). */
    public static Optional<Item> item(String fid, int tier) {
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(
                ResourceLocation.fromNamespaceAndPath("celestech", "implante_" + fid + "_" + Math.max(1, tier)));
        if (item.isEmpty() && tier != 1) {
            item = BuiltInRegistries.ITEM.getOptional(
                    ResourceLocation.fromNamespaceAndPath("celestech", "implante_" + fid + "_1"));
        }
        return item;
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
