package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.invoke.MethodHandle;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tree tonics (#809): the Dynamic Trees agents brewed on the cauldron map instead of the brewing stand. A tonic acts on
 * every tree whose rooty soil is near, by handing that tree the matching agent as if it had been poured on its roots
 * ({@code Species.applySubstance}), so Dynamic Trees keeps every rule of what each agent does. Dynamic Trees is reached
 * by name, so Core has no compile dependency; without it a tonic does nothing. The four Dynamic Trees 1.7 has no
 * agent for (shrink, change species, stop growth, strip; #1128) are Core's own, in {@link TreeWork}.
 */
public final class TreeTonics {
    /** Alchemy instant action -> Dynamic Trees agent ({@code DendroPotion.DendroPotionType} index). */
    public static final Map<String, Integer> AGENTS = Map.of(
            "tree_deplete", 1, "tree_mega", 2, "tree_burgeon", 3, "tree_harvest", 4);
    /** The most trees one tonic reaches. */
    static final int MAX_TREES = 8;

    private static final String DT = "com.dtteam.dynamictrees.";
    private static final MethodHandle IS_ROOTY = ByName.method(DT + "tree.TreeHelper", "isRooty", true, boolean.class, BlockState.class);
    private static final MethodHandle SPECIES_AT = ByName.method(DT + "tree.TreeHelper", "getExactSpecies", true,
            DT + "tree.species.Species", Level.class, BlockPos.class);
    private static final MethodHandle INDEX_TAG = ByName.method(DT + "item.DendroPotion", "applyIndexTag", true, ItemStack.class,
            ItemStack.class, int.class);
    private static final MethodHandle APPLY = ByName.method(DT + "tree.species.Species", "applySubstance", false, boolean.class,
            Level.class, BlockPos.class, BlockPos.class, Player.class, InteractionHand.class, ItemStack.class);

    private TreeTonics() {}

    /** Whether {@code action} is a tree tonic. */
    public static boolean is(String action) { return AGENTS.containsKey(action) || TreeWork.ACTIONS.contains(action); }

    /** Drunk: pours tonic {@code action} on the trees rooted within {@code radius} of the drinker; how many took it. */
    public static int around(ServerLevel level, BlockPos at, int radius, String action, Player by) {
        return pour(level, at.offset(-radius, -radius, -radius), at.offset(radius, radius, radius), action, by);
    }

    /** Thrown: the splash at {@code at} runs down the trunk, so roots up to 12 blocks below the hit take it. */
    public static int splash(ServerLevel level, BlockPos at, int radius, String action, Player by) {
        return pour(level, at.offset(-radius, -12, -radius), at.offset(radius, 2, radius), action, by);
    }

    /** Pours tonic {@code action} on the trees rooted in the box {@code from} to {@code to}; how many took it. */
    static int pour(ServerLevel level, BlockPos from, BlockPos to, String action, Player by) {
        Integer agent = AGENTS.get(action);
        boolean own = TreeWork.ACTIONS.contains(action);
        Item potion = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ExileCompat.DYNAMIC_TREES, "dendro_potion"));
        if ((agent == null && !own) || potion == Items.AIR || IS_ROOTY == null || SPECIES_AT == null || INDEX_TAG == null || APPLY == null) return 0;
        int took = 0;
        try {
            for (BlockPos p : BlockPos.betweenClosed(from, to)) {
                if (!(boolean) IS_ROOTY.invoke(level.getBlockState(p))) continue;
                BlockPos root = p.immutable();
                if (own) {
                    if (TreeWork.work(level, root, action, by) && ++took >= MAX_TREES) break;
                    continue;
                }
                Object species = SPECIES_AT.invoke((Level) level, root);
                if (species == null) continue;
                ItemStack dose = (ItemStack) INDEX_TAG.invoke(new ItemStack(potion), (int) agent);
                if ((boolean) APPLY.invoke(species, (Level) level, root, root.above(), by, InteractionHand.MAIN_HAND, dose)
                        && ++took >= MAX_TREES) break;
            }
        } catch (Throwable t) {
            ExileCore.LOGGER.warn("A tree tonic failed: {}", t.toString());
        }
        return took;
    }
}
