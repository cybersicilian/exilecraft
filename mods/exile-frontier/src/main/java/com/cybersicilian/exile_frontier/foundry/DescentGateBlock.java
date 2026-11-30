package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
 * The Descent and Ascent gates: a cast-iron hatch you open by hand. The Descent gate at the bottom of the
 * Sunken Foundry is the only way into the Nether, and it stays sealed until the Foundry Keeper falls. Once it
 * falls, opening the gate breaks the dais floor open into a see-through drop into the Nether ({@link DescentDrop})
 * when a portal mod is installed; without one the gate takes you straight down to the landing. The Ascent gate in
 * the Nether landing takes you back up to the Descent chamber.
 */
public class DescentGateBlock extends Block {
    /** Where the Nether landing goes: under the Foundry, inside the Nether's middle band. */
    public static final BlockPos LANDING = new BlockPos(0, 64, 0);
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
        if (down) {
            if (!town.hasFlag(FoundryKeeperEntity.FLAG)) {
                Cue.no(sp, pos);
                com.cybersicilian.exile_core.hints.ExileHints.fire(sp, "exile_frontier:sealed", "descent");
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.6F);
                return InteractionResult.CONSUME;
            }
            ServerLevel nether = here.getServer().getLevel(Level.NETHER);
            if (nether == null) {
                return InteractionResult.FAIL;
            }
            BlockPos landing = town.netherLanding();
            if (landing == null) {
                landing = FoundryBuilder.buildNetherLanding(nether, LANDING);
                town.recordNetherLanding(landing);
            }
            BlockPos nowLanding = landing;
            boolean opened = SeeThroughPortals.get()
                    .map(portals -> DescentDrop.open(here, pos, nether, nowLanding, town, portals))
                    .orElse(false);
            if (!opened) {
                travel(sp, nether, DescentDrop.column(landing));
            }
        } else {
            ServerLevel overworld = here.getServer().overworld();
            // Beside the dais, clear of the hole when the floor is open.
            travel(sp, overworld, town.descentPos().offset(-3, 0, 0));
        }
        return InteractionResult.CONSUME;
    }

    private static void travel(ServerPlayer player, ServerLevel to, BlockPos at) {
        player.teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot(), player.getXRot());
        to.playSound(null, at, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.5F);
        to.sendParticles(ParticleTypes.LARGE_SMOKE, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 30, 0.4, 0.8, 0.4, 0.01);
    }
}
