package com.cybersicilian.exile_core.measure;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DispensibleContainerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Buckets that measure ({@link Measure}): the component, the measuring handler on every bucket kind
 * ({@link BucketKinds}), the hand-offs vessels call, and the world's rules for a part-full bucket.
 *
 * <p>Vessels: {@link #pourParts} pours whole parts of a bucket out of the container in hand and leaves the rest in it,
 * {@link #drawParts} draws parts into it, {@link #pourBucket} takes a whole bucket or nothing. Each puts what is left
 * of the container back in the hand; creative keeps the container as it was, as vanilla's cauldron does.
 *
 * <p>The world: a part-full bucket dipped in a source of its own fluid comes up full and takes the source, as an empty
 * one would (the surplus spills); aimed anywhere else it places nothing (a source is a whole bucket) and knocks.
 * It can't catch a fish or an axolotl either (vanilla's catch is a whole bucket of water with the creature in it).
 * NeoForge registers its own whole-bucket handler at low priority; this one is registered first, so it is the one used.
 */
public final class Measures {
    private Measures() {}

    public static void init(IEventBus modBus) {
        Measure.COMPONENTS.register(modBus);
        modBus.addListener(Measures::capabilities);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(MeasureGameTest.class));
        NeoForge.EVENT_BUS.addListener(Measures::onUse);
        NeoForge.EVENT_BUS.addListener(Measures::onCatch);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Measures::onBurn);
    }

    /** A part-full bucket of a fuel (lava) burns for its share, in furnaces and fires alike (FuelTable reads this). */
    private static void onBurn(FurnaceFuelBurnTimeEvent e) {
        ItemStack stack = e.getItemStack();
        if (e.getBurnTime() <= 0 || !Measure.part(stack)) return;
        e.setBurnTime((int) ((long) e.getBurnTime() * Measure.contents(stack).getAmount() / Measure.FULL));
    }

    private static void capabilities(RegisterCapabilitiesEvent e) {
        for (Item item : BucketKinds.items()) {
            BucketKinds.Kind kind = BucketKinds.slot(item).kind();
            e.registerItem(Capabilities.FluidHandler.ITEM, (stack, ctx) -> new MeasuredBucket(stack, kind), item);
        }
    }

    // --- hand-offs for vessels ------------------------------------------------------------------------------------

    /**
     * Pours whole parts of {@code fluid} (a bucket split in {@code perBucket}) out of the container in the hand, at
     * most {@code wanted}; the rest stays in it on the parts' grid. Returns the parts poured (0: nothing changed).
     */
    public static int pourParts(Player player, InteractionHand hand, Fluid fluid, int perBucket, int wanted) {
        FluidStack in = Measure.contents(player.getItemInHand(hand));
        if (in.isEmpty() || !in.getFluid().isSame(fluid)) return 0;
        int n = Math.min(wanted, Measure.parts(in.getAmount(), perBucket));
        if (n <= 0) return 0;
        return take(player, hand, in.getAmount() - Measure.rest(in.getAmount(), perBucket, n)) ? n : 0;
    }

    /** Pours a whole bucket of {@code fluid} out of the container in the hand, or nothing (a part-full one keeps). */
    public static boolean pourBucket(Player player, InteractionHand hand, Fluid fluid) {
        return Measure.holds(player.getItemInHand(hand), fluid) && take(player, hand, Measure.FULL);
    }

    /**
     * Draws whole parts of {@code fluid} into the container in the hand (an empty one, or one holding the same
     * fluid), at most {@code available}. Returns the parts drawn (0: nothing changed).
     */
    public static int drawParts(Player player, InteractionHand hand, Fluid fluid, int perBucket, int available) {
        ItemStack held = player.getItemInHand(hand);
        IFluidHandlerItem h = handler(held);
        if (h == null || available <= 0) return 0;
        FluidStack in = h.getFluidInTank(0);
        if (!in.isEmpty() && !in.getFluid().isSame(fluid)) return 0;
        int room = h.getTankCapacity(0) - in.getAmount();
        int n = Math.min(available, Measure.parts(room, perBucket));
        if (n <= 0) return 0;
        FluidStack go = new FluidStack(fluid, Math.min(room, Measure.ofParts(n, perBucket)));
        if (h.fill(go, FluidAction.SIMULATE) != go.getAmount()) return 0;
        Beats.beat(player, WorkBeat.POUR, "field");
        if (player.hasInfiniteMaterials()) return n;
        h.fill(go, FluidAction.EXECUTE);
        swap(player, hand, held, h.getContainer());
        return n;
    }

    /** Drains exactly {@code mb} from the container in the hand, or nothing, and puts the container back. */
    private static boolean take(Player player, InteractionHand hand, int mb) {
        ItemStack held = player.getItemInHand(hand);
        IFluidHandlerItem h = handler(held);
        if (h == null || mb <= 0 || h.drain(mb, FluidAction.SIMULATE).getAmount() != mb) return false;
        Beats.beat(player, WorkBeat.POUR, "field");
        if (player.hasInfiniteMaterials()) return true;
        h.drain(mb, FluidAction.EXECUTE);
        swap(player, hand, held, h.getContainer());
        return true;
    }

    @Nullable
    private static IFluidHandlerItem handler(ItemStack held) {
        return held.isEmpty() ? null : FluidUtil.getFluidHandler(held.copyWithCount(1)).orElse(null);
    }

    /** One of the held stack becomes {@code after}: in the hand when it was the only one, else into the pack. */
    private static void swap(Player player, InteractionHand hand, ItemStack held, ItemStack after) {
        if (held.getCount() <= 1) {
            player.setItemInHand(hand, after);
            return;
        }
        held.shrink(1);
        if (!player.getInventory().add(after)) player.drop(after, false);
    }

    // --- a part-full bucket in the world ----------------------------------------------------------------------------

    /** A part-full bucket used on the world: topped up from a source of its fluid, or refused. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        ItemStack held = e.getItemStack();
        if (!Measure.part(held) || !(held.getItem() instanceof DispensibleContainerItem)) return;
        Player player = e.getEntity();
        Level level = e.getLevel();
        FluidStack in = Measure.contents(held);
        BlockHitResult hit = sight(player, level);
        BlockPos at = hit.getBlockPos();
        BlockState state = level.getBlockState(at);
        FluidState there = level.getFluidState(at);
        e.setCanceled(true);
        boolean dip = hit.getType() == HitResult.Type.BLOCK && there.isSource() && !in.isEmpty()
                && there.getType().isSame(in.getFluid()) && state.getBlock() instanceof BucketPickup
                && level.mayInteract(player, at);
        if (!dip) {
            e.setCancellationResult(InteractionResult.FAIL);
            if (player instanceof ServerPlayer sp && hit.getType() == HitResult.Type.BLOCK) Cue.no(sp, at, Why.PLACE);
            return;
        }
        e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
        if (level.isClientSide()) return;
        BucketPickup pickup = (BucketPickup) state.getBlock();
        if (pickup.pickupBlock(player, level, at, state).isEmpty()) return;
        Beats.beat(player, WorkBeat.POUR, "field");
        pickup.getPickupSound(state).ifPresent(s -> level.playSound(null, at, s, player.getSoundSource(), 1f, 1f));
        if (!player.hasInfiniteMaterials()) swap(player, e.getHand(), held, Measure.brim(held));
    }

    /** What the player looks at, through air to the first block or source fluid within reach. */
    private static BlockHitResult sight(Player player, Level level) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1f).scale(player.blockInteractionRange()));
        return level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
    }

    /** A part-full bucket catches no fish: vanilla's catch hands back a whole bucket of water with the creature. */
    private static void onCatch(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Bucketable) || !Measure.part(e.getItemStack())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        if (e.getEntity() instanceof ServerPlayer sp) Cue.no(sp, e.getTarget(), Why.WRONG_TOOL);
    }
}
