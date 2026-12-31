package com.cybersicilian.exile_core.compat.astikor;

import com.cybersicilian.exile_core.storage.PackAnimals;
import com.cybersicilian.exile_core.storage.StockpileService;
import com.jusipat.astikorcartsredux.AstikorCartsReduxConfig;
import com.jusipat.astikorcartsredux.entity.AbstractCargoCart;
import com.jusipat.astikorcartsredux.util.CartWheel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The wheelbarrow (Act 0): one wheel, a plank tray of nine slots, pushed ahead of you rather than pulled behind like
 * the hand cart. Chests refuse placeable blocks (the storage rule), so the barrow is how loose earth, stone and logs
 * move. Its verb is the tip: sneak-use it with its nose at a stockpile and the load is shelved there in one go, blocks
 * onto the piles and items into the chests within two blocks ({@link StockpileService#putNear}); what is left goes into any
 * other container at the nose, and the rest stays; anywhere else sneak-use opens the tray ({@link CartControls}), which
 * holds as much as {@link com.cybersicilian.exile_core.vehicle.VehicleKind#WHEELBARROW} allows. It is AstikorCarts' drawn vehicle underneath
 * (use it to take hold and let go, wood from the planks, the load heaped in the tray), turned round: the barrow stands ahead of
 * whoever pushes it, facing where they face, and is solid only when parked so the pusher never walks into it.
 * Players push it, and so does anything in {@code #exile_core:pushes_wheelbarrows} (townsfolk).
 */
public final class WheelbarrowEntity extends AbstractCargoCart implements PackAnimals.Unloading {
    private boolean unloading;
    public static final int SLOTS = 9;
    public static final TagKey<EntityType<?>> PUSHERS =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("exile_core", "pushes_wheelbarrows"));
    /** From the pusher's edge to the barrow's centre: the reach of the handles. */
    private static final double HANDLES = 0.85;
    /** Further than this from where it should stand after a move, the barrow is caught on something: let go. */
    private static final double SLACK = 1.5;
    /** How far ahead of its centre the nose reaches, for the tip. */
    private static final double NOSE = 0.9;
    /** How far from the nose a tipped load is shelved, in blocks. */
    private static final int REACH = 2;

    public WheelbarrowEntity(EntityType<? extends Entity> type, Level level) {
        super(type, level, SLOTS);
        this.spacing = HANDLES;
    }

    /** One wheel, under the nose. */
    @Override
    public void initWheels() {
        this.wheels = List.of(new CartWheel(this, 0.0F, 0.55F, 2.0F));
    }

    /** Stands ahead of the pusher, facing their way, instead of trailing behind. */
    @Override
    public void pulledTick() {
        Entity pusher = getPulling();
        if (pusher == null) return;
        float yaw = pusher.getYRot();
        Vec3 goal = pusher.position().add(Vec3.directionFromRotation(0.0F, yaw).scale(spacing + 0.5 * pusher.getBbWidth()));
        Vec3 to = goal.subtract(position());
        setYRot(yaw);
        while (getYRot() - yRotO < -180.0F) yRotO -= 360.0F;
        while (getYRot() - yRotO >= 180.0F) yRotO += 360.0F;
        setXRot(0.0F);
        setOnGround(true);
        move(MoverType.SELF, getDeltaMovement().add(to.x, pusher.onGround() ? 0.0 : to.y, to.z));
        if (!isAlive()) return;
        if (level().isClientSide()) {
            for (CartWheel wheel : wheels) wheel.tick();
        } else if (position().distanceTo(goal) > SLACK) {
            setPulling(null);
            return;
        }
        updatePassengers();
        if (drawn != null) drawn.pulledTick();
    }

    /** The way the barrow faces while pushed (Astikor's renderer turns the model toward this). */
    @Override
    public Vec3 getRelativeTargetVec(float delta) {
        Entity pusher = getPulling();
        if (pusher == null) return Vec3.ZERO;
        return Vec3.directionFromRotation(0.0F, Mth.rotLerp(delta, pusher.yRotO, pusher.getYRot()));
    }

    /** Players, and whoever the tag names. */
    @Override
    protected boolean canBePulledBy(Entity entity) {
        if (level().isClientSide() || entity == null) return true;
        Entity now = getPulling();
        return (now == null || !now.isAlive()) && !hasPassenger(entity)
                && (entity instanceof Player || entity.getType().is(PUSHERS));
    }

    /** Solid when parked; while pushed it is out of its pusher's way. */
    @Override
    public boolean canBeCollidedWith() {
        return isAlive() && getPulling() == null;
    }

    /** Tips the load out at the nose: onto the stockpile and into its chests, then into any container there; false when nothing went. */
    public boolean tip() {
        if (unloading) return false;
        unloading = true;
        try {
            return unload();
        } finally {
            unloading = false;
        }
    }

    @Override
    public boolean unloading() {
        return unloading;
    }

    private boolean unload() {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, getYRot());
        BlockPos nose = BlockPos.containing(position().add(ahead.scale(NOSE)).add(0, 0.4, 0));
        Direction facing = Direction.fromYRot(getYRot());
        IItemHandler into = level().getCapability(Capabilities.ItemHandler.BLOCK, nose, facing.getOpposite());
        if (into == null) into = level().getCapability(Capabilities.ItemHandler.BLOCK, nose.below(), Direction.UP);
        boolean moved = false;
        for (int i = 0; i < getContainerSize(); i++) {
            ItemStack load = getItem(i);
            if (load.isEmpty()) continue;
            ItemStack left = StockpileService.INSTANCE.putNear(level(), nose, REACH, load.copy(), false);
            if (into != null && !left.isEmpty()) left = ItemHandlerHelper.insertItemStacked(into, left, false);
            if (left.getCount() < load.getCount()) {
                setItem(i, left);
                moved = true;
            }
        }
        if (moved) playSound(SoundEvents.GRAVEL_FALL, 0.8F, 0.9F);
        return moved;
    }

    @Override
    public Item getCartItem() {
        return Wheelbarrows.ITEM.get();
    }

    /** The barrow's own wood, kept on the item. */
    @Override
    public ItemStack getPickResult() {
        return Wheelbarrows.stack(getWoodType());
    }

    @Override
    public void onDestroyed(DamageSource source, boolean byCreativePlayer) {
        if (!level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) return;
        if (!byCreativePlayer) {
            spawnAtLocation(getPickResult());
            if (!getBanner().isEmpty()) spawnAtLocation(getBanner());
        }
        onDestroyedAndDoDrops(source);
    }

    /** The hand cart's settings: pull speed, slow walk, how many hits break it. */
    @Override
    protected AstikorCartsReduxConfig.CartConfig getConfig() {
        return AstikorCartsReduxConfig.get().handCart;
    }

    @Override
    protected boolean canInteractNotOpen() {
        return false;
    }

    @Override
    protected InteractionResult onInteractNotOpen(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override
    protected AbstractContainerMenu createMenuLootUnpacked(int id, Inventory inventory, Player player) {
        return new ChestMenu(MenuType.GENERIC_9x1, id, inventory, this, 1);
    }
}
