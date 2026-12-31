package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CoreSkills;
import com.cybersicilian.exile_command.post.Alarms;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * Feeds the {@link DamageLedger}: explosions not set off by a player (event), blocks a mob destroys
 * ({@code mixin/LevelDestroyBlockMixin}), doors a mob breaks down ({@code mixin/BreakDoorGoalMixin}) and blocks fire
 * burns out ({@code mixin/FireBurnOutMixin}, and Burnt's own burns through {@code mixin/BurntCharMixin}). What the
 * town's own units take down at their work (a builder clearing a site, a woodcutter felling, a mason cutting a road's
 * bed) is building, as a player's is, and is never recorded. A player
 * placing a block on a recorded spot clears it: the player rebuilt it, or wants something else there. Rebuilding it
 * with the same block while the town is at battle trains Siegecraft ({@code exile_command:repair_defence}, #915).
 */
public final class DamageHooks {
    /** A player putting back a ledgered block during a battle (Siegecraft; row in Core's {@code act_xp/command.json}). */
    public static final ResourceLocation REPAIR_DEFENCE = ResourceLocation.fromNamespaceAndPath(ExileCommand.MODID, "repair_defence");

    private DamageHooks() {
    }

    /**
     * A mob (never a player, never one of the town's own units) is about to remove the block at {@code pos}. A unit at
     * its work removes blocks through the same call (a mender taking down what a site's plan clears, #2519; a
     * woodcutter's log; a road's bed): recorded as damage, the menders put each one straight back before any plan, so
     * a site's ground was never ready and the piece planned on a cleared spot was refused for the repair pending there.
     */
    public static void mobRemoves(Level level, BlockPos pos, Entity by) {
        if (by instanceof Player || !(level instanceof ServerLevel server)) return;
        if (by instanceof PathfinderMob m && (Roles.unit(m) || Roles.hint(m) != null)) return;
        DamageLedger.get(server).record(server, pos);
    }

    /** Fire is about to burn out the block at {@code pos} ({@code mixin/FireBurnOutMixin}). */
    public static void burnsOut(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) DamageLedger.get(server).record(server, pos);
    }

    /**
     * {@code next} is about to replace the block at {@code pos} ({@code mixin/BurntCharMixin}): when it is one of Burnt's
     * fire stages or char and what stands there is not, Burnt's fire is taking the block, and the town records it as
     * fire burning it out (#3068); not grassy ground, which Burnt greens again itself. Cheap first: most block changes
     * stop at the mod check or the namespace.
     */
    public static void charred(Level level, BlockPos pos, BlockState next) {
        if (!DamageLedger.BURNT || !(level instanceof ServerLevel server) || !DamageLedger.burnt(next)) return;
        BlockState now = level.getBlockState(pos);
        if (DamageLedger.burnt(now)) return; // a later stage of a burn already recorded
        if (now.is(GapBook.MENDED_WITH_DIRT)) return; // burnt ground greens again by itself (Burnt's recovery)
        DamageLedger.get(server).record(server, pos);
    }

    public static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity cause = event.getExplosion().getIndirectSourceEntity();
        if (cause instanceof Player) return; // the player's own blasting is building, not damage
        DamageLedger ledger = DamageLedger.get(level);
        for (BlockPos p : event.getAffectedBlocks()) ledger.record(level, p);
    }

    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof Player player)
                || !(event.getLevel() instanceof ServerLevel level)) return;
        DamageLedger ledger = DamageLedger.get(level);
        GapBook.Gap gap = ledger.at(event.getPos()).orElse(null);
        if (gap == null) return;
        BlockState placed = event.getPlacedBlock();
        if (placed.isAir() || placed.equals(event.getBlockSnapshot().getState())) return;

        // A later listener can still veto the placement. Capture the alarm now, then check the outcome.
        boolean trained = player instanceof ServerPlayer && repairsInBattle(level, gap, placed);
        var server = level.getServer();
        server.tell(new net.minecraft.server.TickTask(server.getTickCount(), () -> {
            BlockPos pos = gap.pos();
            if (event.isCanceled() || ledger.at(pos).orElse(null) != gap || !level.isLoaded(pos)
                    || !level.getBlockState(pos).is(placed.getBlock())) return;
            ledger.clear(pos);
            if (trained && player instanceof ServerPlayer p && !p.isRemoved()) {
                CoreSkills.credit(p, REPAIR_DEFENCE, 0);
            }
        }));
    }

    /**
     * Whether putting {@code placed} on a ledgered gap is a repair in a raid (#915): the block that stood there (or the
     * dirt a mender would set on silk-touch ground) while the gap's town is at battle. Only a confirmed placement retires
     * the original gap and pays once.
     */
    public static boolean repairsInBattle(ServerLevel level, GapBook.Gap gap, BlockState placed) {
        if (!placed.is(gap.state().getBlock()) && !placed.is(gap.mended().getBlock())) return false;
        return Alarms.state(level, Alarms.town(level, gap.pos())) == Alarm.State.BATTLE;
    }
}
