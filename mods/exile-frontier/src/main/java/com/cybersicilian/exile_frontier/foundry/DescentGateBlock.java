package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Descent and Ascent gates: a cast-iron hatch you open by hand. The Descent gate at the bottom of the Sunken
 * Foundry is the north pole's way down into the Undergarden ({@link Below}, {@code docs/globe.md}), and it stays
 * sealed until the Foundry Keeper falls. Once it falls, opening the gate breaks the dais floor open into a see-through
 * drop into the layer below ({@link DescentDrop}) when a portal mod is installed; without one the gate takes you
 * straight down to the landing. The Ascent gate in the landing takes you back up to the Descent chamber. It works
 * only in the layer of the current landing: an older world's Nether pocket keeps its gate, but the gate stays shut,
 * because the poles are the only ways between the overworld and the underground.
 */
public class DescentGateBlock extends Block {
    private final boolean down;

    public DescentGateBlock(boolean down, Properties properties) {
        super(properties);
        this.down = down;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (level.isClientSide || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        ServerLevel here = (ServerLevel) level;
        FoundryData town = FoundryData.get(here.getServer());
        if (!down) {
            if (!Below.is(here) || town.landingIn(here.dimension()) == null) {
                refuse(sp, here, pos); // a stale landing's gate: the Descent no longer opens onto this layer
                return InteractionResult.CONSUME;
            }
            // Beside the dais, clear of the hole when the floor is open.
            travel(sp, here.getServer().overworld(), town.descentPos().offset(-3, 0, 0));
            return InteractionResult.CONSUME;
        }
        if (!town.hasFlag(FoundryKeeperEntity.FLAG)) {
            refuse(sp, here, pos);
            com.cybersicilian.exile_core.hints.ExileHints.fire(sp, "exile_frontier:sealed", "descent");
            return InteractionResult.CONSUME;
        }
        ServerLevel below = Below.level(here.getServer());
        if (below == null) {
            return InteractionResult.FAIL;
        }
        BlockPos landing = landing(below, town);
        boolean opened = SeeThroughPortals.get()
                .map(portals -> DescentDrop.open(here, pos, below, landing, town, portals))
                .orElse(false);
        if (!opened) {
            travel(sp, below, DescentDrop.column(landing));
        }
        return InteractionResult.CONSUME;
    }

    /** The landing in the layer below, built on the spot if there is none yet (or the one recorded is elsewhere). */
    static BlockPos landing(ServerLevel below, FoundryData town) {
        BlockPos landing = town.landingIn(below.dimension());
        if (landing == null) {
            landing = FoundryBuilder.buildLanding(below, Below.LANDING);
            town.recordLanding(below.dimension(), landing);
        }
        return landing;
    }

    /** The gate won't open: a knock and the "no" cue, nothing on screen. */
    private static void refuse(ServerPlayer player, ServerLevel level, BlockPos pos) {
        Cue.no(player, pos, Why.OWNED);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.6F);
    }

    private static void travel(ServerPlayer player, ServerLevel to, BlockPos at) {
        player.teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot(), player.getXRot());
        to.playSound(null, at, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.5F);
        to.sendParticles(ParticleTypes.LARGE_SMOKE, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 30, 0.4, 0.8, 0.4, 0.01);
    }
}
