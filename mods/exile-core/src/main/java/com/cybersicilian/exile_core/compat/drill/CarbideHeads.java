package com.cybersicilian.exile_core.compat.drill;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.simibubi.create.content.kinetics.drill.DrillBlockEntity;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The carbide drill head (#3295, Act 9; Ian 2026-12-11 left the pick to the agents): cemented carbide's verb is the
 * bite. Create's mechanical drill is the pack's one drill (rule 1), so the head is fitted to it in place, as the belt
 * bodies are fitted to a belt: a wrench in the main hand and the head in the off hand, used on the drill. A fitted
 * drill breaks the blocks of {@link #CARBIDE_ONLY} ({@code #exile_core:drill/carbide}: obsidian and the Moon's deep
 * rock), which a plain drill turns on without biting, standing or carried on a contraption
 * ({@code mixin/compat/create/DrillCarbideHeadMixin}, {@code DrillContraptionCarbideMixin}).
 *
 * <p>The head comes back when the drill is taken up: a sneaking wrench (Create's dismantle) or a broken drill drops it.
 * Loaded only with Create ({@code CreateCompat}).
 */
public final class CarbideHeads {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredItem<Item> HEAD = ITEMS.registerSimpleItem("carbide_drill_head");
    /** Blocks only a drill with a carbide head bites. */
    public static final TagKey<Block> CARBIDE_ONLY =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "drill/carbide"));
    /** The key a fitted drill saves with its own data; a contraption carries it in the drill's block entity data. */
    public static final String KEY = "ExileCarbideHead";

    private CarbideHeads() {}

    public static void init(IEventBus modBus, IEventBus game) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.MACHINERY) e.accept(HEAD);
        });
        game.addListener(CarbideHeads::onUse);
        game.addListener(CarbideHeads::onBreak);
    }

    /** Whether the drill at {@code be} carries a carbide head. */
    public static boolean fitted(BlockEntity be) {
        return be instanceof CarbideHeadHolder h && h.exile$carbideHead();
    }

    /** Whether a drill, with a carbide head or without, bites {@code state}. */
    public static boolean bites(boolean fitted, BlockState state) {
        return fitted || !state.is(CARBIDE_ONLY);
    }

    /** Fits or takes off the head of the drill {@code be}; false when it is no drill or already so. */
    public static boolean fit(BlockEntity be, boolean fitted) {
        if (!(be instanceof DrillBlockEntity drill) || !(be instanceof CarbideHeadHolder h) || h.exile$carbideHead() == fitted) return false;
        h.exile$setCarbideHead(fitted);
        drill.setChanged();
        drill.sendData();
        return true;
    }

    /** A wrench on a drill with the head in the off hand fits it; a sneaking wrench hands a fitted head back first. */
    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (!(e.getLevel() instanceof ServerLevel level) || !e.getItemStack().is(Tags.Items.TOOLS_WRENCH)) return;
        BlockEntity be = level.getBlockEntity(e.getPos());
        if (!(be instanceof DrillBlockEntity)) return;
        if (p.isShiftKeyDown()) {
            // Create's wrench dismantles the drill next: the head comes off into the world before the drill does
            if (fit(be, false)) Block.popResource(level, e.getPos(), new ItemStack(HEAD.get()));
            return;
        }
        ItemStack head = p.getOffhandItem();
        if (!head.is(HEAD.get())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!fit(be, true)) {
            Cue.no(p, e.getPos(), Why.DONE);
            return;
        }
        Beats.beat(p, WorkBeat.CLAMP, "mechanical");
        if (!p.getAbilities().instabuild) head.shrink(1);
        level.playSound(null, e.getPos(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.BLOCKS, 0.8f, 1.3f);
        p.swing(InteractionHand.MAIN_HAND, true);
    }

    /** A fitted drill broken by hand drops its head beside its own drop. */
    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (fit(level.getBlockEntity(e.getPos()), false)) Block.popResource(level, e.getPos(), new ItemStack(HEAD.get()));
    }
}
