package com.cybersicilian.exile_frontier.wake;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * The boss ladder as the Wake Hall's Reckoning Board reads it (docs/bosses/README.md, "The ladder"): which boss
 * stands on which act's rung, and which world flag says it has fallen. Every
 * {@code data/<namespace>/exile/boss_ladder/*.json} of every mod adds rungs:
 * <pre>{ "rungs": [ { "act": 1, "entity": "exile_frontier:tolling_ring" },
 *                { "act": 6, "entity": "minecraft:warden", "flag": "boss/warden" } ] }</pre>
 * {@code flag} defaults to {@code boss/<entity path>}, the name Frontier's bosses already set on death. A rung whose
 * entity isn't registered (a boss not built yet, a mod not installed) is left off, so the board grows as bosses land
 * and never shows a fight the world can't hold. A ladder boss's death sets its flag here too, so bosses that set no
 * flag of their own (the vanilla reworks, other mods' bosses) still mark their rung.
 */
public final class BossLadder extends SimpleJsonResourceReloadListener {
    public static final BossLadder INSTANCE = new BossLadder();
    /** Acts with a rung on the board: 1 to 10 (Act 0 has no boss). */
    public static final int ACTS = 10;

    /** One boss on one act's rung. */
    public record Rung(int act, ResourceLocation entity, String flag) {
    }

    private static volatile List<Rung> rungs = List.of();

    private BossLadder() {
        super(new Gson(), "exile/boss_ladder");
    }

    /** The loaded rungs, in act order (file order within an act). */
    public static List<Rung> rungs() {
        return rungs;
    }

    private static final ResourceLocation ENDER_DRAGON = ResourceLocation.withDefaultNamespace("ender_dragon");

    /**
     * Whether this rung's boss has fallen in this world. The Ender Dragon also counts as fallen when the End
     * remembers killing it, so a world whose dragon died before the board existed still lights Act 8.
     */
    public static boolean fallen(MinecraftServer server, Rung rung) {
        if (FoundryData.get(server).hasFlag(rung.flag())) {
            return true;
        }
        if (rung.entity().equals(ENDER_DRAGON)) {
            ServerLevel end = server.getLevel(net.minecraft.world.level.Level.END);
            return end != null && end.getDragonFight() != null && end.getDragonFight().hasPreviouslyKilledDragon();
        }
        return false;
    }

    @Override
    protected void apply(java.util.Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Rung> loaded = new ArrayList<>();
        files.forEach((file, json) -> {
            try {
                for (JsonElement e : json.getAsJsonObject().getAsJsonArray("rungs")) {
                    Rung rung = parse(e.getAsJsonObject());
                    if (rung != null) {
                        loaded.add(rung);
                    }
                }
            } catch (RuntimeException ex) {
                ExileFrontier.LOG.error("Bad boss ladder {}: {}", file, ex.getMessage());
            }
        });
        loaded.sort(Comparator.comparingInt(Rung::act)); // stable: file order holds within an act
        rungs = List.copyOf(loaded);
    }

    private static Rung parse(JsonObject o) {
        int act = o.get("act").getAsInt();
        if (act < 1 || act > ACTS) {
            throw new IllegalArgumentException("act " + act + " is outside 1-" + ACTS);
        }
        ResourceLocation entity = ResourceLocation.parse(o.get("entity").getAsString());
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(entity)) {
            if (ModList.get().isLoaded(entity.getNamespace()) && !entity.getNamespace().equals(ExileFrontier.MOD_ID)) {
                ExileFrontier.LOG.warn("Boss ladder names an unknown entity {}", entity);
            }
            return null; // not built yet, or its mod isn't installed: off the board until it is
        }
        String flag = o.has("flag") ? o.get("flag").getAsString() : "boss/" + entity.getPath();
        return new Rung(act, entity, flag);
    }

    /** A ladder boss fell: mark its rung, whoever or whatever killed it. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        for (Rung rung : rungs) {
            if (rung.entity().equals(type)) {
                FoundryData.get(level.getServer()).setFlag(rung.flag());
            }
        }
    }
}
