package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.infrastructure.config.AllConfigs;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Engineering's two Mechanic perks on Create's own breaks (#1274), read from {@link CreateBreaks}.
 * <ul>
 *   <li><b>Field Repair</b> (30): a wrench click on the spot a machine popped from (the face next to it) puts the
 *       machine back as it was, taking the parts it dropped from the ground nearby or from your pack, so no new part is
 *       needed. The first repair at each spot pays Engineering ({@link com.cybersicilian.exile.rules.EngineeringLedger#repair}).
 *       If the network still spins it too fast, Create pops it again. Parts gone: a ghost of each part over the spot.</li>
 *   <li><b>Overclock</b> (50): a wrench in the off hand (main hand empty) on a kinetic block marks it, one per player
 *       (a new mark moves it; the same block again clears it). Create's over-speed pop is skipped where the marked
 *       block is one of the two meeting, and its stress impact doubles (mixins under {@code mixin.compat.create}).
 *       Marking it hisses sparks; clearing it sighs smoke. Between toggles the mark shows on the machine itself
 *       ({@link #secondly}, #1303): a spark now and then while it turns, sparks and a wisp of smoke while it turns past
 *       the limit, nothing while it stands still.</li>
 * </ul>
 */
public final class MachineWrench {
    public static final String FIELD_REPAIR = "engineering.field_repair";
    public static final String OVERCLOCK = "engineering.overclock";
    /** Engineering XP for a repaired machine machine_xp doesn't list (shafts, cogs). */
    static final double REPAIR_XP = 2;
    /** How far from the spot a dropped part may lie and still be picked back up. */
    static final double PARTS_REACH = 4;

    /** How far (blocks) from a player an overclocked machine's strain shows. */
    static final int STRAIN_REACH = 24;

    /** What a put-back did. */
    public enum PutBack { NOTHING_BROKEN, PARTS_GONE, DONE }

    private MachineWrench() {}

    static void init(IEventBus game) {
        game.addListener(MachineWrench::onUse);
        game.addListener((BlockEvent.BreakEvent e) -> {
            if (e.getLevel() instanceof ServerLevel level) CreateBreaks.get(level).dropOverclockAt(e.getPos());
        });
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || !(e.getLevel() instanceof ServerLevel level)) return;
        if (!e.getItemStack().is(Tags.Items.TOOLS_WRENCH)) return;
        boolean done = e.getHand() == InteractionHand.MAIN_HAND
                ? fieldRepair(p, level, e.getPos().relative(e.getHitVec().getDirection()))
                : p.getMainHandItem().isEmpty() && toggleOverclock(p, level, e.getPos());
        if (!done) return;
        Beats.beat(p, WorkBeat.CRANK, "mechanical");
        p.swing(e.getHand(), true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    /** Field Repair: whether {@code p} wrenched (or tried to wrench) a broken machine back at {@code spot}. */
    public static boolean fieldRepair(ServerPlayer p, ServerLevel level, BlockPos spot) {
        if (!ExileSkills.has(p, FIELD_REPAIR)) return false;
        Optional<BlockState> state = CreateBreaks.get(level).broken(spot, level.getGameTime()).map(CreateBreaks.Broken::state);
        PutBack r = putBack(p, level, spot);
        if (r == PutBack.PARTS_GONE) Cue.want(p, Block.getDrops(state.orElseThrow(), level, spot, null), spot);   // a ghost of each part
        if (r == PutBack.DONE) {
            MachineXpTable.Machine m = MachineXpTable.INSTANCE.get(BuiltInRegistries.BLOCK.getKey(state.orElseThrow().getBlock()));
            double xp = MachineBuilding.ledger(p).repair(MachineBuilding.positionKey(level, spot), m != null && m.build() > 0 ? m.build() : REPAIR_XP);
            if (xp > 0) ExileXp.award(p, Skill.ENGINEERING, xp);
        }
        return r != PutBack.NOTHING_BROKEN;
    }

    /**
     * Puts the machine Create broke at {@code spot} back as it was, taking the parts it would drop from item entities
     * near the spot, then from {@code p}'s inventory. Nothing changes unless every part is found. Shared with
     * Percussive Maintenance's thump (#1275).
     */
    public static PutBack putBack(ServerPlayer p, ServerLevel level, BlockPos spot) {
        CreateBreaks breaks = CreateBreaks.get(level);
        Optional<CreateBreaks.Broken> b = breaks.broken(spot, level.getGameTime());
        if (b.isEmpty() || !level.getBlockState(spot).canBeReplaced()) return PutBack.NOTHING_BROKEN;
        BlockState state = b.get().state();
        if (!takeParts(p, level, spot, Block.getDrops(state, level, spot, null))) return PutBack.PARTS_GONE;
        breaks.mend(spot);
        level.setBlockAndUpdate(spot, state);
        level.playSound(null, spot, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1, 1);
        return PutBack.DONE;
    }

    private static boolean takeParts(ServerPlayer p, ServerLevel level, BlockPos spot, List<ItemStack> parts) {
        Map<Item, Integer> need = new HashMap<>();
        for (ItemStack s : parts) if (!s.isEmpty()) need.merge(s.getItem(), s.getCount(), Integer::sum);
        List<ItemEntity> near = level.getEntitiesOfClass(ItemEntity.class, new AABB(spot).inflate(PARTS_REACH), ItemEntity::isAlive);
        for (Map.Entry<Item, Integer> n : need.entrySet()) {
            int have = p.getInventory().countItem(n.getKey());
            for (ItemEntity e : near) if (e.getItem().is(n.getKey())) have += e.getItem().getCount();
            if (have < n.getValue()) return false;
        }
        need.forEach((item, count) -> {
            int left = count;
            for (ItemEntity e : near) {
                if (left == 0 || !e.getItem().is(item)) continue;
                ItemStack s = e.getItem().copy();
                int t = Math.min(left, s.getCount());
                s.shrink(t);
                left -= t;
                if (s.isEmpty()) e.discard(); else e.setItem(s);
            }
            for (int i = 0; left > 0 && i < p.getInventory().getContainerSize(); i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (!s.is(item)) continue;
                int t = Math.min(left, s.getCount());
                s.shrink(t);
                left -= t;
            }
        });
        return true;
    }

    /** Overclock: marks (or, if marked, clears) the kinetic block at {@code pos} as {@code p}'s character's one. */
    public static boolean toggleOverclock(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (!ExileSkills.has(p, OVERCLOCK) || !(level.getBlockEntity(pos) instanceof KineticBlockEntity)) return false;
        CreateBreaks here = CreateBreaks.get(level);
        UUID who = Characters.id(p);
        boolean clear = here.overclock(who).filter(pos::equals).isPresent();
        for (ServerLevel l : level.getServer().getAllLevels()) {   // one mark per character, in any dimension
            CreateBreaks.get(l).setOverclock(who, null).ifPresent(old -> refreshStress(l, old));
        }
        if (!clear) here.setOverclock(who, pos);
        refreshStress(level, pos);
        Vec3 at = Vec3.atCenterOf(pos);   // a governor let go (a hiss of sparks), or set back (a sigh of smoke)
        if (clear) Cue.burst(level, at, SoundEvents.PISTON_CONTRACT, 0.6f, 0.7f, ParticleTypes.SMOKE, 6);
        else Cue.burst(level, at, SoundEvents.PISTON_EXTEND, 0.6f, 1.6f, ParticleTypes.ELECTRIC_SPARK, 10);
        return true;
    }

    /** How an overclocked machine shows its mark (#1303): not marked, standing still, turning, or past Create's limit. */
    public enum Strain { NONE, STILL, TURNING, OVER }

    /** The strain of the machine at {@code pos}: {@link Strain#NONE} unless it is a loaded, overclocked kinetic block. */
    public static Strain strain(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !CreateBreaks.overclocked(level, pos) || !(level.getBlockEntity(pos) instanceof KineticBlockEntity k)) {
            return Strain.NONE;
        }
        float speed = Math.abs(k.getSpeed());
        if (speed == 0) return Strain.STILL;
        return speed > AllConfigs.server().kinetics.maxRotationSpeed.get() ? Strain.OVER : Strain.TURNING;
    }

    /**
     * Once a second per player ({@link Diagnose}'s tick): each overclocked machine within {@value #STRAIN_REACH} blocks
     * shows its mark to them, from the marks the server already keeps, so nothing is sent per tick: a spark every other
     * second or so while it turns, a shower of sparks and a wisp of smoke while it turns past the limit.
     */
    static void secondly(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (BlockPos pos : CreateBreaks.get(level).marks()) {
            if (!pos.closerThan(p.blockPosition(), STRAIN_REACH)) continue;
            Strain s = strain(level, pos);
            if (s == Strain.NONE || s == Strain.STILL || s == Strain.TURNING && level.random.nextBoolean()) continue;
            double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
            boolean over = s == Strain.OVER;
            level.sendParticles(p, ParticleTypes.ELECTRIC_SPARK, false, x, y, z, over ? 4 : 1, 0.35, 0.35, 0.35, 0.05);
            if (over) level.sendParticles(p, ParticleTypes.SMOKE, false, x, y + 0.45, z, 1, 0.15, 0.05, 0.15, 0.01);
        }
    }

    /** Tells the block's network its stress impact changed (Overclock doubles it). */
    public static void refreshStress(Level level, BlockPos pos) {
        if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof KineticBlockEntity k && k.hasNetwork()) {
            k.getOrCreateNetwork().updateStressFor(k, k.calculateStressApplied());
        }
    }
}
