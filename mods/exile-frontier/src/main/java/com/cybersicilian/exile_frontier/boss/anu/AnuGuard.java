package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.Resonance;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * The Weighing Hall's rules while Anu fights in it (docs/bosses/27-anu.md § Arena rule and anti-cheese, #3099):
 * <ul>
 *   <li><b>Fight blocks.</b> A block a player sets in the fight is a fight block: {@link #CRUMBLE} ticks after it was
 *   set it crumbles away in a spill of soul sand, and every one goes when the fight ends. These are the "placed
 *   blocks" his height rule strikes ({@link AnuHeight}).</li>
 *   <li><b>Digging.</b> The hall's own blocks (its soul soil floor, its rib pillars, its walls) don't break while he
 *   fights, by hand or by blast: only fight blocks come away.</li>
 *   <li><b>Hollow</b> hangs a linen curtain in the hall's door that lets nothing out: a player who steps into the
 *   doorway is turned back in.</li>
 * </ul>
 * Away from a hall (an egg, the operators' call) fight blocks still crumble within his leash and nothing else is
 * guarded.
 */
public final class AnuGuard {
    /** Ticks a fight block stands before it crumbles. */
    static final int CRUMBLE = 400;

    private final AnuEntity anu;
    private final FightBlocks.Laid placed = new FightBlocks.Laid((level, pos, early) -> crumble(level, pos));

    AnuGuard(AnuEntity anu) {
        this.anu = anu;
    }

    /** Whether a player set the block at {@code pos} in this fight. */
    boolean placed(BlockPos pos) {
        return placed.has(pos);
    }

    /** Notes a block a player set at {@code pos} (the place event; GameTests): it crumbles {@link #CRUMBLE} ticks on. */
    void note(BlockPos pos) {
        placed.lay(pos, anu.level().getGameTime() + CRUMBLE);
    }

    int count() {
        return placed.size();
    }

    /** The block is gone and soul sand spills where it stood. */
    private static void crumble(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).isAir()) return;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SOUL_SAND.defaultBlockState()),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.0);
        level.playSound(null, pos, SoundEvents.SOUL_SAND_BREAK, SoundSource.BLOCKS, 0.8F, 0.8F);
    }

    /** Server, every tick of the fight: fight blocks past their time crumble, and Hollow's curtain turns players back. */
    void tick(ServerLevel level) {
        placed.tick(level);
        if (anu.hall() != null && Resonance.hollow(level.getServer())) curtain(level, anu.hall());
    }

    /** The fight is over: every fight block crumbles. */
    void end(ServerLevel level) {
        placed.undoAll(level);
    }

    /** Hollow's linen curtain: whoever steps into the doorway is turned back, with the linen drawn where they met it. */
    private void curtain(ServerLevel level, AnuHall hall) {
        Vec3 in = hall.inward();
        for (Player p : anu.players(AnuEntity.PRESENT)) {
            if (!hall.pastDoor(p.position())) continue;
            p.setDeltaMovement(in.x * 0.6, Math.max(0.1, p.getDeltaMovement().y), in.z * 0.6);
            p.hurtMarked = true;
            Vec3 door = hall.door();
            level.sendParticles(AnuRig.fx(AnuRig.P_FEATHER), door.x, p.getY() + 1.0, door.z, 12, 1.2, 1.2, 1.2, 0.0);
        }
    }

    void save(CompoundTag tag) {
        placed.save(tag, "FightBlock");
    }

    void load(CompoundTag tag) {
        placed.load(tag, "FightBlock");
    }

    // ---- the game's block events, for every Anu's ground ----

    /** Registers the block events on the game's bus ({@link AnuRegistry#register}, once). */
    static void listen() {
        NeoForge.EVENT_BUS.addListener(AnuGuard::onPlace);
        NeoForge.EVENT_BUS.addListener(AnuGuard::onBreak);
        NeoForge.EVENT_BUS.addListener(AnuGuard::onDetonate);
    }

    /** Each Anu whose fight reaches {@code pos}: in his hall, its ground; elsewhere, within his leash. */
    private static List<AnuEntity> fighting(LevelAccessor level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return List.of();
        double reach = AnuEntity.LEASH + 8.0;
        return ArenaIndex.nearby(server, AnuEntity.class, new AABB(pos).inflate(reach, 24.0, reach), e -> e.isAlive()
                && (e.hall() != null ? e.hall().ground(pos)
                : e.hallCentre().distanceToSqr(Vec3.atCenterOf(pos)) <= AnuEntity.LEASH * AnuEntity.LEASH));
    }

    /** A player sets a block in the fight: it is a fight block. */
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player p) || p.isCreative()) return;
        for (AnuEntity e : fighting(event.getLevel(), event.getPos())) e.guard().note(event.getPos());
    }

    /** A player breaks a block in the fight: a fight block comes away; the hall's own stand. */
    static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer().isCreative()) return;
        BlockPos pos = event.getPos();
        for (AnuEntity e : fighting(event.getLevel(), pos)) {
            if (e.guard().placed.forget(pos)) return;
            if (e.hall() != null) {
                event.setCanceled(true);
                return;
            }
        }
    }

    /** A blast in the hall: fight blocks blow, the hall's own blocks stand. */
    static void onDetonate(ExplosionEvent.Detonate event) {
        if (event.getAffectedBlocks().isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos at = BlockPos.containing(event.getExplosion().center());
        for (AnuEntity e : fighting(level, at)) {
            AnuHall hall = e.hall();
            if (hall == null) continue;
            event.getAffectedBlocks().removeIf(p -> hall.ground(p) && !e.guard().placed.forget(p));
        }
    }
}
