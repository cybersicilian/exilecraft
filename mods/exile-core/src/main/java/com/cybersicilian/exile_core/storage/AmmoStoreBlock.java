package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.gear.AmmoRefills;
import com.cybersicilian.exile_core.part.Shows.Shown;
import com.cybersicilian.exile_core.part.Turned;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An ammo store ({@code docs/ammo-and-turrets.md}, #1838) that shows what it holds where it is kept: arrows stand in the
 * arrow rack's three quivers, rounds lie in the ammo crate's nine cells under a lid that lifts as you come near, shells
 * lie on the munitions rack's three shelves. There is no screen: ammo held to it goes into the place you point at (or the
 * nearest that takes it), and an empty hand tops up your worn ammo slots of its kind, or, when they are full, takes the
 * stack you point at. Turrets and fire control draw from it as from any container.
 */
public final class AmmoStoreBlock extends StorageBoxBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final int PLACES = 9;

    /** What a store holds, the worn slots it refills, its shape facing north and where its places are. */
    public enum Kind implements StringRepresentable {
        ARROWS("arrows", Ammo.Kind.ARROWS, Shapes.or(Block.box(0, 0, 3, 16, 2, 13), Block.box(2, 2, 5, 14, 12, 11),
                Block.box(0, 2, 6, 16, 13, 10))),
        ROUNDS("bullets", Ammo.Kind.BULLETS, Block.box(1, 0, 3, 15, 10, 13)),
        SHELLS("munitions", null, Shapes.or(Block.box(0, 0, 0, 16, 2, 16), Block.box(0, 2, 2, 16, 16, 14)));

        final String holds;
        @Nullable final Ammo.Kind refills;
        final VoxelShape[] shapes;

        Kind(String holds, @Nullable Ammo.Kind refills, VoxelShape north) {
            this.holds = holds;
            this.refills = refills;
            this.shapes = Turned.shapes(north);
        }

        /** Place {@code i}'s middle in texels, facing north: three quivers of three, three rows of cells, three shelves. */
        Vec3 place(int i) {
            int a = i / 3, b = i % 3;
            return switch (this) {
                case ARROWS -> new Vec3(4 + 4 * a + new double[]{-1, 1, 0}[b], 12, new double[]{6, 6.5, 8}[b]);
                case ROUNDS -> new Vec3(4 + 4 * b, 5.2, 5.4 + 2.6 * a);
                case SHELLS -> new Vec3(4 + 4 * b, 4.8 + 5 * a, 8);
            };
        }

        /** How near a point is to a place: across the top for the rack and crate, across the face for the shelves. */
        double far(Vec3 place, Vec3 at) {
            double dx = place.x - at.x, dy = place.y - at.y, dz = place.z - at.z;
            return this == SHELLS ? dx * dx + dy * dy : dx * dx + dz * dz;
        }

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final MapCodec<AmmoStoreBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(AmmoStoreBlock::kind),
            propertiesCodec()).apply(i, AmmoStoreBlock::new));

    private final Kind kind;

    public AmmoStoreBlock(Kind kind, Properties props) {
        super(1, PLACES, false, StorageRegistry.ammoTag(kind.holds), props);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Kind kind() { return kind; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    public boolean shown() { return true; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) { return state.setValue(FACING, rot.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return kind.shapes[state.getValue(FACING).get2DDataValue()];
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) { return Shapes.block(); }

    /** The place nearest the point, in the block as it faces north. */
    private int aimed(BlockState state, BlockPos pos, Vec3 hit) {
        Vec3 at = Turned.toNorth(hit.subtract(Vec3.atLowerCornerOf(pos)), state.getValue(FACING)).scale(16);
        int best = 0;
        for (int i = 1; i < PLACES; i++) if (kind.far(kind.place(i), at) < kind.far(kind.place(best), at)) best = i;
        return best;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!held.is(holds())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box)) return ItemInteractionResult.FAIL;
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        int n = put(box, aimed(state, pos, hit.getLocation()), held, player);
        if (n > 0) level.playSound(null, pos, kind == Kind.SHELLS ? SoundEvents.NETHERITE_BLOCK_PLACE : SoundEvents.BUNDLE_INSERT,
                SoundSource.BLOCKS, 0.6f, 1.1f);
        else if (player instanceof ServerPlayer sp) Cue.no(sp, pos);
        return ItemInteractionResult.CONSUME;
    }

    /** Puts as much of {@code held} as fits into place {@code at}, then the places holding the same, then empty ones. */
    private static int put(StorageBoxBlockEntity box, int at, ItemStack held, Player player) {
        int before = held.getCount();
        ItemStack left = held.copy();
        List<Integer> order = new ArrayList<>(List.of(at));
        for (int i = 0; i < PLACES; i++) if (i != at && ItemStack.isSameItemSameComponents(box.getItem(i), held)) order.add(i);
        for (int i = 0; i < PLACES; i++) if (box.getItem(i).isEmpty()) order.add(i);
        for (int i : order) {
            if (left.isEmpty()) break;
            ItemStack there = box.getItem(i);
            if (!box.canPlaceItem(i, left) || !there.isEmpty() && !ItemStack.isSameItemSameComponents(there, left)) continue;
            int room = Math.min(box.getMaxStackSize(), left.getMaxStackSize()) - there.getCount();
            int n = Math.min(room, left.getCount());
            if (n <= 0) continue;
            if (there.isEmpty()) box.setItem(i, left.copyWithCount(n));
            else {
                there.grow(n);
                box.setChanged();
            }
            left.shrink(n);
        }
        int moved = before - left.getCount();
        if (!player.getAbilities().instabuild) held.shrink(moved);
        return moved;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box)) return InteractionResult.PASS;
        if (kind.refills != null && AmmoRefills.fromStore(player, kind.refills, box) > 0) return InteractionResult.CONSUME;
        int at = aimed(state, pos, hit.getLocation());
        if (box.getItem(at).isEmpty()) {
            for (int i = 0; i < PLACES && box.getItem(at).isEmpty(); i++) if (!box.getItem(i).isEmpty()) at = i;
        }
        ItemStack got = box.removeItem(at, box.getItem(at).getCount());
        if (got.isEmpty()) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, pos);
            return InteractionResult.CONSUME;
        }
        player.getInventory().placeItemBackInInventory(got);
        level.playSound(null, pos, SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.BLOCKS, 0.6f, 1.0f);
        return InteractionResult.CONSUME;
    }

    /** What it holds as it stands: an arrow or three to a place, rounds in layers, a shell to a place. */
    List<Shown> shown(StorageBoxBlockEntity box) {
        List<Shown> out = new ArrayList<>();
        for (int i = 0; i < PLACES; i++) {
            ItemStack s = box.getItem(i);
            if (s.isEmpty()) continue;
            Vec3 p = kind.place(i);
            int more = Math.min(2, (s.getCount() - 1) * 3 / Math.max(1, s.getMaxStackSize()));
            for (int k = 0; k <= more; k++) {
                out.add(switch (kind) {
                    case ARROWS -> new Shown(s, (float) p.x + 0.5f * k, (float) p.y, (float) p.z, 0, 60 * (i % 3) + 50 * k, 135, 0.45f);
                    case ROUNDS -> new Shown(s, (float) p.x, (float) p.y + 0.5f * k, (float) p.z, 90, 25 * k, 0, 0.3f);
                    case SHELLS -> new Shown(s, (float) p.x + (k - more / 2f) * 1.2f, (float) p.y, (float) p.z, 0, 0, 0, 0.45f);
                });
            }
        }
        return out;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        if (kind.refills != null) lines.add(Component.translatable("exile_core.storage.refills").withStyle(ChatFormatting.GRAY));
    }
}
