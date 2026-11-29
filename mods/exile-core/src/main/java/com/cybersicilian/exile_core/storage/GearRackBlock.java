package com.cybersicilian.exile_core.storage;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The armory's storage tiles (#389; design bible: Storage): gear is the one kind of item the storage rules had no home
 * for, so it hangs where you can see it. A weapon rack holds four weapons or tools ({@code #exile_core:racks/weapons})
 * side by side; an armour rack holds one set ({@code #exile_core:racks/armour}), each piece at its own height, head
 * to feet. Using a piece on a rack hangs it in the place you point at; an empty hand takes back the piece you point
 * at, and sneaking opens the rack's row. They are storage boxes otherwise: the contents drop when broken, and nearby
 * storage and the recipe rack read them ({@code #exile_core:items_only}).
 */
public final class GearRackBlock extends StorageBoxBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final int PLACES = 4;
    /** Armour places, top to bottom. */
    private static final EquipmentSlot[] SET = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public enum Kind implements StringRepresentable {
        WEAPONS, ARMOUR;

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final MapCodec<GearRackBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(GearRackBlock::kind),
            propertiesCodec()).apply(i, GearRackBlock::new));

    /** Shapes facing north; turned for the others. */
    private static final VoxelShape WEAPONS_NS = box(0, 0, 5, 16, 16, 11), WEAPONS_EW = box(5, 0, 0, 11, 16, 16),
            ARMOUR = box(3, 0, 3, 13, 16, 13);

    private final Kind kind;

    public GearRackBlock(Kind kind, Properties props) {
        super(1, PLACES, false, StorageRegistry.rackTag(kind.getSerializedName()), null, props);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Kind kind() { return kind; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected boolean crate() { return true; }

    /** Whether place {@code slot} takes {@code stack}: the rack's tag, and on an armour rack the piece for that height. */
    public boolean accepts(int slot, ItemStack stack) {
        if (slot < 0 || slot >= PLACES || !stack.is(holds())) return false;
        if (kind == Kind.WEAPONS) return true;
        Equipable e = Equipable.get(stack);
        return e != null && e.getEquipmentSlot() == SET[slot];
    }

    /** The armour place a piece goes to, or -1. */
    static int placeOf(ItemStack stack) {
        Equipable e = Equipable.get(stack);
        if (e == null) return -1;
        for (int i = 0; i < SET.length; i++) if (SET[i] == e.getEquipmentSlot()) return i;
        return -1;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (kind == Kind.ARMOUR) return ARMOUR;
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? WEAPONS_NS : WEAPONS_EW;
    }

    /** The place under the point: across a weapon rack left to right as you face it; down an armour rack by height. */
    static int aimed(BlockState state, BlockPos pos, BlockHitResult hit, Kind kind) {
        double x = hit.getLocation().x - pos.getX(), y = hit.getLocation().y - pos.getY(), z = hit.getLocation().z - pos.getZ();
        if (kind == Kind.ARMOUR) return Math.clamp((int) ((1 - y) * PLACES), 0, PLACES - 1);
        Direction facing = state.getValue(FACING);
        double across = switch (facing) {
            case NORTH -> 1 - x;
            case SOUTH -> x;
            case WEST -> z;
            default -> 1 - z;
        };
        return Math.clamp((int) (across * PLACES), 0, PLACES - 1);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty() || player.isShiftKeyDown()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level.getBlockEntity(pos) instanceof StorageBoxBlockEntity rack)) return ItemInteractionResult.FAIL;
        int at = kind == Kind.ARMOUR ? placeOf(held) : aimed(state, pos, hit, kind);
        if (at < 0 || !accepts(at, held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!rack.getItem(at).isEmpty()) {
            at = -1;
            for (int i = 0; i < PLACES && at < 0; i++) if (rack.getItem(i).isEmpty() && accepts(i, held)) at = i;
            if (at < 0) return ItemInteractionResult.FAIL;   // full: nowhere to hang it
        }
        if (!level.isClientSide()) {
            rack.setItem(at, held.split(1));
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.BLOCKS, 0.8f, 1f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) return super.useWithoutItem(state, level, pos, player, hit);   // the rack's row
        // A held piece the rack refused falls through to here: leave the rack alone rather than hand back what hangs there.
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof StorageBoxBlockEntity rack)) return InteractionResult.PASS;
        int at = aimed(state, pos, hit, kind);
        if (rack.getItem(at).isEmpty()) return super.useWithoutItem(state, level, pos, player, hit);
        if (!level.isClientSide()) {
            ItemStack taken = rack.removeItem(at, 1);
            if (!player.addItem(taken)) player.drop(taken, false);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8f, 1f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
