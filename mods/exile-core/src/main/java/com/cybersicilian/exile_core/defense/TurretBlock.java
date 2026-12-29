package com.cybersicilian.exile_core.defense;

import net.minecraft.world.phys.shapes.Shapes;
import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A base-defence turret ({@code docs/ammo-and-turrets.md}): the arrow and musket turrets (Act 1), the coin turret and CBC
 * fire control (Act 3).
 * Which it is is its {@link Kind}; the brain is {@link TurretBlockEntity}. {@link #POWERED} is fire control's signal to
 * the cannon mount it sits against; the arrow turret never powers. The head turns to its target, the string stands drawn
 * while there is a round to loose, and fire control's dials and lever say the rest; using it says how many rounds it reaches.
 *
 * <p>A {@link #trap()} block is a structure's dart trap (#1197): a full block set in a wall, the same brain in trap mode
 * ({@link Trap}), placed only by structure templates ({@link TrapStage}); no recipe, and it drops nothing.
 */
public final class TurretBlock extends FacingEntityBlock implements Tell.Source {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    /** What a turret fires. */
    public enum Kind {
        ARROW(ArrowLauncher::new),
        COIN(CoinLauncher::new),
        GUN(GunLauncher::new),
        CANNON(CannonFireControl::new);

        private final Supplier<Launcher> make;

        Kind(Supplier<Launcher> make) { this.make = make; }
    }

    public static final MapCodec<TurretBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.xmap(Kind::valueOf, Kind::name).fieldOf("launcher").forGetter(TurretBlock::kind),
            Codec.BOOL.optionalFieldOf("trap", false).forGetter(TurretBlock::trap),
            propertiesCodec()).apply(i, TurretBlock::new));

    private final Kind kind;
    private final boolean trap;
    private final Launcher launcher;

    public TurretBlock(Kind kind, Properties props) {
        this(kind, false, props);
    }

    /** {@code trap}: a structure's dart trap (#1197), a full block that shoots players after a tell. */
    public TurretBlock(Kind kind, boolean trap, Properties props) {
        super(trap ? Shapes.block() : kind == Kind.CANNON ? Shapes.or(box(0, 0, 1, 16, 8, 16), box(0, 8, 8, 16, 16, 16))
                : Shapes.or(box(1, 0, 1, 15, 8, 15), box(4, 8, 4, 12, 14, 12)), props);
        this.kind = kind;
        this.trap = trap;
        this.launcher = kind.make.get();
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
    }

    public Kind kind() { return kind; }

    /** Whether this is a structure's dart trap (#1197) rather than a base turret. */
    public boolean trap() { return trap; }

    Launcher launcher() { return launcher; }

    /**
     * Rounds the containers touching the turret at {@code pos} hold for it, or -1 when no turret of this kind stands
     * there: the Command Post's prep list counts the dry ones (#1908).
     */
    public static int rounds(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof TurretBlock t ? TurretBlockEntity.rounds(level, pos, t.launcher) : -1;
    }

    /**
     * How far the turret at {@code pos} reaches, in blocks, or -1 when no turret of this kind stands there: the Command
     * Post counts the sides a bombard could shell the town from beyond every gun (#1946).
     */
    public static double range(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof TurretBlockEntity be && be.fort().commissioned())
            return be.fort().online() && be.fort().gun() ? be.fort().radius() : -1;
        return level.getBlockState(pos).getBlock() instanceof TurretBlock t ? t.launcher.profile().range() : -1;
    }

    /** The crate a fed turret wants topped up, if it does (#1924; the Command Post's haulers read it). */
    public static java.util.Optional<TurretBlockEntity.Feed> feed(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof TurretBlock t ? TurretBlockEntity.feed(level, pos, t.launcher) : java.util.Optional.empty();
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(POWERED);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new TurretBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, DefenseRegistry.TURRET_BE.get(), TurretBlockEntity::serverTick);
    }

    /** A plate, tripwire or wire beside a trap changed: it reads its trigger at once. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moved) {
        super.neighborChanged(state, level, pos, from, fromPos, moved);
        if (trap && level.getBlockEntity(pos) instanceof TurretBlockEntity be && be.trap() != null) be.trap().stir();
    }

    @Override
    protected boolean isSignalSource(BlockState state) { return kind == Kind.CANNON; }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        return state.getValue(POWERED) ? 15 : 0;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (trap) return InteractionResult.PASS;   // a trap is a wall stone to the hand: it says nothing of its store
        if (level instanceof ServerLevel server && player instanceof net.minecraft.server.level.ServerPlayer sp) {
            if (server.getBlockEntity(pos) instanceof TurretBlockEntity be && be.fort().inspect(be,server,sp))
                return InteractionResult.SUCCESS;
            if (launcher.muzzle(server, pos) == null) Cue.no(sp, pos, Why.MISSING);
            else Cue.glance(sp, pos, Cue.Gauge.FILL, Math.min(1.0, TurretBlockEntity.rounds(server, pos, launcher) / (double) TurretBlockEntity.FULL));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("exile_core.turret." + (trap ? "trap" : kind.name().toLowerCase(java.util.Locale.ROOT)) + ".desc")
                .withStyle(ChatFormatting.GRAY));
    }

    /** Read at rest while a player looks (cue/Tell, #2624): the turret shows its rounds, or the brass mark when it has no muzzle, as a click shows. */
    @Override
    public Tell tellAt(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        if (trap) return null;   // a trap shows nothing at rest: its tell is the click before it fires
        if (launcher.muzzle(level, pos) == null) return Tell.Reading.of(null, new com.cybersicilian.exile_core.work.Step.Blocked(java.util.List.of(pos)));
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, Math.min(1.0, TurretBlockEntity.rounds(level, pos, launcher) / (double) TurretBlockEntity.FULL)));
    }
}
