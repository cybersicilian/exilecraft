package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.Shell;
import com.mojang.serialization.MapCodec;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A factory port: set into a factory building's shell (an addon in its wall slots), it pairs with a port in the
 * matching wall of the room inside, and passes one thing through by its role (the shell rule's {@link Shell.Role}):
 * items in, items out, fluids in, fluids out, or power. A pipe, belt or funnel on one side reaches whatever touches
 * its twin on the other. A wrench ({@code #c:tools/wrench}) turns its role; the twin follows. The inside twin cannot
 * be broken.
 */
public final class FactoryPortBlock extends BaseEntityBlock {
    public static final MapCodec<FactoryPortBlock> CODEC = simpleCodec(FactoryPortBlock::new);
    public static final EnumProperty<Role> ROLE = EnumProperty.create("role", Role.class);
    static final TagKey<Item> WRENCHES = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));

    /** {@link Shell.Role} as a blockstate value. */
    public enum Role implements StringRepresentable {
        ITEM_IN(Shell.Role.ITEM_IN), ITEM_OUT(Shell.Role.ITEM_OUT), FLUID_IN(Shell.Role.FLUID_IN),
        FLUID_OUT(Shell.Role.FLUID_OUT), POWER(Shell.Role.POWER);

        public final Shell.Role rule;

        Role(Shell.Role rule) { this.rule = rule; }

        public boolean items() { return this == ITEM_IN || this == ITEM_OUT; }

        public boolean fluids() { return this == FLUID_IN || this == FLUID_OUT; }

        public boolean power() { return this == POWER; }

        public Role next() { return values()[(ordinal() + 1) % values().length]; }

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public FactoryPortBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(ROLE, Role.ITEM_IN));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) { b.add(ROLE); }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new FactoryPortBlockEntity(pos, state); }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        // The inside twin is part of the room's wall.
        if (level.getBlockEntity(pos) instanceof FactoryPortBlockEntity be && be.inside()) return 0;
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(WRENCHES)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof FactoryPortBlockEntity be) {
            Role next = state.getValue(ROLE).next();
            Beats.beat(player, WorkBeat.CRANK, "mechanical");
            be.setRole(next);   // the port's face shows its role (blockstate role=...)
            if (player instanceof ServerPlayer sp) Cue.mark(sp, pos);
            com.cybersicilian.exile_core.event.HandActs.portTurned(player);   // Engineering (#2145)
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }
}
