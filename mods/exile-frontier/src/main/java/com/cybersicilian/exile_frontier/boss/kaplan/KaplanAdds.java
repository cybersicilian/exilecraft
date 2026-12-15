package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Kaplan's colliers in the fight and the Bailey's four clamps (docs/bosses/23-kaplan.md § Adds; #1942, not compiled).
 * From phase 2 (phase 1 in Hollow), with at most {@link #cap} alive (two alone, four for four, eight for eight):
 * <ul>
 *   <li><b>Peggers</b> come in pairs through the Pit Gate every {@link #PEG_EVERY} ticks, and from phase 3 one of each
 *   pair through the donjon's postern onto the dais. Each re-pegs a key ({@link CollierEntity}).</li>
 *   <li><b>Stokers</b>: each Bailey clamp that still burns sends one every {@link #STOKE_EVERY} ticks, staggered so
 *   one sets out every {@link #STOKE_STAGGER} while all four burn. One that reaches his feet is scooped up and tipped
 *   into the clamp on his back: he is <b>Flared</b> ({@link KaplanSmoke}).</li>
 *   <li>Each clamp has a <b>heart</b> ({@link BaileyClamp}). Break it and the clamp collapses into ash (its fire goes
 *   out) and sends no more this fight. A reset lights them all again.</li>
 * </ul>
 */
final class KaplanAdds {
    static final int PEG_EVERY = 1200, STOKE_EVERY = 2400, STOKE_STAGGER = 600, FROM_PHASE = 2;
    static final int CLAMPS = KaplanArena.CLAMPS.length;
    private static final int ALL = (1 << CLAMPS) - 1;

    private final KaplanEntity him;
    private int pegIn = PEG_EVERY / 2;
    private final int[] stokeIn = new int[CLAMPS];
    /** A bit per Bailey clamp whose heart is whole. */
    private int burning = ALL;

    KaplanAdds(KaplanEntity him) {
        this.him = him;
        stagger();
    }

    private void stagger() {
        pegIn = PEG_EVERY / 2;
        for (int i = 0; i < CLAMPS; i++) stokeIn[i] = STOKE_STAGGER * (i + 1);
    }

    /** The most colliers alive at once: two alone, one a player after that, eight at most. */
    static int cap(int players) {
        return Math.max(2, Math.min(8, players));
    }

    boolean burning(int clamp) {
        return (burning & (1 << clamp)) != 0;
    }

    List<CollierEntity> colliers(ServerLevel level) {
        return level.getEntitiesOfClass(CollierEntity.class, him.arena().floor().inflate(8.0),
                c -> c.isAlive() && c.worksFor(him));
    }

    void tick(ServerLevel level) {
        if (!him.fighting()) return;
        if (him.tickCount % 40 == 0) pinHearts(level);
        if (him.phase() < (Resonance.hollow(level.getServer()) ? 1 : FROM_PHASE)) return;
        if (--pegIn <= 0) {
            pegIn = PEG_EVERY;
            // A pair through the Pit Gate; from phase 3 one of them comes through the postern, behind the dais.
            send(level, CollierEntity.Job.PEGGER, him.arena().gate(false).add(-1.5, 0, 0));
            send(level, CollierEntity.Job.PEGGER, him.phase() >= 3 ? him.arena().gate(true) : him.arena().gate(false).add(1.5, 0, 0));
        }
        for (int i = 0; i < CLAMPS; i++) {
            if (!burning(i) || --stokeIn[i] > 0) continue;
            stokeIn[i] = sendStoker(level, i) != null ? STOKE_EVERY : 100; // the yard is full: it waits its turn
        }
    }

    /** A stoker sets out from Bailey clamp {@code clamp}; null if its heart is broken or too many colliers are about. */
    @Nullable CollierEntity sendStoker(ServerLevel level, int clamp) {
        if (!burning(clamp)) return null;
        BlockPos at = him.arena().clamp(clamp);
        // It steps off the mound's foot on the side nearer the Pit Gate.
        Vec3 from = new Vec3(at.getX() + 0.5 - Math.signum(KaplanArena.CLAMPS[clamp][0]) * 6.0, him.arena().walkY(), at.getZ() + 0.5);
        return send(level, CollierEntity.Job.STOKER, from);
    }

    private @Nullable CollierEntity send(ServerLevel level, CollierEntity.Job job, Vec3 at) {
        if (colliers(level).size() >= cap(him.actors().players(level).size())) return null;
        CollierEntity collier = KeepGarrison.COLLIER.get().create(level);
        if (collier == null) return null;
        collier.moveTo(at.x, at.y, at.z, 180.0F, 0.0F);
        collier.work(him, job);
        level.addFreshEntity(collier);
        return collier;
    }

    /** A stoker reached his feet: scooped up and tipped into the clamp. He is Flared. */
    void stoked(ServerLevel level, CollierEntity stoker) {
        Vec3 at = stoker.position();
        stoker.discard();
        him.smoke.flare(him);
        level.sendParticles(KaplanEntity.FX.get("smoke_brown"), at.x, at.y + 6.0, at.z, 40, 1.5, 4.0, 1.5, 0.05);
        BossSound.play(level, him.position().add(0, KaplanEntity.HEIGHT * 0.8, 0), "entity.kaplan.vent_cough", 6.0F, 0.4F);
    }

    /** A clamp's heart broke: it collapses into ash, its fire out, and sends no more stokers this fight. */
    void heartBroken(ServerLevel level, int clamp) {
        if (clamp < 0 || clamp >= CLAMPS) return;
        burning &= ~(1 << clamp);
        BlockPos at = him.arena().clamp(clamp);
        light(level, at, false);
        level.sendParticles(KaplanEntity.FX.get("ash"), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 120, 3.0, 1.5, 3.0, 0.05);
        BossSound.play(level, Vec3.atCenterOf(at), "entity.kaplan.slab_fall", 4.0F, 0.6F);
    }

    /** Puts a heart on every burning clamp that lacks one, once its ground is loaded. */
    private void pinHearts(ServerLevel level) {
        for (int i = 0; i < CLAMPS; i++) {
            if (!burning(i)) continue;
            BlockPos at = him.arena().clamp(i);
            if (!level.areEntitiesLoaded(ChunkPos.asLong(at))) continue;
            int clamp = i;
            if (!hearts(level).stream().filter(h -> h.clamp() == clamp).toList().isEmpty()) continue;
            BaileyClamp heart = KeepGarrison.BAILEY_CLAMP.get().create(level);
            if (heart == null) continue;
            heart.moveTo(at.getX() + 0.5, at.getY() + 1.2, at.getZ() + 0.5, 0.0F, 0.0F);
            heart.bind(him, i);
            level.addFreshEntity(heart);
        }
    }

    private List<BaileyClamp> hearts(ServerLevel level) {
        KaplanArena arena = him.arena();
        AABB yard = new AABB(Vec3.atCenterOf(arena.clamp(0)), Vec3.atCenterOf(arena.clamp(CLAMPS - 1))).inflate(6.0);
        return level.getEntitiesOfClass(BaileyClamp.class, yard, h -> h.heldBy(him) && !h.isRemoved());
    }

    private static void light(ServerLevel level, BlockPos at, boolean lit) {
        if (!level.isLoaded(at)) return;
        BlockState fire = level.getBlockState(at);
        if (fire.hasProperty(CampfireBlock.LIT) && fire.getValue(CampfireBlock.LIT) != lit) {
            level.setBlock(at, fire.setValue(CampfireBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    /** A leash reset, or his death: the fight's colliers leave; at a reset every clamp burns again, its heart whole. */
    void reset(ServerLevel level, boolean relight) {
        colliers(level).forEach(Entity::discard);
        hearts(level).forEach(Entity::discard);
        if (!relight) return;
        for (int i = 0; i < CLAMPS; i++) light(level, him.arena().clamp(i), true);
        burning = ALL;
        stagger();
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Burning", burning);
        tag.putInt("PegIn", pegIn);
        tag.putIntArray("StokeIn", stokeIn);
        return tag;
    }

    void load(CompoundTag tag) {
        if (!tag.contains("Burning")) return;
        burning = tag.getInt("Burning") & ALL;
        pegIn = tag.getInt("PegIn");
        int[] in = tag.getIntArray("StokeIn");
        System.arraycopy(in, 0, stokeIn, 0, Math.min(in.length, CLAMPS));
    }
}
