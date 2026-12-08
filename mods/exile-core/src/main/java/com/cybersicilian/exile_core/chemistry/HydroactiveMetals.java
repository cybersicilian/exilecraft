package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.chemistry.Hydroactive;
import com.cybersicilian.exile.rules.chemistry.Hydroactive.Reaction;
import com.cybersicilian.exile.rules.chemistry.Hydroactive.Wet;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Hydroactive metals in the world (#2768; rules: {@link Hydroactive}). Data {@code exile/hydroactive/*.json}:
 * <pre>{ "metals": [ { "items": "#exile_core:hydroactive/sodium", "element": "Na", "vigour": 2 } ] }</pre>
 * {@code items} an id, a {@code #tag} or a list of them; {@code element} the Chart symbol whose flame colours the
 * reaction (none: a plain flame); {@code vigour} 1 to 5. Any item joins by a row or by its metal's tag.
 *
 * <p>A dropped stack checks twice a second: wet (in water, or rained on) it goes off by chance, all of it at once, and
 * bursts or burns where it lay. A player in water is burnt each second by every hydroactive stack they carry, and part
 * of each stack is spent. Dry metal does nothing. Bursts hurt and light things but break no blocks.
 */
public final class HydroactiveMetals extends SimpleJsonResourceReloadListener {
    public static final HydroactiveMetals INSTANCE = new HydroactiveMetals();
    static final int ITEM_POLL = 10, PLAYER_POLL = 20;

    /** One hydroactive metal: its items, its vigour and the flame it burns with. */
    public record Metal(ElementChartData.Keys items, int vigour, @Nullable String element) {
        ParticleOptions flame() {
            ElementChartData.Entry e = element == null ? null : ElementChartData.entries().get(element);
            return e != null ? e.flame() : ParticleTypes.FLAME;
        }
    }

    private static volatile List<Metal> metals = List.of();

    private HydroactiveMetals() { super(new Gson(), "exile/hydroactive"); }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Post e) -> {
            if (e.getEntity() instanceof ItemEntity item && item.tickCount % ITEM_POLL == 0
                    && item.level() instanceof ServerLevel level) tickDropped(level, item);
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % PLAYER_POLL == 0) soak(p);
        });
    }

    public static List<Metal> metals() { return metals; }

    /** The hydroactive metal {@code s} is, or null. */
    @Nullable
    public static Metal of(ItemStack s) {
        if (s.isEmpty()) return null;
        for (Metal m : metals) if (m.items().matches(s)) return m;
        return null;
    }

    /** How wet an entity is: in water (its feet or its block), else rained on, else dry. */
    public static Wet wet(Entity e) {
        BlockPos at = e.blockPosition();
        if (e.isInWater() || e.level().getFluidState(at).is(FluidTags.WATER)) return Wet.WATER;
        return e.level().isRainingAt(at) || e.level().isRainingAt(at.above()) ? Wet.RAIN : Wet.DRY;
    }

    static void tickDropped(ServerLevel level, ItemEntity item) {
        Metal m = of(item.getItem());
        if (m == null || !item.isAlive()) return;
        double chance = Hydroactive.chancePerSecond(m.vigour(), wet(item)) * ITEM_POLL / 20.0;
        if (chance > 0 && level.getRandom().nextDouble() < chance) react(level, item, m);
    }

    /** The whole stack goes: it is spent, burns in its element's colour and, from sodium down, bursts. */
    static void react(ServerLevel level, ItemEntity item, Metal m) {
        Reaction r = Hydroactive.dropped(m.vigour(), item.getItem().getCount());
        item.discard();
        if (!r.happens()) return;
        double x = item.getX(), y = item.getY(), z = item.getZ();
        level.sendParticles(m.flame(), x, y + 0.2, z, 24, 0.25, 0.25, 0.25, 0.02);
        level.playSound(null, x, y, z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1f, 1.6f);
        if (r.blast() > 0) level.explode(null, x, y, z, r.blast(), r.fire(), Level.ExplosionInteraction.NONE);
        if (!r.fire()) return;
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, item.getBoundingBox().inflate(r.ignite())))
            if (!near.isInWater()) near.igniteForSeconds(4);
        BlockPos at = item.blockPosition();
        if (level.isEmptyBlock(at) && BaseFireBlock.canBePlacedAt(level, at, net.minecraft.core.Direction.UP))
            level.setBlockAndUpdate(at, BaseFireBlock.getState(level, at));
    }

    /**
     * A carrier in water is burnt by every hydroactive stack they carry, and part of each is spent; returns the harm
     * dealt (0 when dry or carrying none). Creative players are spared.
     */
    public static float soak(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator() || metals.isEmpty()) return 0;
        Wet w = wet(p);
        if (w != Wet.WATER) return 0;
        float harm = 0;
        ParticleOptions flame = null;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            Metal m = of(s);
            if (m == null) continue;
            harm += Hydroactive.carriedHarm(m.vigour(), s.getCount(), w);
            s.shrink(Hydroactive.carriedLoss(s.getCount(), w));
            if (flame == null) flame = m.flame();
        }
        if (harm <= 0) return 0;
        harm = Math.min(Hydroactive.MAX_HARM, harm);
        inv.setChanged();
        ServerLevel level = p.serverLevel();
        level.sendParticles(flame, p.getX(), p.getY() + 0.8, p.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
        level.playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 1.6f);
        p.hurt(level.damageSources().inFire(), harm);
        return harm;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Metal> out = new ArrayList<>();
        files.forEach((file, json) -> {
            for (JsonElement e : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "metals")) {
                try {
                    JsonObject o = e.getAsJsonObject();
                    List<String> keys = new ArrayList<>();
                    JsonElement items = o.get("items");
                    if (items.isJsonArray()) items.getAsJsonArray().forEach(k -> keys.add(k.getAsString()));
                    else keys.add(items.getAsString());
                    int vigour = GsonHelper.getAsInt(o, "vigour");
                    Hydroactive.chancePerSecond(vigour, Wet.DRY);   // throws on a vigour out of range
                    out.add(new Metal(ElementChartData.Keys.of(keys), vigour, GsonHelper.getAsString(o, "element", null)));
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad hydroactive metal in {}: {}", file, ex.getMessage());
                }
            }
        });
        metals = List.copyOf(out);
        ExileCore.LOGGER.info("Exile Core: {} hydroactive metals", out.size());
    }

    /** For a GameTest: adds {@code m} ahead of the data's metals until the returned handle closes, which takes only it out. */
    static synchronized AutoCloseable withMetal(Metal m) {
        List<Metal> with = new ArrayList<>(metals);
        with.add(0, m);
        metals = List.copyOf(with);
        return () -> {
            synchronized (HydroactiveMetals.class) {
                List<Metal> without = new ArrayList<>(metals);
                without.removeIf(x -> x == m);
                metals = List.copyOf(without);
            }
        };
    }
}
