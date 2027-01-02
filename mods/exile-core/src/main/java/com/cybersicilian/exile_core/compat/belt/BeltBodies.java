package com.cybersicilian.exile_core.compat.belt;

import com.cybersicilian.exile.rules.belt.BeltBody;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.heat.ItemHeat;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Belt bodies on Create's belts (#2392, docs/plans/belt-power.md): kelp (Act 0, Create's belt as it is), brass-laced
 * (Act 2), steel mesh (Act 4) and sealed (Act 7), each fitted in place: a wrench in the main hand and the body's
 * lacing in the off hand ({@code #exile_core:belt_lacing/<body>}), used on any segment, re-lace the whole belt for one
 * lacing a segment. Funnels, tunnels and arms stay. The body's rules ({@link BeltBody}) hold through
 * {@code mixin/compat/create/BeltBodyMixin} and {@code BeltSegmentInsertMixin}: the speed cap, and one item a slot on
 * kelp and brass-laced; metal hot from the forge ({@link ItemHeat}) rides only steel mesh and sealed (#2617), so kelp
 * and brass-laced turn it away whole ({@link #refuses}); a sealed belt is a wall to the room scanner ({@link LevelBlockGrid#installSeal}), so a clean
 * or sealed room stays whole where it passes. Loaded only with Create ({@code CreateCompat}).
 */
public final class BeltBodies {
    private BeltBodies() {}

    public static void init(IEventBus game) {
        game.addListener(BeltBodies::onUse);
        LevelBlockGrid.installSeal((level, pos) -> level.getBlockEntity(pos) instanceof BeltBodyHolder h && h.exile$body().sealed());
        LevelBlockGrid.installOpening((level, pos) -> level.getBlockEntity(pos) instanceof BeltBodyHolder h
                && !h.exile$body().sealed() && !level.getBlockState(pos).isCollisionShapeFullBlock(level, pos));
    }

    /** The lacing a body is fitted with. */
    public static TagKey<Item> lacing(BeltBody body) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "belt_lacing/" + body.id()));
    }

    /** The body {@code stack} laces, if any. */
    public static Optional<BeltBody> lacedBy(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        for (BeltBody b : BeltBody.values()) if (stack.is(lacing(b))) return Optional.of(b);
        return Optional.empty();
    }

    /** A segment's body; Create's belt as it comes is kelp. */
    public static BeltBody of(BlockEntity be) {
        return be instanceof BeltBodyHolder h ? h.exile$body() : BeltBody.KELP;
    }

    /** Whether the belt segment {@code be} turns {@code stack} away whole: hot metal on a body that cannot carry it. */
    public static boolean refuses(BlockEntity be, ItemStack stack) {
        return !of(be).carriesHot() && be.getLevel() != null && ItemHeat.hot(stack, be.getLevel().getGameTime());
    }

    /**
     * A shaft's RPM as the belt runs it: no faster than its body's cap, the sign kept (#2617 item 5). The scrolling
     * texture reads this; riders and items already go by the capped movement speed.
     */
    public static float cappedRpm(BlockEntity be, float rpm) {
        return Math.copySign(Math.min(Math.abs(rpm), of(be).capRpm()), rpm);
    }

    /** Fits {@code body} to every segment of the belt {@code any} is part of; returns the segments fitted. */
    public static int fit(BeltBlockEntity any, BeltBody body) {
        BeltBlockEntity controller = any.getControllerBE();
        if (controller == null) return 0;
        int fitted = 0;
        for (int i = 0; i < controller.beltLength; i++) {
            BeltBlockEntity seg = BeltHelper.getBeltAtSegment(controller, i);
            if (!(seg instanceof BeltBodyHolder h)) continue;
            h.exile$setBody(body);
            seg.setChanged();
            seg.sendData();
            fitted++;
        }
        return fitted;
    }

    /** A wrench on a belt with lacing in the off hand re-laces it. */
    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (!(e.getLevel() instanceof ServerLevel level) || !e.getItemStack().is(Tags.Items.TOOLS_WRENCH)) return;
        ItemStack lace = p.getOffhandItem();
        Optional<BeltBody> body = lacedBy(lace);
        if (body.isEmpty()) return;
        BeltBlockEntity seg = BeltHelper.getSegmentBE(level, e.getPos());
        BeltBlockEntity controller = seg == null ? null : seg.getControllerBE();
        if (controller == null) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (of(seg) == body.get()) {
            Cue.no(p, e.getPos(), Why.DONE);
            return;
        }
        int need = Math.max(1, controller.beltLength);
        if (!p.getAbilities().instabuild && lace.getCount() < need) {
            Cue.no(p, e.getPos(), Why.MISSING, lace.copyWithCount(need));
            return;
        }
        if (fit(seg, body.get()) == 0) return;
        if (!p.getAbilities().instabuild) lace.shrink(need);
        level.playSound(null, e.getPos(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.BLOCKS, 0.8f, 1.1f);
        p.swing(InteractionHand.MAIN_HAND, true);
    }
}
