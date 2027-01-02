package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile.rules.FishingRules;
import com.cybersicilian.exile_core.compat.cif.TrapWater;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Night Lines (#1152): a baited rod set in a rod holder on the bank fishes on its own overnight.
 * Once a night, in the last hour before sunrise ({@link FishingRules#nightLineHour}, so night fish still bite), the
 * line rolls one catch from Tide's tables for the water in front of the holder, as its setter would catch it there
 * with their luck. Each catch uses bait, wears the rod and debits the water's shared stock.
 * The setter must be on the server. Night Lines marks a successful haul for a nearby setter.
 *
 * <p>The roll is Tide's (fork change 10): Tide hands Core its roller over InterModComms ({@code Fishing.sendFishingHooks}).
 * Without Tide a line catches nothing. A line is a machine: it trains no one.
 */
public final class NightLines {
    public static final String NODE = "fishing.night_lines";
    /** Rods other than vanilla-style ones that cast Tide's hook (the Tinkers rod, Tide fork change 5). */
    public static final TagKey<Item> RODS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("tide", "casts_tide_hook"));
    private static Function<LootParams, List<ItemStack>> roller = p -> List.of();

    private static BiFunction<LootParams, Consumer<ItemStack>, List<ItemStack>> lineRoller = (p, returns) -> roll(p);

    private NightLines() {}

    /** A holder receives spent bait containers locally, even when its setter is far away. */
    public static Consumer<BiFunction<LootParams, Consumer<ItemStack>, List<ItemStack>>> lineSink() {
        return r -> lineRoller = r;
    }

    /** What Core sends Tide: a sink that keeps Tide's roller. */
    public static Consumer<Function<LootParams, List<ItemStack>>> sink() {
        return r -> roller = r;
    }

    /**
     * One roll of Tide's tables with {@code params} (fishing context: origin, tool, optional angler), or nothing
     * without Tide. Other unattended traps share it (the fish weir, #2354); they take from {@link TrapWater} themselves.
     */
    public static List<ItemStack> roll(LootParams params) {
        return roller.apply(params);
    }

    /** Whether {@code stack} is a rod a holder takes. */
    public static boolean isRod(ItemStack stack) {
        return stack.getItem() instanceof FishingRodItem || stack.is(RODS);
    }

    /** The water a holder facing {@code facing} at {@code pos} fishes: in front of it, level or one down. */
    public static @Nullable BlockPos water(ServerLevel level, BlockPos pos, Direction facing) {
        BlockPos front = pos.relative(facing);
        for (BlockPos p : new BlockPos[] {front, front.below()}) if (level.getFluidState(p).is(FluidTags.WATER)) return p;
        return null;
    }

    /**
     * One night's catch for {@code setter}'s line at {@code water} with {@code rod}: empty with the
     * trap stock out, or when nothing bites. On a catch the stock gives one fish and the rod wears by one.
     */
    public static List<ItemStack> haul(ServerLevel level, BlockPos water, ServerPlayer setter, ItemStack rod) {
        if (!isRod(rod) || !level.getFluidState(water).is(FluidTags.WATER) || TrapWater.stock(level, water) <= 0)
            return List.of();
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(water))
                .withParameter(LootContextParams.TOOL, rod)
                .withParameter(LootContextParams.THIS_ENTITY, setter)
                .create(LootContextParamSets.FISHING);
        List<ItemStack> returned = new ArrayList<>();
        List<ItemStack> caught = lineRoller.apply(params, returned::add);
        if (caught.isEmpty()) return caught;
        TrapWater.take(level, water);
        rod.hurtAndBreak(1, level, setter, item -> {});
        if (setter.level() == level && water.closerToCenterThan(setter.position(), 32) && ExileSkills.has(setter, NODE))
            com.cybersicilian.exile_core.cue.Cue.mark(setter, water.above());
        if (returned.isEmpty()) return caught;
        List<ItemStack> haul = new ArrayList<>(caught);
        haul.addAll(returned);
        return haul;
    }
}
