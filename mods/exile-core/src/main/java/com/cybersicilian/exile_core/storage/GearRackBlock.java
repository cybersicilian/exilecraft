package com.cybersicilian.exile_core.storage;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Storage you can see (#389; design bible: Storage): what it holds is drawn where it is kept, in a grid of places.
 * <ul>
 *   <li>A weapon rack holds four weapons or tools ({@code #exile_core:racks/weapons}) side by side.</li>
 *   <li>An armour rack holds one set ({@code #exile_core:racks/armour}), each piece at its own height, head to feet.</li>
 *   <li>A brew shelf holds 64 brews ({@code #exile_core:racks/brews}) on two boards of two places, as a drawer does:
 *       bottles of one brew share a place, up to {@link Kind#perPlace} of them, and the bottles standing on the board
 *       grow from one to six as the place fills.</li>
 *   <li>Set-down brews are bottles stood on a surface (sneak-use a brew on the top of a block, {@link SetDown}): up to
 *       four, one to a corner. The block is the bottles; taking the last one takes it away.</li>
 * </ul>
 * Using a piece on it puts it in the place you point at (a shelf takes the whole held stack); an empty hand takes back
 * one from the place you point at. An empty place opens a rack's row; on a shelf, taking from the same place again
 * at once takes the rest of it (sneaking with both hands empty is Carry On's, which lifts the whole rack, #1871).
 * They are storage boxes otherwise: the contents drop when broken, and nearby
 * storage and the recipe rack read them ({@code #exile_core:items_only}).
 */
public final class GearRackBlock extends StorageBoxBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Armour places, top to bottom. */
    private static final EquipmentSlot[] SET = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** A rack's grid: {@code cols} across as you face it, {@code rows} top to bottom (front to back when set down). */
    public enum Kind implements StringRepresentable {
        WEAPONS(4, 1, 1, "weapons"), ARMOUR(1, 4, 1, "armour"), BREWS(2, 2, 16, "brews"), SET_DOWN(2, 2, 1, "brews");

        public final int cols, rows, perPlace;
        /** The {@code #exile_core:racks/<holds>} tag it takes. */
        public final String holds;

        Kind(int cols, int rows, int perPlace, String holds) {
            this.cols = cols;
            this.rows = rows;
            this.perPlace = perPlace;
            this.holds = holds;
        }

        public int places() { return cols * rows; }

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final MapCodec<GearRackBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(GearRackBlock::kind),
            propertiesCodec()).apply(i, GearRackBlock::new));

    /** Shapes facing north; turned for the others. The shelf stands against the block behind it. */
    private static final VoxelShape WEAPONS_NS = box(0, 0, 5, 16, 16, 11), WEAPONS_EW = box(5, 0, 0, 11, 16, 16),
            ARMOUR = box(3, 0, 3, 13, 16, 13), SET_DOWN = box(2, 0, 2, 14, 9, 14);
    private static final VoxelShape[] SHELF = {box(0, 0, 8, 16, 16, 16), box(0, 0, 0, 8, 16, 16),
            box(0, 0, 0, 16, 16, 8), box(8, 0, 0, 16, 16, 16)};   // north, east, south, west

    private final Kind kind;

    public GearRackBlock(Kind kind, Properties props) {
        super(1, kind.places(), false, StorageRegistry.rackTag(kind.holds), props);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Kind kind() { return kind; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected boolean crate() { return true; }

    @Override
    public boolean shown() { return true; }

    @Override
    public int perSlot() { return kind.perPlace; }

    /** Whether place {@code slot} takes {@code stack}: the rack's tag, and on an armour rack the piece for that height. */
    public boolean accepts(int slot, ItemStack stack) {
        if (slot < 0 || slot >= kind.places() || !stack.is(holds())) return false;
        if (kind != Kind.ARMOUR) return true;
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
        Direction facing = state.getValue(FACING);
        return switch (kind) {
            case ARMOUR -> ARMOUR;
            case SET_DOWN -> SET_DOWN;
            case BREWS -> SHELF[switch (facing) { case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; }];
            case WEAPONS -> facing.getAxis() == Direction.Axis.Z ? WEAPONS_NS : WEAPONS_EW;
        };
    }

    /** Set-down bottles are walked through, as flowers are. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return kind == Kind.SET_DOWN ? Shapes.empty() : super.getCollisionShape(state, level, pos, ctx);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return kind != Kind.SET_DOWN || canSupportCenter(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos from) {
        if (kind == Kind.SET_DOWN && dir == Direction.DOWN && !canSurvive(state, level, pos)) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();   // knocked over: onRemove drops the bottles
        }
        return super.updateShape(state, dir, neighbour, level, pos, from);
    }

    /** Pick-block on set-down bottles gives the bottle you point at, as there is no block item. */
    @Override
    public ItemStack getCloneItemStack(BlockState state, net.minecraft.world.phys.HitResult target, LevelReader level, BlockPos pos, Player player) {
        if (kind == Kind.SET_DOWN && level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box && target instanceof BlockHitResult hit) {
            ItemStack s = box.getItem(nearest(box, aimed(state, pos, hit.getLocation(), kind)));
            return s.copyWithCount(1);
        }
        return super.getCloneItemStack(state, target, level, pos, player);
    }

    /**
     * The place under the point: across a rack left to right as you face it and down it by height; on set-down bottles,
     * across and front to back.
     */
    public static int aimed(BlockState state, BlockPos pos, Vec3 at, Kind kind) {
        double x = at.x - pos.getX(), y = at.y - pos.getY(), z = at.z - pos.getZ();
        Direction facing = state.getValue(FACING);
        double across = switch (facing) {
            case NORTH -> 1 - x;
            case SOUTH -> x;
            case WEST -> z;
            default -> 1 - z;
        };
        double down = 1 - y;
        if (kind == Kind.SET_DOWN) {
            down = switch (facing) {   // front row first: the side the bottles face
                case NORTH -> z;
                case SOUTH -> 1 - z;
                case WEST -> x;
                default -> 1 - x;
            };
        }
        int col = Math.clamp((int) (across * kind.cols), 0, kind.cols - 1);
        int row = Math.clamp((int) (down * kind.rows), 0, kind.rows - 1);
        return row * kind.cols + col;
    }

    /** The filled place nearest {@code at}, or {@code at} itself when it holds something or nothing does. */
    static int nearest(StorageBoxBlockEntity box, int at) {
        if (!box.getItem(at).isEmpty()) return at;
        for (int i = 0; i < box.openSlots(); i++) if (!box.getItem(i).isEmpty()) return i;
        return at;
    }

    /**
     * Puts what {@code held} can spare into place {@code at}, or another that takes it: a place already holding that
     * brew first, then an empty one. A rack or set-down group takes one piece; a shelf place takes as many as it has
     * room for. Returns how many went in.
     */
    public int put(StorageBoxBlockEntity box, int at, ItemStack held, Player player) {
        int to = -1;
        if (fits(box, at, held)) to = at;
        for (int i = 0; i < kind.places() && to < 0; i++) {
            if (!box.getItem(i).isEmpty() && fits(box, i, held)) to = i;
        }
        for (int i = 0; i < kind.places() && to < 0; i++) if (box.getItem(i).isEmpty() && fits(box, i, held)) to = i;
        if (to < 0) return 0;
        ItemStack there = box.getItem(to);
        int room = Math.min(kind.perPlace, held.getMaxStackSize()) - there.getCount();
        int n = kind == Kind.BREWS ? Math.min(room, held.getCount()) : 1;
        ItemStack moved = held.copyWithCount(n);
        if (!player.getAbilities().instabuild) held.shrink(n);
        if (there.isEmpty()) box.setItem(to, moved);
        else {
            there.grow(n);
            box.setChanged();
        }
        return n;
    }

    /** Knock one displayed bottle off a permitted shelf at the actual point of impact. */
    public boolean dislodge(net.minecraft.server.level.ServerPlayer player, BlockHitResult hit) {
        var level = player.serverLevel();
        var pos = hit.getBlockPos();
        if ((kind != Kind.BREWS && kind != Kind.SET_DOWN) || !level.mayInteract(player,pos)
                || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level,pos,player)
                || !(level.getBlockEntity(pos) instanceof StorageBoxBlockEntity rack)) return false;
        int slot = aimed(level.getBlockState(pos),pos,hit.getLocation(),kind);
        var taken = rack.removeItem(slot,1);
        if (taken.isEmpty()) return false;
        var at = hit.getLocation().add(net.minecraft.world.phys.Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.2));
        var drop = new net.minecraft.world.entity.item.ItemEntity(level,at.x,at.y,at.z,taken);
        if (!level.addFreshEntity(drop)) {
            player.getInventory().placeItemBackInInventory(taken);
        }
        rack.jog();
        if (kind == Kind.SET_DOWN && rack.isEmpty()) level.removeBlock(pos,false);
        return true;
    }

    /** Ticks within which a second take of the same shelf place takes the rest (use repeats every 4 while held). */
    static final int RUN_TICKS = 10;
    /** Each player's last shelf take (server thread only); weak, so a player gone takes the entry with them. */
    private static final Map<Player, Take> LAST_TAKE = new WeakHashMap<>();

    private record Take(BlockPos pos, int at, long tick) {}

    /** Records this take, and whether it follows one of the same place within {@link #RUN_TICKS}. */
    private static boolean secondTake(Player player, BlockPos pos, int at, long now) {
        Take last = LAST_TAKE.put(player, new Take(pos.immutable(), at, now));
        return last != null && last.at() == at && last.pos().equals(pos) && now - last.tick() <= RUN_TICKS;
    }

    private boolean fits(StorageBoxBlockEntity box, int slot, ItemStack held) {
        if (!accepts(slot, held)) return false;
        ItemStack there = box.getItem(slot);
        if (there.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(there, held) && there.getCount() < Math.min(kind.perPlace, there.getMaxStackSize());
    }

    private SoundEvent putSound() {
        return kind == Kind.WEAPONS || kind == Kind.ARMOUR ? SoundEvents.ARMOR_EQUIP_GENERIC.value() : SoundEvents.GLASS_PLACE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty() || player.isShiftKeyDown()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level.getBlockEntity(pos) instanceof StorageBoxBlockEntity rack)) return ItemInteractionResult.FAIL;
        int at = kind == Kind.ARMOUR ? placeOf(held) : aimed(state, pos, hit.getLocation(), kind);
        if (at < 0 || !accepts(at, held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        if (put(rack, at, held, player) == 0) return ItemInteractionResult.FAIL;   // full: nowhere to put it
        level.playSound(null, pos, putSound(), SoundSource.BLOCKS, 0.8f, kind == Kind.SET_DOWN ? 1.4f : 1f);
        rack.jog();
        return ItemInteractionResult.CONSUME;
    }

    /**
     * Sneak with both hands empty is Carry On's lift (#1871: Ian kept carrying racks), so no rack verb sits there: an
     * empty place opens a rack's row, and on a shelf a second take of the same place within {@link #RUN_TICKS} (a
     * double use, or use held down) takes the rest of it, as a drawer gives a stack.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // A held piece the rack refused falls through to here: leave the rack alone rather than hand back what hangs there.
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof StorageBoxBlockEntity rack)) return InteractionResult.PASS;
        int at = aimed(state, pos, hit.getLocation(), kind);
        if (kind == Kind.SET_DOWN) at = nearest(rack, at);
        if (rack.getItem(at).isEmpty()) return kind == Kind.SET_DOWN ? InteractionResult.PASS : super.useWithoutItem(state, level, pos, player, hit);
        if (!level.isClientSide()) {
            ItemStack taken = rack.removeItem(at, kind == Kind.BREWS && secondTake(player, pos, at, level.getGameTime())
                    ? rack.getItem(at).getCount() : 1);
            if (!player.addItem(taken)) player.drop(taken, false);
            level.playSound(null, pos, kind == Kind.SET_DOWN || kind == Kind.BREWS ? SoundEvents.BOTTLE_FILL
                    : SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.6f, 1.2f);
            rack.jog();
            if (kind == Kind.SET_DOWN && rack.isEmpty()) level.removeBlock(pos, false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
