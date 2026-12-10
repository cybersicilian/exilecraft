package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.assembly.ToolGrade;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Temper;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.TinkersModifiers;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Carries hand work onto the tool. A tool's grade comes from its parts (forged, whittled or carved parts carry a
 * {@link Forged} stamp; any other part counts as Plain) and, for a tool put together by hand on the bench
 * ({@code assembly/}), from its fit: {@link ToolGrade}. The grade becomes a modifier
 * ({@code exile_tinkers:quality_<grade>}; Plain adds none; a Masterwork also gets a socket), the first forged steel
 * part's temper another ({@code exile_tinkers:temper_<colour>}), and a loose or askew fit a third that only shows on
 * the tool ({@code exile_tinkers:fit_loose}, {@code fit_askew}). The modifiers are data
 * ({@code tinkering/modifiers/}): stat multipliers, and extra modifier slots for the better grades, which is how
 * quality reaches the Apotheosis bridge's slots. Each also draws on the tool ({@code tinkering/modifiers.json} in the
 * assets), so the grade can be seen.
 *
 * <p>Gear the Tinker Station still builds (armor, arrows) takes its parts' grade when any part was made by hand: the
 * station fires {@code ItemCraftedEvent} with its own inventory before it uses up the parts, so they are there to read.
 */
public final class ForgedTools {
    public static final ModifierId FIT_LOOSE = new ModifierId(ExileTinkers.id("fit_loose"));
    public static final ModifierId FIT_ASKEW = new ModifierId(ExileTinkers.id("fit_askew"));

    private ForgedTools() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack result = event.getCrafting();
        if (!(result.getItem() instanceof IModifiable) || !ToolStack.isInitialized(result)) {
            return;
        }
        Container inventory = event.getInventory();
        List<ItemStack> parts = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            parts.add(inventory.getItem(i));
        }
        if (parts.stream().noneMatch(p -> !p.isEmpty() && p.has(Forge.FORGED.get()))) {
            return;   // nothing made by hand: the station's tool is as Tinkers made it
        }
        ToolStack tool = ToolStack.from(result);
        if (apply(tool, parts, Optional.empty())) {
            tool.rebuildStats();
            tool.updateStack(result);
        }
    }

    /** The grade of each part laid in: its stamp's, or Plain. Empty stacks are skipped. */
    public static List<ForgeQuality> grades(List<ItemStack> parts) {
        List<ForgeQuality> out = new ArrayList<>();
        for (ItemStack part : parts) {
            if (!part.isEmpty()) {
                Forged forged = part.get(Forge.FORGED.get());
                out.add(forged == null ? ForgeQuality.PLAIN : forged.quality());
            }
        }
        return out;
    }

    /** The grade a tool takes from these parts and, when it was fitted by hand, this fit. */
    public static ForgeQuality grade(List<ItemStack> parts, Optional<ForgeQuality> fit) {
        List<ForgeQuality> grades = grades(parts);
        return fit.map(f -> ToolGrade.of(grades, f)).orElseGet(() -> ToolGrade.ofParts(grades));
    }

    /** Adds the modifiers the parts and fit call for to a freshly built tool; true when it changed. */
    public static boolean apply(ToolStack tool, List<ItemStack> parts, Optional<ForgeQuality> fit) {
        ForgeQuality quality = grade(parts, fit);
        Optional<Temper> temper = Optional.empty();
        for (ItemStack part : parts) {
            Forged forged = part.isEmpty() ? null : part.get(Forge.FORGED.get());
            if (forged != null && temper.isEmpty()) {
                temper = forged.temper();
            }
        }
        boolean changed = false;
        if (quality != ForgeQuality.PLAIN) {
            changed |= add(tool, qualityModifier(quality));
            if (quality == ForgeQuality.MASTERWORK) {
                changed |= add(tool, TinkersModifiers.SOCKET);
            }
        }
        if (temper.isPresent()) {
            changed |= add(tool, temperModifier(temper.get()));
        }
        Optional<ModifierId> look = fit.flatMap(ForgedTools::fitModifier);
        if (look.isPresent()) {
            changed |= add(tool, look.get());
        }
        return changed;
    }

    /** The look a fit leaves: none for a Superior or better fit, loose down to Plain, askew for Rough. */
    public static Optional<ModifierId> fitModifier(ForgeQuality fit) {
        if (fit.atLeast(ForgeQuality.SUPERIOR)) {
            return Optional.empty();
        }
        return Optional.of(fit == ForgeQuality.ROUGH ? FIT_ASKEW : FIT_LOOSE);
    }

    public static ModifierId qualityModifier(ForgeQuality quality) {
        return new ModifierId(ExileTinkers.id("quality_" + quality.id()));
    }

    public static ModifierId temperModifier(Temper temper) {
        return new ModifierId(ExileTinkers.id("temper_" + temper.id()));
    }

    private static boolean add(ToolStack tool, ModifierId id) {
        if (tool.getUpgrades().getLevel(id) > 0) {
            return false;
        }
        tool.addModifier(id, 1);
        return true;
    }
}
