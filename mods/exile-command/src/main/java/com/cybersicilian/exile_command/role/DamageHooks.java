package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CoreSkills;
import com.cybersicilian.exile_command.post.Alarms;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * Feeds the {@link DamageLedger}: explosions not set off by a player (event), blocks a mob destroys
 * ({@code mixin/LevelDestroyBlockMixin}), doors a mob breaks down ({@code mixin/BreakDoorGoalMixin}) and blocks fire
 * burns out ({@code mixin/FireBurnOutMixin}). A player
 * placing a block on a recorded spot clears it: the player rebuilt it, or wants something else there. Rebuilding it
 * with the same block while the town is at battle trains Siegecraft ({@code exile_command:repair_defence}, #915).
 */
public final class DamageHooks {
    /** A player putting back a ledgered block during a battle (Siegecraft; row in Core's {@code act_xp/command.json}). */
    public static final ResourceLocation REPAIR_DEFENCE = ResourceLocation.fromNamespaceAndPath(ExileCommand.MODID, "repair_defence");

    private DamageHooks() {
    }

    /** A mob (never a player) is about to remove the block at {@code pos}. */
    public static void mobRemoves(Level level, BlockPos pos, Entity by) {
        if (by instanceof Player || !(level instanceof ServerLevel server)) return;
        DamageLedger.get(server).record(server, pos);
    }

    /** Fire is about to burn out the block at {@code pos} ({@code mixin/FireBurnOutMixin}). */
    public static void burnsOut(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) DamageLedger.get(server).record(server, pos);
    }

    public static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity cause = event.getExplosion().getIndirectSourceEntity();
        if (cause instanceof Player) return; // the player's own blasting is building, not damage
        DamageLedger ledger = DamageLedger.get(level);
        for (BlockPos p : event.getAffectedBlocks()) ledger.record(level, p);
    }

    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player && event.getLevel() instanceof ServerLevel level) {
            DamageLedger ledger = DamageLedger.get(level);
            Optional<GapBook.Gap> gap = ledger.at(event.getPos());
            ledger.clear(event.getPos());
            if (player instanceof ServerPlayer p && gap.isPresent() && repairsInBattle(level, gap.get(), event.getPlacedBlock())) {
                CoreSkills.credit(p, REPAIR_DEFENCE, 0);
            }
        }
    }

    /**
     * Whether putting {@code placed} on a ledgered gap is a repair in a raid (#915): the block that stood there (or the
     * dirt a mender would set on silk-touch ground) while the gap's town is at battle. The gap is struck off as it is
     * placed, so each pays once.
     */
    public static boolean repairsInBattle(ServerLevel level, GapBook.Gap gap, BlockState placed) {
        if (!placed.is(gap.state().getBlock()) && !placed.is(gap.mended().getBlock())) return false;
        return Alarms.state(level, Alarms.town(level, gap.pos())) == Alarm.State.BATTLE;
    }
}
