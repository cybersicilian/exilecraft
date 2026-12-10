package com.cybersicilian.exile_core.vitals;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Hearts fitted at the pod (#1176; docs/progression/terraria/player-power.md, thin spot 8 and call 4 (b), kept by
 * Ian on 2026-11-30): the pod rebuilds a sleeper from a pattern each time they die, and a Heart Container fitted there
 * makes the next pattern stronger. An item in {@link #FITTED_AT_POD} (Paraglider's Heart Container) is never used from
 * the hand: using it anywhere is refused with the wrong-place mark, and a cryopod (Exile Frontier's {@code
 * CryopodBlock}) fits it through {@link #fit} and shows the count on its panel. The same item and the same cap; only
 * where it is used changes. The Goddess Statue's bargain hands the item over instead of fitting it on the spot
 * ({@code datapacks/exile-progression/data/paraglider/recipe/goddess_statue/heart_container.json}).
 * <p>
 * The vessel mod's compat says how to fit one ({@link #init}, from {@code compat/movement/ParagliderVessels}); without
 * it nothing is refused and nothing fits.
 */
public final class PodFitting {
    /** Items fitted at a pod, never used from the hand. */
    public static final TagKey<Item> FITTED_AT_POD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "fitted_at_pod"));

    /** The vessel mod's side: fitting one item into the player's pattern, and how many are fitted. */
    public interface Fitter {
        /** Fits one of {@code stack} into the player's pattern (not taking it from the stack); true when it took. */
        boolean fit(ServerPlayer player, ItemStack stack);

        /** Heart Containers fitted now. */
        int fitted(Player player);
    }

    private static volatile Fitter fitter = null;

    private PodFitting() {}

    /** Set once at setup by the vessel mod's compat; also starts refusing the items' use from the hand. */
    public static void init(Fitter f) {
        boolean first = fitter == null;
        fitter = f;
        if (first) NeoForge.EVENT_BUS.addListener(PodFitting::refuse);
    }

    /** Whether the stack is fitted at a pod, and a vessel mod is there to fit it. */
    public static boolean fits(ItemStack stack) { return fitter != null && stack.is(FITTED_AT_POD); }

    /**
     * Called by a pod used with the stack: fits one, takes it from the stack (not in creative) and plays the fitting.
     * False, with the full mark, when the pattern takes no more (the vessel mod's cap).
     */
    public static boolean fit(ServerPlayer player, ItemStack stack) {
        Fitter f = fitter;
        if (f == null || !stack.is(FITTED_AT_POD)) return false;
        if (!f.fit(player, stack)) {
            Cue.no(player, Why.FULL);
            return false;
        }
        if (!player.getAbilities().instabuild) stack.shrink(1);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.6f, 1.4f);
        return true;
    }

    /** Heart Containers fitted into the player's pattern; 0 without a vessel mod. */
    public static int fitted(Player player) {
        Fitter f = fitter;
        return f == null || player == null ? 0 : Math.max(0, f.fitted(player));
    }

    /** Used from the hand anywhere: refused, with the wrong-place mark (it is fitted at a pod). */
    private static void refuse(PlayerInteractEvent.RightClickItem e) {
        if (!e.getItemStack().is(FITTED_AT_POD)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        if (e.getEntity() instanceof ServerPlayer sp) Cue.no(sp, Why.PLACE);
    }
}
