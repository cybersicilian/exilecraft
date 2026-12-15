package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * The Last Fall (docs/bosses/23-kaplan.md, The memorable moment; #1942, not compiled). At his last line he is Unbowed
 * and won't go down to weapons:
 * <ol>
 *   <li><b>The walk.</b> He strides to the King's Bay, a stride every {@link #WALK_STRIDE} ticks, the chains setting
 *   back any bay in his way, and plants on it facing the gate.</li>
 *   <li><b>The stand.</b> The King's Bay is whole again and its four keys are pinned twice as hard ({@link
 *   SpanBays#toughen}): two by the pier before him, two by the dais behind, where whoever cuts is a trespasser. He
 *   won't step off it. Charcoal rains without pause, Double Fells run down the Span, and the Grab, the Palm and the
 *   Ember Fan are for anyone close.</li>
 *   <li><b>The hang.</b> When the bay drops he catches the dais lip and hangs {@link #HANG} ticks: both hands on its
 *   edge are parts now ({@link #GRIP} of his health each), and the axe's beard hooks over it if the beard is whole.
 *   Every {@link #CRUMBLE} ticks the lip's front row crumbles and the fire on his back throws cinders onto the dais
 *   in marked circles. Break both hands (and the beard) and he lets go. If the hang runs out he hauls himself up,
 *   the chains re-lay the King's Bay with fresh keys, and the Last Fall starts again.</li>
 *   <li><b>The fall.</b> He drops into the Core's heart; the lava climbs the Pit in a column and falls back; Einhar's
 *   empty throne cracks and topples after him; the lavafalls stop, the cages gutter out, and the colossi's clamps
 *   stop smoking ({@link KeepFires}). The throne stays fallen.</li>
 * </ol>
 */
final class KaplanLastFall {
    enum Stage { NONE, WALK, STAND, HANG }

    static final int WALK_STRIDE = 15, HANG = 200, CRUMBLE = 40, HAUL = 40, FALL = 160;
    static final float GRIP = 0.04F, CINDER = 0.25F;
    static final String GRIP_LEFT = "grip_left", GRIP_RIGHT = "grip_right", BEARD = "axe_beard";
    /** His death, in ticks: the drop, the lava's column, and the throne toppling row by row. */
    private static final int SPLASH = 40, TOPPLE_FROM = 70, TOPPLE_ROWS_A_TICK = 1;
    /** How far below the lip his feet hang: his hood and shoulders stand above it. */
    static final double HANG_DROP = KaplanEntity.HEIGHT - 9.0;

    private final KaplanEntity him;
    private Stage stage = Stage.NONE;
    private int timer;
    private int rows;
    private int walkIn;
    private final FightBlocks[] lip = new FightBlocks[KaplanArena.LIP_ROWS];

    KaplanLastFall(KaplanEntity him) {
        this.him = him;
    }

    Stage stage() {
        return stage;
    }

    /** Planted on the King's Bay for the last time: what his actors throw changes. */
    boolean standing() {
        return stage == Stage.STAND;
    }

    boolean begun() {
        return stage != Stage.NONE;
    }

    void settle(ServerLevel level, KaplanArena arena) {
        for (int r = 0; r < lip.length; r++) {
            FightBlocks loaded = lip[r];
            lip[r] = new FightBlocks(arena.lipRow(r));
            if (loaded != null && loaded.taken() && loaded.box().equals(lip[r].box())) {
                lip[r] = loaded;
            } else {
                lip[r].take(level);
            }
        }
    }

    /**
     * Server, each tick he is on his feet. True while the walk moves him: his Axe and Hand wait until he is planted on
     * the King's Bay.
     */
    boolean tick(ServerLevel level) {
        KaplanStride stride = him.stride();
        SpanBays bays = him.bays();
        int king = KaplanArena.KINGS_BAY;
        if (stage == Stage.NONE) {
            if (him.phase() < KaplanEntity.PHASES || !him.unbowed() || him.actors().axe.busy() || stride.stepping()) return false;
            stage = Stage.WALK;
            walkIn = 0;
            him.actors().drop();
            him.summons().reset();
            BossSound.play(level, him.position().add(0, KaplanEntity.HEIGHT * 0.8, 0), "entity.kaplan.roar", 6.0F, 0.4F);
        }
        if (stage != Stage.WALK) return false;
        if (stride.stepping() || --walkIn > 0) return true;
        walkIn = WALK_STRIDE;
        if (stride.left() == king && stride.right() == king) {
            stage = Stage.STAND;
            bays.toughen(level, king); // whole, with four fresh keys of double health
            KaplanBody.cue(him, KaplanBody.Cue.PLANT);
            BossSound.play(level, him.feetAt(), "entity.kaplan.axe_bite", 6.0F, 0.4F);
            BossSound.play(level, him.position().add(0, KaplanEntity.HEIGHT * 0.8, 0), "entity.kaplan.roar", 6.0F, 0.5F);
            return false;
        }
        int hi = Math.max(stride.left(), stride.right());
        if (hi == king) {
            stride.plant(false);
            return true;
        }
        if (!bays.standing(hi + 1)) bays.relayNow(level, hi + 1); // the chains set back whatever is in his way
        stride.stride(bays, king);
        return true;
    }

    /** The King's Bay dropped under him at his last line: he catches the dais lip. */
    void hang(ServerLevel level) {
        stage = Stage.HANG;
        timer = HANG;
        rows = 0;
        him.bays().soften();
        him.parts().mend(GRIP_LEFT);
        him.parts().mend(GRIP_RIGHT);
        Vec3 at = lipAt();
        BossSound.play(level, at, "entity.kaplan.roar", 6.0F, 0.45F);
        BossSound.play(level, at, "entity.kaplan.grip", 6.0F, 0.4F);
        level.sendParticles(KaplanEntity.FX.get("sawdust"), at.x, at.y, at.z, 80, KaplanArena.SPAN_HALF / 2.0, 0.3, 1.0, 0.05);
    }

    /** The middle of the dais lip's edge. */
    private Vec3 lipAt() {
        KaplanArena arena = him.arena();
        return new Vec3(arena.x(), arena.walkY(), arena.origin().getZ() + KaplanArena.DAIS_SOUTH + 1.0);
    }

    /** Whether his grip is gone: both hands, and the beard if it was whole. */
    boolean gripGone() {
        return him.parts().broken(GRIP_LEFT) && him.parts().broken(GRIP_RIGHT) && him.parts().broken(BEARD);
    }

    /** Server, each tick he hangs. True on the tick he lets go. */
    boolean tickHang(ServerLevel level) {
        if (stage != Stage.HANG) return false;
        if (gripGone()) return true;
        int t = HANG - --timer;
        KaplanArena arena = him.arena();
        if (t % CRUMBLE == 0 && rows < lip.length) { // he hauls: the lip's front row crumbles, his hands move in
            BoundingBox row = arena.lipRow(rows);
            lip[rows].clear(level);
            rows++;
            Vec3 at = new Vec3(arena.x(), arena.walkY(), row.minZ() + 0.5);
            level.sendParticles(KaplanEntity.FX.get("ash"), at.x, at.y - 0.5, at.z, 60, KaplanArena.SPAN_HALF / 2.0, 0.2, 0.3, 0.02);
            BossSound.play(level, at, "entity.kaplan.slab_crumble", 5.0F, 0.6F);
            BossSound.play(level, at, "entity.kaplan.grip", 5.0F, 0.5F);
        }
        if (t % CRUMBLE == 10) cinders(level, arena);
        if (timer > 0) return false;
        haulUp(level);
        return false;
    }

    /** The fire on his back roars up the gap and throws cinders onto the dais, each in a marked circle. */
    private void cinders(ServerLevel level, KaplanArena arena) {
        Vec3 fire = him.position().add(0, KaplanEntity.HEIGHT * 0.7, 2.0);
        level.sendParticles(KaplanEntity.FX.get("lava_spark"), fire.x, fire.y, fire.z, 60, 2.0, 5.0, 2.0, 0.3);
        BossSound.play(level, fire, "entity.kaplan.vent", 5.0F, 0.5F);
        for (int i = 0; i < 3; i++) {
            double x = arena.x() + (him.getRandom().nextDouble() * 2.0 - 1.0) * (KaplanArena.SPAN_HALF - 2.0);
            double z = arena.origin().getZ() + KaplanArena.DAIS_SOUTH - rows - 2.0 - him.getRandom().nextDouble() * 9.0;
            Vec3 at = new Vec3(x, arena.walkY(), z);
            him.actors().tells.add(30, new GroundMark(at, KaplanClamp.CIRCLE, KaplanEntity.FX.get("ash")), () -> {
                for (Player p : him.actors().players(level)) {
                    if (Math.hypot(p.getX() - at.x, p.getZ() - at.z) <= KaplanClamp.CIRCLE && Math.abs(p.getY() - at.y) <= 6.0) {
                        p.hurt(BossDamage.blow(him, "kaplan_coal"), KaplanActors.share(CINDER));
                    }
                }
                level.sendParticles(KaplanEntity.FX.get("cinder"), at.x, at.y + 0.4, at.z, 40, 1.5, 0.4, 1.5, 0.15);
            });
        }
    }

    /** The hang ran out: he hauls himself up, the lip and the King's Bay are set back, and the Last Fall starts again. */
    private void haulUp(ServerLevel level) {
        stage = Stage.WALK;
        walkIn = 0;
        mendLip(level);
        him.parts().shatter(GRIP_LEFT, true);
        him.parts().shatter(GRIP_RIGHT, true);
        him.bays().relayNow(level, KaplanArena.KINGS_BAY);
        him.hauledUp(level, HAUL);
    }

    private void mendLip(ServerLevel level) {
        for (FightBlocks row : lip) {
            if (row != null) row.restore(level);
        }
        rows = 0;
    }

    /** A leash reset: the lip whole, his hands his own again, the King's Bay's keys plain. */
    void reset(ServerLevel level) {
        stage = Stage.NONE;
        timer = 0;
        mendLip(level);
        him.bays().soften();
        him.parts().shatter(GRIP_LEFT, true);
        him.parts().shatter(GRIP_RIGHT, true);
    }

    /** He let go: the lip is set back for the next to stand on, and the keep's fire goes out with him. */
    void fell(ServerLevel level) {
        mendLip(level);
        KeepFires.douse(level, him.arena());
    }

    /**
     * Server, each tick of his death after he let go ({@code t} from 1 to {@link #FALL}): he drops down the Pit, the
     * lava climbs it in a column and falls back, and the throne's back topples after him from its crown down, a row a
     * tick, some of it as falling timber pitched toward the Pit. What is left is the seat's stump.
     */
    void deathBeat(ServerLevel level, int t) {
        if (stage != Stage.HANG) return;
        KaplanArena arena = him.arena();
        if (t <= SPLASH) {
            him.setPos(him.getX(), him.getY() - 1.0, him.getZ());
        } else if (t <= SPLASH + 30) {
            double z = arena.bayZ(KaplanArena.KINGS_BAY);
            double top = arena.wadeY() + 8.0 + (arena.walkY() + 20.0 - arena.wadeY()) * Math.sin((t - SPLASH) / 30.0 * Math.PI);
            for (double y = arena.wadeY() + 8.0; y <= top; y += 4.0) {
                level.sendParticles(KaplanEntity.FX.get("lava_spark"), arena.x(), y, z, 30, 5.0, 2.0, 4.0, 0.2);
            }
            if (t == SPLASH + 1) {
                Vec3 at = new Vec3(arena.x(), arena.walkY(), z);
                BossSound.play(level, at, "entity.kaplan.plunge", 8.0F, 0.4F);
                BossSound.play(level, at, "entity.kaplan.lava_splash", 8.0F, 0.5F);
            }
        }
        if (t < TOPPLE_FROM) return;
        BoundingBox back = arena.throneBack();
        for (int n = 0; n < TOPPLE_ROWS_A_TICK; n++) {
            int y = back.maxY() - (t - TOPPLE_FROM) * TOPPLE_ROWS_A_TICK - n;
            if (y < back.minY()) return;
            toppleRow(level, back, y);
        }
    }

    private void toppleRow(ServerLevel level, BoundingBox back, int y) {
        boolean any = false;
        for (int x = back.minX(); x <= back.maxX(); x++) {
            for (int z = back.minZ(); z <= back.maxZ(); z++) {
                BlockPos pos = new BlockPos(x, y, z);
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) continue;
                any = true;
                if (Math.floorMod(x + y, 5) == 0) { // some of it falls as timber, pitched toward the Pit
                    FallingBlockEntity timber = FallingBlockEntity.fall(level, pos, state);
                    timber.dropItem = false;
                    timber.setDeltaMovement(0.0, 0.1, 0.9);
                } else {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        if (any && y % 3 == 0) {
            Vec3 at = new Vec3(him.arena().x(), y, back.maxZ() + 1.0);
            level.sendParticles(KaplanEntity.FX.get("sawdust"), at.x, at.y, at.z, 40, KaplanArena.THRONE_HALF * 0.6, 0.4, 0.6, 0.05);
            BossSound.play(level, at, "entity.kaplan.bay_crash", 4.0F, 0.6F);
        }
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Stage", stage.ordinal());
        tag.putInt("Timer", timer);
        tag.putInt("Rows", rows);
        ListTag list = new ListTag();
        for (FightBlocks row : lip) list.add(row == null ? new CompoundTag() : row.save());
        tag.put("Lip", list);
        return tag;
    }

    void load(CompoundTag tag, KaplanArena arena, HolderGetter<Block> blocks) {
        if (!tag.contains("Stage")) return;
        stage = Stage.values()[Math.floorMod(tag.getInt("Stage"), Stage.values().length)];
        timer = tag.getInt("Timer");
        rows = tag.getInt("Rows");
        ListTag list = tag.getList("Lip", Tag.TAG_COMPOUND);
        for (int r = 0; r < Math.min(list.size(), lip.length); r++) {
            lip[r] = new FightBlocks(arena.lipRow(r));
            lip[r].load(list.getCompound(r), blocks);
        }
    }
}
