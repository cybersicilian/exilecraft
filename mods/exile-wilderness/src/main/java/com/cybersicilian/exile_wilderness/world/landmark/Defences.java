package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * A hostile stronghold's defences (docs/defences.md; Ian, 2026-12-18: "areas like the fortress should have base
 * defenses too"): one kit for any place a builder lays from a compiled site. Wayworks' {@code site_defence} marks where
 * each defence goes and this places it, from what the pack already has:
 *
 * <ul>
 *   <li>{@code sentry}: an archer of the garrison on a wall or a tower, helmed so the sun does not burn it;</li>
 *   <li>{@code roost}: a knot of bats under a roof, Vampirism's blinding ones where that mod is in, for whoever comes
 *   in over the walls;</li>
 *   <li>{@code trap}: Exile Core's dart trap set in a wall and loaded, facing as the mark says. It shoots players
 *   only, clicks before it shoots, and is spent when its few darts are gone.</li>
 * </ul>
 * Barbed coping and spikes are plain blocks and come in the template itself.
 *
 * <p><b>The alarm.</b> A builder {@link #enlist enlists} whoever it posts, and names one of them {@link #warden
 * warden}. When one of the garrison first sets eyes on a player, and a warden still lives within {@link #MUSTER}
 * blocks, the alarm is rung: a bell sounds there and up to {@link #MUSTER_CAP} of the garrison within reach who have
 * no quarrel of their own turn on that player. Kill the warden and nobody rings it: each defender then fights only
 * what it sees itself. Nobody is ever spawned by it, a defender raises it at most once in {@link #QUIET} ticks, and
 * it runs only from a mob's change of target, so a stronghold with no player near does nothing at all.
 *
 * <p><b>A warden who lives apart.</b> Where the warden keeps a place of his own away from the walls (the Castellan's
 * Lockhouse, across a sky bridge from the Fortress of Solitude), the host tells every defender the warden's post
 * ({@link #enlist(Mob, BlockPos)}). Such a garrison's bell is rung for as long as that warden has not died, however
 * far off he is, and never after ({@link SilencedBells}).
 */
@EventBusSubscriber(modid = ExileWilderness.MODID)
public final class Defences {
    /** The entity tags a posted defender carries: one of a garrison, and the one who holds its alarm. */
    public static final String GARRISON = "exile_garrison", WARDEN = "exile_warden";
    /** How far the alarm carries, how many answer it at most, and how long one defender waits before raising it again. */
    public static final int MUSTER = 48, MUSTER_CAP = 12, QUIET = 1200;
    /** Darts in a trap: it is spent after these. */
    public static final int DARTS = 6;
    /** Bats to a roost. */
    public static final int FLOCK = 3;
    private static final String RAISED = "exile_alarm_raised";
    /** A defender's own data: the post of the warden whose bell it rings, as a packed block position. */
    private static final String POST = "exile_warden_post";
    private static final ResourceLocation BLINDING_BAT = ResourceLocation.parse("vampirism:blinding_bat");

    private Defences() {
    }

    /** Whether a mark's kind is one of the kit's. */
    public static boolean defends(String kind) {
        return kind.equals("sentry") || kind.equals("roost") || kind.equals("trap");
    }

    /** Places the defence a mark names; false when the mark is not one of the kit's. */
    public static boolean place(Placer pl, RandomSource rnd, SiteTemplate.Mark m) {
        return place(pl, rnd, m, null);
    }

    /** As {@link #place(Placer, RandomSource, SiteTemplate.Mark)}, for a garrison whose warden is posted at {@code bell}. */
    public static boolean place(Placer pl, RandomSource rnd, SiteTemplate.Mark m, BlockPos bell) {
        RandomSource own = RandomSource.create(rnd.nextLong());
        switch (m.kind()) {
            case "sentry" -> {
                Mob archer = pl.spawn(EntityType.SKELETON, m.x(), m.y(), m.z(), own);
                if (archer != null) {
                    archer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
                    archer.setDropChance(EquipmentSlot.HEAD, 0f);
                    enlist(archer, bell);
                }
            }
            case "roost" -> {
                for (int i = 0; i < FLOCK; i++) {
                    if (pl.spawn(BLINDING_BAT, m.x(), m.y(), m.z(), own) == null) {
                        pl.spawn(EntityType.BAT, m.x(), m.y(), m.z(), own);
                    }
                }
            }
            case "trap" -> {
                BlockState trap = Placer.modBlock("exile_core:dart_trap", Blocks.AIR);
                if (trap.isAir() || m.facing() == null) {
                    return true;        // no trap block in this pack: the wall stays a wall
                }
                if (trap.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                    trap = trap.setValue(BlockStateProperties.HORIZONTAL_FACING, pl.turn(m.facing()));
                } else if (trap.hasProperty(BlockStateProperties.FACING)) {
                    trap = trap.setValue(BlockStateProperties.FACING, pl.turn(m.facing()));
                }
                pl.set(m.x(), m.y(), m.z(), trap);
                CompoundTag dart = new CompoundTag();
                dart.putByte("Slot", (byte) 0);
                dart.putString("id", "minecraft:arrow");
                dart.putInt("count", DARTS);
                ListTag items = new ListTag();
                items.add(dart);
                CompoundTag store = new CompoundTag();
                store.put("Items", items);
                pl.data(m.x(), m.y(), m.z(), store);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Makes a posted mob one of its stronghold's garrison: it answers the alarm and can raise it. */
    public static <T extends Mob> T enlist(T mob) {
        if (mob != null) {
            mob.addTag(GARRISON);
        }
        return mob;
    }

    /** As {@link #enlist(Mob)}, and tells the defender where its warden is posted (null: wherever one lives in reach). */
    public static <T extends Mob> T enlist(T mob, BlockPos bell) {
        if (enlist(mob) != null && bell != null) {
            mob.getPersistentData().putLong(POST, bell.asLong());
        }
        return mob;
    }

    /** As {@link #warden(Mob)}, posted at {@code bell}: when he dies, that bell is silent for good. */
    public static <T extends Mob> T warden(T mob, BlockPos bell) {
        enlist(mob, bell);
        return warden(mob);
    }

    /**
     * Whether a garrison's bell is rung: one told its warden's post rings until that warden has died; one that was
     * not rings while a warden lives in reach.
     */
    static boolean rings(boolean posted, boolean silenced, boolean wardenInReach) {
        return posted ? !silenced : wardenInReach;
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead.level() instanceof ServerLevel level && dead.getTags().contains(WARDEN) && dead.getPersistentData().contains(POST)) {
            SilencedBells.silence(level, BlockPos.of(dead.getPersistentData().getLong(POST)));
        }
    }

    /** Makes a posted mob its garrison's warden: while one lives in reach, the alarm is rung. */
    public static <T extends Mob> T warden(T mob) {
        if (enlist(mob) != null) {
            mob.addTag(WARDEN);
        }
        return mob;
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent e) {
        LivingEntity who = e.getEntity();
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer player) || !who.getTags().contains(GARRISON)) {
            return;
        }
        long now = who.level().getGameTime();
        CompoundTag data = who.getPersistentData();
        if (data.contains(RAISED) && now - data.getLong(RAISED) < QUIET) {
            return;
        }
        data.putLong(RAISED, now);
        List<Mob> garrison = who.level().getEntitiesOfClass(Mob.class, who.getBoundingBox().inflate(MUSTER),
                m -> m.isAlive() && m.getTags().contains(GARRISON));
        boolean posted = data.contains(POST) && who.level() instanceof ServerLevel;
        if (!rings(posted, posted && SilencedBells.silenced((ServerLevel) who.level(), BlockPos.of(data.getLong(POST))),
                garrison.stream().anyMatch(m -> m.getTags().contains(WARDEN)))) {
            return;
        }
        who.level().playSound(null, who.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 4f, 0.6f);
        garrison.sort(Comparator.comparingDouble(m -> m.distanceToSqr(who)));
        int answered = 0;
        for (Mob m : garrison) {
            if (answered >= MUSTER_CAP) {
                break;
            }
            if (m != who && m.getTarget() == null) {
                m.getPersistentData().putLong(RAISED, now);      // answering is not raising it again
                m.setTarget(player);
                answered++;
            }
        }
    }

    /** The local way a defence faces, for a host that places one by hand. */
    public static Direction facing(SiteTemplate.Mark m) {
        return m.facing() == null ? Direction.SOUTH : m.facing();
    }
}
