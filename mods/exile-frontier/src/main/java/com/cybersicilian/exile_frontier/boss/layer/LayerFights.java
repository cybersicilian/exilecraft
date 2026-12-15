package com.cybersicilian.exile_frontier.boss.layer;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A level's layered fights ({@link LayerFight}), kept by the mob each is laid over and saved with the level, so a
 * fight survives a reload with its phase, its fight blocks and its timers. It carries NeoForge's events to them: the
 * level's tick, hits on the mob and on players, the mob's death, blocks placed and broken. A fight whose mob has been
 * gone from a loaded arena for {@link #GONE} ticks is ended, which gives its arena back.
 */
public final class LayerFights extends SavedData {
    private static final String NAME = "exile_frontier_layer_fights";
    /** Ticks a fight's mob may be missing before the fight is ended. */
    static final int GONE = 200;
    private static final Map<String, Function<UUID, LayerFight>> KINDS = new HashMap<>();

    private final Map<UUID, LayerFight> fights = new LinkedHashMap<>();
    /** Blocks that wait before they answer again (a bell that called a fight), by position, to a game time. */
    private final Map<Long, Long> cooling = new HashMap<>();

    /** Names a kind of fight, so a saved one can be made again on load. Call at mod construction. */
    public static void kind(String id, Function<UUID, LayerFight> make) {
        KINDS.put(id, make);
    }

    public static LayerFights of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(LayerFights::new, LayerFights::load, null), NAME);
    }

    /** The fight laid over {@code mob}, if it is of {@code type}. */
    public static <T extends LayerFight> @Nullable T of(@Nullable Entity mob, Class<T> type) {
        if (mob == null || !(mob.level() instanceof ServerLevel level)) return null;
        LayerFight fight = of(level).fights.get(mob.getUUID());
        return type.isInstance(fight) ? type.cast(fight) : null;
    }

    /** The first fight of {@code type} in the level whose ground holds {@code pos}. */
    public static <T extends LayerFight> @Nullable T at(ServerLevel level, BlockPos pos, Class<T> type) {
        for (LayerFight fight : of(level).fights.values()) {
            if (type.isInstance(fight) && fight.holds(net.minecraft.world.phys.Vec3.atCenterOf(pos))) return type.cast(fight);
        }
        return null;
    }

    public Collection<LayerFight> all() {
        return Collections.unmodifiableCollection(fights.values());
    }

    public void begin(LayerFight fight) {
        fights.put(fight.boss, fight);
        setDirty();
    }

    /** Ends the fight over {@code mob}'s id and gives its arena back. */
    public void end(ServerLevel level, UUID mob) {
        LayerFight fight = fights.remove(mob);
        if (fight != null) {
            fight.ended(level);
            setDirty();
        }
    }

    /** Makes the block at {@code pos} wait until game time {@code until}. */
    public void cool(BlockPos pos, long until) {
        cooling.put(pos.asLong(), until);
        setDirty();
    }

    /** The game time the block at {@code pos} waits for (0 when it does not wait). */
    public long coolingUntil(BlockPos pos) {
        return cooling.getOrDefault(pos.asLong(), 0L);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (LayerFight fight : fights.values()) {
            CompoundTag one = fight.save(registries);
            one.putString("Kind", fight.kind());
            one.putUUID("Boss", fight.boss);
            list.add(one);
        }
        tag.put("Fights", list);
        long[] pos = new long[cooling.size()], until = new long[cooling.size()];
        int i = 0;
        for (Map.Entry<Long, Long> e : cooling.entrySet()) {
            pos[i] = e.getKey();
            until[i++] = e.getValue();
        }
        tag.putLongArray("CoolPos", pos);
        tag.putLongArray("CoolUntil", until);
        return tag;
    }

    private static LayerFights load(CompoundTag tag, HolderLookup.Provider registries) {
        LayerFights out = new LayerFights();
        for (Tag t : tag.getList("Fights", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) t;
            Function<UUID, LayerFight> make = KINDS.get(one.getString("Kind"));
            if (make == null || !one.hasUUID("Boss")) continue;
            try {
                LayerFight fight = make.apply(one.getUUID("Boss"));
                fight.load(one, registries);
                out.fights.put(fight.boss, fight);
            } catch (RuntimeException e) {
                ExileFrontier.LOG.error("A layered fight ({}) could not be read: {}", one.getString("Kind"), e.getMessage());
            }
        }
        long[] pos = tag.getLongArray("CoolPos"), until = tag.getLongArray("CoolUntil");
        for (int i = 0; i < Math.min(pos.length, until.length); i++) out.cooling.put(pos[i], until[i]);
        return out;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        LayerFights all = of(level);
        if (all.fights.isEmpty()) return;
        for (LayerFight fight : new ArrayList<>(all.fights.values())) {
            Entity e = level.getEntity(fight.boss);
            if (e instanceof Mob mob && mob.isAlive()) {
                try {
                    fight.tick(level, mob);
                } catch (RuntimeException ex) {
                    ExileFrontier.LOG.error("A layered fight ({}) failed and was ended", fight.kind(), ex);
                    all.end(level, fight.boss);
                }
            } else if (level.isLoaded(fight.centre()) && ++fight.absent >= GONE) {
                all.end(level, fight.boss);
            }
        }
        if (level.getGameTime() % 100 == 0) all.setDirty();
    }

    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        LayerFights all = of(level);
        if (all.fights.isEmpty()) return;
        float amount = event.getAmount();
        if (event.getEntity() instanceof Mob mob) {
            LayerFight fight = all.fights.get(mob.getUUID());
            if (fight == null) return;
            amount = fight.bossHurt(level, mob, event.getSource(), amount);
        } else if (event.getEntity() instanceof ServerPlayer player) {
            for (LayerFight fight : all.fights.values()) {
                if (fight.holds(player.position())) amount = fight.playerHurt(level, player, event.getSource(), amount);
            }
        } else {
            return;
        }
        if (amount <= 0.0F) event.setCanceled(true);
        else event.setAmount(amount);
    }

    /** Ahead of the boss ladder's flag, so a fight's loot still reads the kill as the first. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        LayerFights all = of(level);
        LayerFight fight = all.fights.get(mob.getUUID());
        if (fight == null) return;
        fight.bossDied(level, mob, event.getSource());
        all.end(level, mob.getUUID());
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (LayerFight fight : of(level).fights.values()) fight.placed(level, event.getPos(), event.getEntity());
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (LayerFight fight : of(level).fights.values()) {
            if (!fight.mayBreak(level, event.getPos(), event.getPlayer())) {
                event.setCanceled(true);
                return;
            }
        }
    }
}
