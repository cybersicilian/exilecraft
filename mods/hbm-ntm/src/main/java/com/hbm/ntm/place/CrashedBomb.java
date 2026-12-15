package com.hbm.ntm.place;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.Signal;
import com.hbm.ntm.api.ContaminationSink;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * The crashed bomb at the atomic test range (#2529; upstream {@code TileEntityCrashedBomb}): an old device that never
 * went off. Defused by cutting its {@link #WIRES} wires with shears, crouched and careful; each cut is one step, and the
 * last one leaves it safe to take apart for parts ({@code hbm:gameplay/crashed_bomb}, so the pack's drop rules hold).
 * A cut made standing, or a pickaxe taken to it before it is safe, sets it off: a conventional blast (the core is long
 * spent) and a spill of old contamination.
 */
public final class CrashedBomb extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final int WIRES = 3;
    public static final IntegerProperty CUT = IntegerProperty.create("cut", 0, WIRES);
    public static final ResourceKey<LootTable> PARTS = ResourceKey.create(Registries.LOOT_TABLE, HbmNtm.id("gameplay/crashed_bomb"));
    /** The spill a set-off bomb leaves on its chunk. */
    static final double SPILL = 60;

    public CrashedBomb(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH).setValue(CUT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, CUT); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_SHEAR)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel sl)) return ItemInteractionResult.SUCCESS;
        cut(sl, pos, state, player);
        return ItemInteractionResult.CONSUME;
    }

    /** One wire cut by {@code player}: careful (crouched) it is a step, else the bomb goes off. */
    public static void cut(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        if (!player.isShiftKeyDown()) {
            setOff(level, pos);
            return;
        }
        int cut = state.getValue(CUT) + 1;
        level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1f, 1.4f + 0.2f * cut);
        if (cut < WIRES) {
            level.setBlock(pos, state.setValue(CUT, cut), Block.UPDATE_ALL);
            // The snip rises in pitch a wire, and the lamps count the wires cut: no words (the pack has no action bar).
            Signal.gauge(level, pos, cut / (double) WIRES);
            return;
        }
        level.removeBlock(pos, false);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.GIFT);
        for (ItemStack part : level.getServer().reloadableRegistries().getLootTable(PARTS).getRandomItems(params)) {
            Block.popResource(level, pos, part);
        }
        // Defused: the casing falls open and its parts lie where it stood.
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1f, 0.7f);
        Signal.ok(level, pos);
    }

    /** It goes off: a blast, and the old core's dust on the chunk. */
    public static void setOff(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5f, Level.ExplosionInteraction.TNT);
        ContaminationSink.get().contaminate(level, pos, ContaminationSink.Kind.SPILL, SPILL);
    }

    /** Broken before it is safe, it goes off (the last cut removes it, so a standing bomb is never safe). */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockState out = super.playerWillDestroy(level, pos, state, player);
        if (level instanceof ServerLevel sl && !player.getAbilities().instabuild) setOff(sl, pos);
        return out;
    }
}
