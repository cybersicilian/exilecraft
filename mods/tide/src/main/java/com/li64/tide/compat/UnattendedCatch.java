package com.li64.tide.compat;

import com.li64.tide.Tide;
import com.li64.tide.compat.seasons.SeasonsCompat;
import com.li64.tide.data.fishing.CatchResult;
import com.li64.tide.data.fishing.FishingContext;
import com.li64.tide.data.fishing.mediums.FishingMedium;
import com.li64.tide.data.item.TideItemData;
import com.li64.tide.data.rods.BaitContents;
import com.li64.tide.util.BaitUtils;
import com.li64.tide.util.TideUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Exilecraft fork (FORK.md, change 10): one fish for a line left out with no one at the rod, such as a rod set in
 * another mod's holder overnight. The caller gives a {@link LootParams} (Minecraft's own bundle, so no Tide type
 * crosses): the level, {@code ORIGIN} in the water, the baited rod as {@code TOOL} and the angler as
 * {@code THIS_ENTITY}. The fish is picked from Tide's fish tables for that spot and hour, through the angler's catch
 * gates ({@link CatchGates#asAngler}), and the rod's bait is used as a catch uses it. No bait, no water a medium knows,
 * or no fish that may bite: nothing, and the bait is kept.
 *
 * <p>With no {@code TOOL} at all the roll is a trap's (change 14): a weir or basket that fishes with no rod and no
 * bait. It picks from the same tables through the same angler's gates, with no bait luck and no bait to use.
 *
 * <p>Another mod asks for it over InterModComms: {@code "catch_roller"} with a
 * {@code Consumer<Function<LootParams, List<ItemStack>>>}, which Tide hands {@link #roll}.
 */
public final class UnattendedCatch {
    private UnattendedCatch() {}

    public static List<ItemStack> roll(LootParams params) {
        ServerLevel level = params.getLevel();
        Vec3 at = params.getParameter(LootContextParams.ORIGIN);
        ItemStack rod = params.getOptionalParameter(LootContextParams.TOOL);
        Entity entity = params.getOptionalParameter(LootContextParams.THIS_ENTITY);
        Player angler = entity instanceof Player p ? p : null;
        boolean trap = rod == null;   // change 14: a trap fishes with no rod and no bait
        if (!trap && !BaitUtils.hasBait(rod)) return List.of();
        BlockPos pos = BlockPos.containing(at);
        FishingMedium medium = FishingMedium.MEDIUMS.stream().filter(m -> m.isAt(pos, level)).findFirst().orElse(null);
        if (medium == null) return List.of();
        Holder<Biome> biome = level.getBiome(pos);
        int luck = (int) params.getLuck() + BaitUtils.getCombinedLuck(rod) + (angler == null ? 0 : CatchGates.luckBonus(angler));
        FishingContext context = new FishingContext(level, null, rod, level.getRandom(), at, pos, luck,
                medium.id().getPath(), biome, TideUtils.findClosestNonWaterBiome(level, pos, 12, 2).orElse(biome),
                level.dimension(), TideUtils.getTemperatureAt(pos, level), level.getMoonPhase(), SeasonsCompat.getSeason(level, pos));
        CatchResult result = CatchGates.asAngler(angler, () -> Tide.FISHING_MANAGER.getFishSelector().getResult(context));
        if (result.isEmpty()) return List.of();
        if (trap) return result.items();
        BaitContents.Mutable bait = new BaitContents.Mutable(TideItemData.BAIT_CONTENTS.getOrDefault(rod, new BaitContents()));
        bait.shrinkEaten(angler, level.getRandom());   // change 22: a bait the fish left stays on
        TideItemData.BAIT_CONTENTS.set(rod, bait.toImmutable());
        return result.items();
    }
}
