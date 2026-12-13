package com.cybersicilian.exile_frontier.boss.kaplan;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The keep seats Kaplan before the throne (docs/bosses/23-kaplan.md, The call and "He comes back"; #1942, not
 * compiled). Kaplan's Keep is Exile Wilderness's structure and Frontier can't be named in it, so the keep does not
 * place him: this does, the way {@link KeepGarrison} mans the Bailey. When a player comes near the keep at the Core's
 * centre and its Span is there to stand on, he is set kneeling in the middle of the King's Bay, facing the gate, his
 * arena measured from the keep's origin. He is seated once; when he falls, the day is noted, and {@link #RELIT_DAYS}
 * days later the keep's fire is lit again ({@link KeepFires}) and he kneels there once more (Ian, by card: he comes
 * back seven days after a kill; the throne stays fallen).
 */
public final class KeepSeat extends SavedData {
    private static final String NAME = "exile_frontier_keep_seat";
    /** The keep's origin: the Core's centre, at walk level (KeepPlan). */
    static final BlockPos ORIGIN = BlockPos.ZERO;
    static final int RELIT_DAYS = 7;
    private static final long DAY = 24000L;
    private static final int EVERY = 100;
    /** A player this near the Pit Hall's middle wakes the keep's seat. */
    private static final double NEAR = 200.0;

    private boolean seated;
    /** The game day he last fell, or -1. */
    private long fellDay = -1;

    private static KeepSeat get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(KeepSeat::new, KeepSeat::load, null), NAME);
    }

    private static KeepSeat load(CompoundTag tag, HolderLookup.Provider registries) {
        KeepSeat seat = new KeepSeat();
        seat.seated = tag.getBoolean("Seated");
        seat.fellDay = tag.contains("FellDay") ? tag.getLong("FellDay") : -1;
        return seat;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("Seated", seated);
        tag.putLong("FellDay", fellDay);
        return tag;
    }

    /** Whether {@code him} is the keep's own Kaplan: in the Core, his arena measured from the keep's origin. */
    static boolean keeps(KaplanEntity him) {
        return him.level().dimension() == KeepGarrison.CORE && him.arena().origin().equals(ORIGIN);
    }

    /** The keep's Kaplan fell: the day is noted, and the keep waits {@link #RELIT_DAYS} days to seat him again. */
    static void fell(ServerLevel level) {
        KeepSeat seat = get(level);
        seat.seated = false;
        seat.fellDay = level.getGameTime() / DAY;
        seat.setDirty();
    }

    /** Days until he kneels again, 0 when he is seated or due. */
    static int daysLeft(ServerLevel level) {
        KeepSeat seat = get(level);
        return seat.fellDay < 0 ? 0 : (int) Math.max(0, RELIT_DAYS - (level.getGameTime() / DAY - seat.fellDay));
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 71) return;
        ServerLevel level = event.getServer().getLevel(KeepGarrison.CORE);
        if (level == null) return;
        KaplanArena arena = new KaplanArena(ORIGIN);
        if (!anyoneNear(level, arena) || !keepStands(level, arena)) return;
        KeepSeat seat = get(level);
        boolean here = !level.getEntitiesOfClass(KaplanEntity.class, arena.floor().inflate(8.0), LivingEntity::isAlive).isEmpty();
        if (here) {
            if (!seat.seated) {
                seat.seated = true;
                seat.setDirty();
            }
            return;
        }
        if (seat.fellDay >= 0) {
            if (level.getGameTime() / DAY - seat.fellDay < RELIT_DAYS) return;
            KeepFires.relight(level, arena);
            seat.fellDay = -1;
        }
        seat(level, arena);
        seat.seated = true;
        seat.setDirty();
    }

    /** Sets him kneeling in the middle of the King's Bay, facing the gate. Returns him, or null if he could not be made. */
    static KaplanEntity seat(ServerLevel level, KaplanArena arena) {
        KaplanEntity him = com.cybersicilian.exile_frontier.registry.FrontierRegistries.KAPLAN.get().create(level);
        if (him == null) return null;
        him.moveTo(arena.x(), arena.walkY(), arena.bayZ(KaplanArena.KINGS_BAY), 0.0F, 0.0F);
        level.addFreshEntity(him);
        him.settle(level, arena);
        return him;
    }

    /**
     * Whether the keep is here to seat him in: the Span's five decks are loaded with their entities and there to stand
     * on. The decks' entities being loaded also means a Kaplan anywhere on the Span would have been found.
     */
    private static boolean keepStands(ServerLevel level, KaplanArena arena) {
        for (int bay = 0; bay < KaplanArena.BAYS; bay++) {
            BlockPos deck = BlockPos.containing(arena.x(), arena.walkY() + KaplanArena.DECK, arena.bayZ(bay));
            if (!level.isLoaded(deck) || !level.areEntitiesLoaded(ChunkPos.asLong(deck))) return false;
            if (level.getBlockState(deck).getCollisionShape(level, deck).isEmpty()) return false;
        }
        return true;
    }

    private static boolean anyoneNear(ServerLevel level, KaplanArena arena) {
        double x = arena.x(), z = arena.bayZ(2);
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - x, dz = p.getZ() - z;
            if (!p.isSpectator() && dx * dx + dz * dz <= NEAR * NEAR) return true;
        }
        return false;
    }
}
