package com.cybersicilian.exile_core.homecraft;

import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.cybersicilian.exile_core.storage.StorageBoxBlock;
import com.cybersicilian.exile_core.storage.StorageBoxBlockEntity;
import com.cybersicilian.exile_core.storage.StorageRules;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Visible, individually addressable places. The same inventory backs hand, nearby and automation access. */
public final class ServingBlock extends StorageBoxBlock {
    public enum Kind implements StringRepresentable {
        LOW_TABLE(1, 1, 9), REFECTORY_TABLE(8, 1, 16), PANTRY_BASKET(2, 8, 9),
        PANTRY_CUPBOARD(9, 64, 16), FODDER_NET(1, 1, 10);

        final int slots, limit, height;
        Kind(int slots, int limit, int height) {
            this.slots = slots;
            this.limit = limit;
            this.height = height;
        }
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final MapCodec<ServingBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(b -> b.kind),
            propertiesCodec()).apply(i, ServingBlock::new));
    private final Kind kind;

    ServingBlock(Kind kind, Properties props) {
        super(1, kind.slots, false, props);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public boolean shown() { return true; }
    @Override public int perSlot() { return kind.limit; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction face = c.getClickedFace();
        return defaultBlockState().setValue(FACING, hangs() && face.getAxis().isHorizontal()
                ? face : c.getHorizontalDirection().getOpposite());
    }
    @Override protected BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    private boolean hangs() { return kind == Kind.PANTRY_BASKET || kind == Kind.FODDER_NET; }

    @Override protected boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
        if (!hangs()) return true;
        Direction out = s.getValue(FACING);
        BlockPos wall = pos.relative(out.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, out)
                || level.getBlockState(pos.above()).isFaceSturdy(level, pos.above(), Direction.DOWN);
    }

    @Override protected BlockState updateShape(BlockState s, Direction dir, BlockState other, LevelAccessor level,
            BlockPos pos, BlockPos next) {
        return canSurvive(s, level, pos) ? s : Blocks.AIR.defaultBlockState();
    }

    @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return hangs() ? box(1, 3, 1, 15, 15, 15) : box(0, 0, 0, 16, kind.height, 16);
    }

    public boolean accepts(ItemStack stack) {
        if (stack.isEmpty() || StorageRules.refusedInItemStorage(stack)) return false;
        return switch (kind) {
            case FODDER_NET -> stack.is(Items.WHEAT);
            case PANTRY_BASKET, PANTRY_CUPBOARD -> stack.has(DataComponents.FOOD) || stack.is(Items.WHEAT)
                    || stack.is(Items.SUGAR) || stack.is(Items.EGG) || stack.is(ItemTags.CHICKEN_FOOD);
            default -> true;
        };
    }

    /** Centres in sixteenths, in the block's north-facing model. */
    public Vec3 place(int slot) {
        return switch (kind) {
            case LOW_TABLE -> new Vec3(8, 12, 8);
            case REFECTORY_TABLE -> new Vec3(4 + 8 * (slot % 2), slot < 4 ? 19 : 7, 4 + 8 * ((slot / 2) % 2));
            case PANTRY_CUPBOARD -> new Vec3(3.5 + 4.5 * (slot % 3), 13 - 5 * (slot / 3), 3);
            case PANTRY_BASKET -> new Vec3(5 + 6 * slot, 10, 6);
            case FODDER_NET -> new Vec3(8, 11, 7);
        };
    }

    private int nearest(BlockState s, BlockHitResult hit) {
        Vec3 at = hit.getLocation().subtract(Vec3.atCenterOf(hit.getBlockPos()))
                .yRot((float)Math.toRadians(s.getValue(FACING).toYRot() - 180)).scale(16).add(8, 8, 8);
        int best = 0;
        for (int i = 1; i < kind.slots; i++)
            if (place(i).distanceToSqr(at) < place(best).distanceToSqr(at)) best = i;
        return best;
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack held, BlockState s, Level level, BlockPos pos,
            Player p, InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!accepts(held)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box) {
            int index = nearest(s, hit);
            ItemStack old = box.getItem(index);
            int amount = Math.min(held.getCount(), Math.min(perSlot(), held.getMaxStackSize()) - old.getCount());
            if (amount > 0 && (old.isEmpty() || ItemStack.isSameItemSameComponents(old, held))) {
                box.setItem(index, held.copyWithCount(amount + old.getCount()));
                held.shrink(amount);
                level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6f, 1);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box) {
            int slot = nearest(s, hit);
            if (box.getItem(slot).isEmpty()) return InteractionResult.PASS;
            ItemStack out = box.removeItem(slot, perSlot());
            if (!out.isEmpty()) p.getInventory().placeItemBackInInventory(out);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public void wake(Level level, BlockPos pos) {
        if (kind == Kind.FODDER_NET && !level.isClientSide) level.scheduleTick(pos, this, 80);
    }

    /** One ration feeds one hungry grazer without starting breeding. A trough owns herd feeding. */
    @Override protected void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        if (kind != Kind.FODDER_NET || !(level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box)
                || !box.getItem(0).is(Items.WHEAT)) return;
        for (Animal animal : level.getEntitiesOfClass(Animal.class, new AABB(pos).inflate(1.5, 1, 1.5))) {
            if (!animal.isAlive() || Livestock.fed(animal) || !animal.isFood(box.getItem(0))) continue;
            Vec3 mouth = pos.getCenter().relative(s.getValue(FACING), 0.5);
            if (level.clip(new net.minecraft.world.level.ClipContext(animal.getEyePosition(), mouth,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, animal)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
            box.removeItem(0, 1);
            Livestock.ate(animal);
            animal.playSound(SoundEvents.GENERIC_EAT, 0.7f, 1);
            return;
        }
        wake(level, pos);
    }
}
