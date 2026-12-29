package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchEntity.Blow;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchRig.Act;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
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
 * The Shelf's rules while the Selenarch fights on it (docs/bosses/26-selenarch.md § Arena rule and anti-cheese):
 * <ul>
 *   <li><b>Fight blocks.</b> A block a player sets within the fight mid-fight is a fight block: it crumbles to regolith
 *   dust {@link #CRUMBLE} ticks after it was set, and a charge (or the ram skidding light into it) goes through it.
 *   A wall of blocks along the Lip does not hold a push: only the tors and the dome do.</li>
 *   <li><b>Digging.</b> The Shelf's own blocks don't break (by hand or by blast) while it fights: only fight blocks
 *   come away. The set pieces it breaks itself are put back by {@link SelenarchShelf}.</li>
 *   <li><b>Pillaring.</b> A player standing more than {@link #PILLAR} blocks over the Shelf on fight blocks is
 *   butted: it rears ({@link #PILLAR_TELL} ticks, the tower's foot marked), the tower comes down, and the player,
 *   light up there, is thrown toward the Lip.</li>
 *   <li><b>Hollow</b> hangs a pale dust curtain at the Lip that lets the ram fall through and nothing else: a player
 *   on the Shelf who walks to the Lip is turned back in.</li>
 * </ul>
 * Off the Shelf (an Air Lure opened elsewhere), fight blocks still crumble and charges still go through them, but
 * nothing else is guarded.
 */
public final class SelenarchGuard {
    /** Ticks a fight block stands before it crumbles. */
    static final int CRUMBLE = 400;
    /** A tower this many blocks over the Shelf is a pillar; the butt's tell; how often pillars are looked for. */
    static final int PILLAR = 4, PILLAR_TELL = 20, CHECK = 10;
    /** The butt's weight and throw (a light player: half again the Horn Hook's). */
    static final float BUTT = 0.5F;
    static final double THROW_BUTT = 2.7;
    /** Hollow's curtain stands this far inside the Lip. */
    static final double CURTAIN = 1.0;

    private final SelenarchEntity ram;
    private final FightBlocks.Laid placed = new FightBlocks.Laid((level, pos, early) -> crumble(level, pos));

    SelenarchGuard(SelenarchEntity ram) {
        this.ram = ram;
    }

    /** Whether a player set the block at {@code pos} in this fight. */
    boolean placed(BlockPos pos) {
        return placed.has(pos);
    }

    /** Notes a block a player set at {@code pos} (the place event; GameTests): it crumbles {@link #CRUMBLE} ticks on. */
    void note(BlockPos pos) {
        placed.lay(pos, ram.level().getGameTime() + CRUMBLE);
    }

    int count() {
        return placed.size();
    }

    private static void crumble(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).isAir()) return;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(SelenarchRig.fx(SelenarchRig.P_REGOLITH), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                8, 0.3, 0.3, 0.3, 0.05);
    }

    /** Every fight block in {@code box} crumbles at once: a charge, or the ram skidding light, runs through them. */
    void smash(ServerLevel level, AABB box) {
        if (placed.isEmpty()) return;
        List<BlockPos> hit = new ArrayList<>();
        for (BlockPos p : placed.positions()) if (box.intersects(new AABB(p))) hit.add(p);
        for (BlockPos p : hit) placed.undo(level, p);
    }

    /** Server, every tick of the fight: crumbles fight blocks past their time, butts pillars, hangs Hollow's curtain. */
    void tick(ServerLevel level) {
        placed.tick(level);
        if (ram.tickCount % CHECK == 0 && !ram.busy()) pillars(level);
        if (ram.shelf().present() && Resonance.hollow(level.getServer())) curtain(level);
    }

    /** The fight is over: every fight block crumbles. */
    void end(ServerLevel level) {
        placed.undoAll(level);
    }

    // ---- pillaring ----

    private void pillars(ServerLevel level) {
        int top = ram.shelf().top();
        for (Player p : ram.players(SelenarchEntity.PRESENT)) {
            BlockPos under = p.blockPosition().below();
            if (!p.onGround() || under.getY() - top < PILLAR || !placed.has(under)) continue;
            butt(level, p, top);
            return; // one tower at a time
        }
    }

    /** It rears at the tower's foot, brings it down, and throws whoever stood on it toward the Lip. */
    private void butt(ServerLevel level, Player on, int top) {
        BlockPos column = on.blockPosition();
        Vec3 foot = new Vec3(column.getX() + 0.5, top + 1.0, column.getZ() + 0.5);
        if (!ram.director().admit(on.getUUID(), level.getGameTime(), PILLAR_TELL)) return;
        ram.face(foot);
        ram.act(Act.HOOK);
        ram.windUp(PILLAR_TELL, new GroundMark(foot, 1.5, SelenarchRig.DUST), () -> {
            for (int y = column.getY() - 1; y > top; y--) placed.undo(level, new BlockPos(column.getX(), y, column.getZ()));
            if (on.isAlive() && on.position().distanceToSqr(foot.x, on.getY(), foot.z) <= 4.0) {
                Vec3 out = new Vec3(foot.x - ram.centre().x, 0.0, foot.z - ram.centre().z);
                ram.strike(on, Blow.HOOK, BUTT, out.lengthSqr() < 1.0E-4 ? ram.shelf().lipward() : out, THROW_BUTT);
            }
        });
    }

    // ---- Hollow's curtain ----

    /** A player on the Shelf at the Lip is turned back in, with the curtain's dust drawn where they meet it. */
    private void curtain(ServerLevel level) {
        Vec3 c = ram.centre();
        double edge = SelenarchShelf.MESA_R - CURTAIN;
        for (Player p : ram.players(SelenarchEntity.PRESENT)) {
            if (!ram.shelf().onTop(p.position())) continue;
            Vec3 out = new Vec3(p.getX() - c.x, 0.0, p.getZ() - c.z);
            double d = out.length();
            if (d < edge || d < 1.0E-3) continue;
            Vec3 in = out.scale(-0.6 / d);
            p.setDeltaMovement(in.x, Math.max(0.1, p.getDeltaMovement().y), in.z);
            p.hurtMarked = true;
            Vec3 at = c.add(out.scale(edge / d));
            level.sendParticles(SelenarchRig.DUST, at.x, p.getY() + 1.0, at.z, 12, 0.8, 1.2, 0.8, 0.0);
        }
    }

    void save(CompoundTag tag) {
        placed.save(tag, "FightBlock");
    }

    void load(CompoundTag tag) {
        placed.load(tag, "FightBlock");
    }

    // ---- the game's block events, for every Selenarch's ground ----

    /** Registers the block events on the game's bus (ExileFrontier, once). */
    public static void listen() {
        NeoForge.EVENT_BUS.addListener(SelenarchGuard::onPlace);
        NeoForge.EVENT_BUS.addListener(SelenarchGuard::onBreak);
        NeoForge.EVENT_BUS.addListener(SelenarchGuard::onDetonate);
        NeoForge.EVENT_BUS.addListener(SelenarchTerminator::onHeal);
    }

    /** The rams whose fight reaches {@code pos}: on the Shelf, its ground; elsewhere, within its leash. */
    private static List<SelenarchEntity> fighting(LevelAccessor level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return List.of();
        double reach = SelenarchEntity.LEASH + 8.0;
        return ArenaIndex.nearby(server, SelenarchEntity.class, new AABB(pos).inflate(reach, 48.0, reach), e -> e.isAlive()
                && (e.shelf().present() ? e.shelf().holds(pos)
                : e.centre().distanceToSqr(Vec3.atCenterOf(pos)) <= SelenarchEntity.LEASH * SelenarchEntity.LEASH));
    }

    /** A player sets a block in the fight: it is a fight block. */
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player p) || p.isCreative()) return;
        for (SelenarchEntity e : fighting(event.getLevel(), event.getPos())) e.guard().note(event.getPos());
    }

    /** A player breaks a block on the Shelf: a fight block comes away; the Shelf's own stand. */
    static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer().isCreative()) return;
        BlockPos pos = event.getPos();
        for (SelenarchEntity e : fighting(event.getLevel(), pos)) {
            if (e.guard().placed.forget(pos)) return;
            if (e.shelf().present()) {
                event.setCanceled(true);
                return;
            }
        }
    }

    /** A blast on the Shelf: fight blocks blow, the Shelf's own blocks stand. */
    static void onDetonate(ExplosionEvent.Detonate event) {
        if (event.getAffectedBlocks().isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos at = BlockPos.containing(event.getExplosion().center());
        for (SelenarchEntity e : fighting(level, at)) {
            if (!e.shelf().present()) continue;
            event.getAffectedBlocks().removeIf(p -> e.shelf().holds(p) && !e.guard().placed.forget(p));
        }
    }
}
