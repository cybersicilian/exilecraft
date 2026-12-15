package com.cybersicilian.exile_legends.thanok;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.heat.Heat;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A forge-hall's hearth over Thanok's magma (#2267): the hottest fire an Act 4 smith can reach
 * ({@link HeatLevel#BLAZING} while its damper is open, {@code lit}). The overseers keep the dampers: use the hearth
 * and the fee comes out of your purse and it burns for a day; a collared people's kin is turned away, and the one
 * who sold the rising pays nothing. Once Thanok is free ({@link ThanokState#free}) it opens to anyone for nothing
 * and is not shut again.
 */
public class MagmaHearthBlock extends Block implements Heat.Source {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** The overseers' fee, in copper, for a day at one hearth. */
    public static final long FEE = 40;
    /** How long a fee keeps the damper open: a day. */
    public static final int DAY = 24_000;

    public MagmaHearthBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    public Optional<HeatLevel> heat(Level level, BlockPos pos, BlockState state) {
        return state.getValue(LIT) ? Optional.of(HeatLevel.BLAZING) : Optional.empty();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(LIT)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) open(sp, (ServerLevel) level, pos);
        return InteractionResult.CONSUME;
    }

    /** Asks for the hearth: true when its damper opened. */
    static boolean open(ServerPlayer player, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof MagmaHearthBlock)) return false;
        boolean free = ThanokState.get(level.getServer()).free();
        if (!free) {
            OverseerEntity keeper = ThanokRising.nearestOverseer(level, pos, 24);
            if (ThanokRising.runehand(player)) {
                // Read as escaped labour: the overseers' hearths are not for them (docs/places/mines-of-thanok.md).
                Cue.no(player, pos, Why.OWNED);
                if (keeper != null) Cue.say(keeper, Component.translatable("exile_legends.thanok.overseer.runehand"));
                return false;
            }
            // The one who sold the rising smiths for nothing: the hall remembers its friends (#3460).
            boolean friend = ThanokState.get(level.getServer()).informer(Characters.id(player));
            if (!friend && !Purse.pay(player, FEE)) {
                Cue.no(player, pos, Why.MISSING);
                if (keeper != null) Cue.say(keeper, Component.translatable("exile_legends.thanok.overseer.fee"));
                return false;
            }
            level.scheduleTick(pos, state.getBlock(), DAY);
        }
        level.setBlock(pos, state.setValue(LIT, true), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.0F, 0.6F);
        return true;
    }

    /** The paid day is over: the damper shuts, unless Thanok has been freed since. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(LIT) && !ThanokState.get(level.getServer()).free()) {
            level.setBlock(pos, state.setValue(LIT, false), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.6F);
        }
    }
}
