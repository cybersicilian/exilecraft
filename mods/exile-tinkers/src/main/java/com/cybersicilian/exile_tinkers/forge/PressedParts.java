package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Temper;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.compat.PressWork;
import com.cybersicilian.exile_core.recipes.Patterns;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.gunsmith.GunForms;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * The press line (#303; Materials tab, Smithing: "Automate, Act 1 to 7: Create presses blanks at a fixed quality from
 * Act 1. Patterns forged by hand once."). A Create mechanical press, on the ground or over a belt or depot, presses a
 * hot blank (a piece with {@link Work} on it: a smeltery cast, {@link CastBlank}, or a piece lifted part-way off the
 * anvil) into its part at {@link ForgeQuality#PLAIN}, once the press's owner has forged that part in that metal by hand
 * ({@link #learn}, from the anvil's finish). The ingots the part does not use come back plain, as off the anvil.
 *
 * <p>A hot blank rides only a steel-mesh or sealed belt (Act 4, #2617); before that the line runs over a depot.
 *
 * <p>Refused, the blank stays as it is (Create never presses it into sheets): too cold to work (metals that take cold
 * work press cold), too few ingots, or a pattern its owner has not forged; the owner, if near, sees the mark and the
 * first time a hint says why ({@link #UNKNOWN_HINT}).
 *
 * <p>A pressed steel part comes off soft and hot, like a forged one. Dropped hot into a bath with nobody's hand on it
 * (a belt's end over the quench, {@link HotMetal}) it quenches as a novice would ({@link #quench}): bronze at best, no
 * crack; forge oil lifts it to {@link ForgeQuality#FINE}, the line's ceiling. Masterwork by machine (Act 7) is not
 * here yet.
 */
public final class PressedParts {
    /** The hint a refused press gives its owner, the first time. */
    public static final String UNKNOWN_HINT = "exile_tinkers:press_pattern_unknown";
    /** The press line's grade, and its best after a forge-oil quench. */
    static final ForgeQuality GRADE = ForgeQuality.PLAIN, CEILING = ForgeQuality.FINE;

    private PressedParts() {
    }

    /** Hooks the press line into Exile Core's {@link PressWork}. */
    static void register() {
        PressWork.register(PressedParts::press);
        com.cybersicilian.exile_core.stock.Machining.reserve(stack -> stack.has(Forge.WORK.get()));
        com.cybersicilian.exile_core.compat.MachineRuns.partMaker(PressedParts::machinePart);
    }

    /** The pattern a hand forging of {@code part} in {@code metal} teaches: {@code exile_tinkers:forge/<part>/<metal>}. */
    public static ResourceLocation pattern(ForgeTable.Part part, ForgeTable.Metal metal) {
        return ExileTinkers.id("forge/" + part.id().getNamespace() + "/" + part.id().getPath() + "/"
                + metal.id().getNamespace() + "/" + metal.id().getPath());
    }

    /** {@code smith} finished {@code part} in {@code metal} on the anvil: a press of theirs may make it from now on. */
    static void learn(ServerPlayer smith, ForgeTable.Part part, ForgeTable.Metal metal) {
        if (GunBuild.metalPart(part.result()) || smith instanceof FakePlayer || smith.getServer() == null) {
            return;
        }
        Patterns.learn(smith.getServer(), Characters.id(smith), pattern(part, metal));
    }

    /** One marked blank and exactly its remaining metal, one unit per occupied crafter.
     * The normal press checks heat, learned pattern, treatment and profile before grading. */
    @Nullable
    static ItemStack machinePart(ServerLevel level, BlockPos at, UUID owner, net.minecraft.world.item.crafting.CraftingInput grid) {
        ItemStack blank = ItemStack.EMPTY;
        int units = 0;
        for (ItemStack stack : grid.items()) {
            if (stack.isEmpty()) continue;
            if (stack.getCount() != 1 || stack.hasCraftingRemainingItem()) return null;
            units++;
            if (stack.has(Forge.WORK.get())) {
                if (!blank.isEmpty() && (!stack.is(blank.getItem()) ||
                        !stack.get(Forge.WORK.get()).equals(blank.get(Forge.WORK.get())))) return null;
                blank = stack;
            }
        }
        if (blank.isEmpty()) return null;
        var part = ForgeTable.part(blank.get(Forge.WORK.get()).part()).orElse(null);
        var metal = ForgeTable.metalFor(blank).orElse(null);
        if (part == null || metal == null || units != part.ingots()) return null;
        for (ItemStack stack : grid.items()) {
            if (stack.isEmpty() || stack == blank) continue;
            if (!stack.is(metal.tag()) || stack.has(Forge.FORGED.get())
                    || !metal.coldWork() && Heat.of(stack, level.getGameTime()) < metal.workTemp()) return null;
        }
        var result = press(level, at, owner, blank.copyWithCount(units), false);
        if (result == null || !result.pressed() || result.made().size() != 1) return null;
        ItemStack made = result.made().getFirst();
        Forged forged = made.get(Forge.FORGED.get());
        if (forged == null) return null;
        made.set(Forge.FORGED.get(), forged.withQuality(ForgeQuality.FINE));
        return made;
    }

    /** {@link PressWork.Handler}: claims every stack with {@link Work} on it. */
    @Nullable
    static PressWork.Outcome press(ServerLevel level, BlockPos at, @Nullable UUID owner, ItemStack in, boolean simulate) {
        Work work = in.get(Forge.WORK.get());
        if (work == null) {
            return null;
        }
        Optional<ForgeTable.Metal> metal = ForgeTable.metalFor(in);
        Optional<ForgeTable.Part> part = ForgeTable.part(work.part());
        if (metal.isEmpty() || part.isEmpty() || in.getCount() < part.get().ingots()) {
            return PressWork.Outcome.REFUSED;
        }
        ForgeTable.Metal m = metal.get();
        ForgeTable.Part p = part.get();
        if (GunBuild.metalPart(p.result())) return PressWork.Outcome.REFUSED;
        if (!p.makes(m) || !work.material().equals(m.material())
                || !BuiltInRegistries.ITEM.getKey(p.result()).equals(work.result())) return PressWork.Outcome.REFUSED;
        if (!m.coldWork() && Heat.of(in, level.getGameTime()) < m.workTemp()) {
            return PressWork.Outcome.REFUSED;
        }
        if (!Patterns.machineKnows(level, at, owner, pattern(p, m), UNKNOWN_HINT)) {
            return PressWork.Outcome.REFUSED;
        }
        if (simulate) {
            return PressWork.Outcome.pressed(List.of());
        }
        ItemStack made = TinkersParts.part(p.result(), m.material());
        if (made.isEmpty()) {
            return PressWork.Outcome.REFUSED;
        }
        Optional<Temper> temper = m.treatment() == ForgeTable.Treatment.QUENCH ? Optional.of(Temper.SOFT)
                : Optional.empty();
        // a die pressed from a shaped part presses that shape (#2912)
        made.set(Forge.FORGED.get(), new Forged(GRADE, temper, "", m.id(), Craft.PRESSED, Optional.empty())
                .withProfile(p.profile()));
        GunForms.stamp(made, "forging", p.id());
        Heat heat = in.get(Forge.HEAT.get());
        if (heat != null) {
            made.set(Forge.HEAT.get(), heat);
        }
        List<ItemStack> out = new ArrayList<>(2);
        out.add(made);
        ItemStack rest = CastBlank.rest(in, in.getCount() - p.ingots());
        if (!rest.isEmpty()) {
            out.add(rest);
        }
        return PressWork.Outcome.pressed(out);
    }

    /**
     * A pressed part quenched with nobody's hand on it, in {@code bath}: a steel takes the press’s fixed temper (bronze when it
     * hardens at all, so never straw and never cracked), soft in a bath its metal does not harden in; a bath's quality
     * bonus (forge oil) lifts a hardened part up to {@link #CEILING}. The heat is taken off by the caller.
     */
    static void quench(ItemStack part, ForgeTable.Metal metal, ForgeTable.Quench bath, double temp) {
        Forged forged = part.get(Forge.FORGED.get());
        if (forged == null || forged.craft() != Craft.PRESSED || forged.temper().isEmpty()) {
            return;
        }
        if (!metal.quenchIn().contains(bath.id())) {
            part.set(Forge.FORGED.get(), forged.withTemper(Temper.SOFT));
            return;
        }
        Temper temper = Temper.at(temp, metal.workTemp()) == Temper.SOFT ? Temper.SOFT : Temper.BRONZE;
        ForgeQuality quality = forged.quality();
        if (temper != Temper.SOFT && bath.qualityBonus() > 0) {
            int up = Math.min(CEILING.ordinal(), quality.ordinal() + bath.qualityBonus());
            quality = ForgeQuality.values()[Math.max(quality.ordinal(), up)];
        }
        part.set(Forge.FORGED.get(), forged.withTemper(temper).withQuality(quality));
    }
}
