package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.assembly.ToolGrade;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Profile;
import com.cybersicilian.exile.rules.forging.Temper;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.TinkersModifiers;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Carries hand work onto the tool. A tool's grade comes from its parts (forged, whittled or carved parts carry a
 * {@link Forged} stamp; any other part counts as Plain) and, for a tool put together by hand on the bench
 * ({@code assembly/}), from its fit: {@link ToolGrade}. The grade becomes a modifier
 * ({@code exile_tinkers:quality_<grade>}; Plain adds none; a Masterwork also gets a socket), the first forged steel
 * part's temper another ({@code exile_tinkers:temper_<colour>}), and a loose or askew fit a third that only shows on
 * the tool ({@code exile_tinkers:fit_loose}, {@code fit_askew}), and the first folded part's trait a fourth
 * ({@code exile_tinkers:fold_<id>}, {@link Folds}), and the first shaped part's profile a fifth, the tool's lean
 * ({@code exile_tinkers:profile_<id>}, {@link Profile}, #2912). The modifiers are data
 * ({@code tinkering/modifiers/}): stat multipliers, and extra modifier slots for the better grades, which is how
 * quality reaches the Apotheosis bridge's slots. Each also draws on the tool ({@code tinkering/modifiers.json} in the
 * assets), so the grade can be seen.
 *
 * <p>Gear the Tinker Station still builds (armor, arrows) takes its parts' grade when any part was made by hand: the
 * station fires {@code ItemCraftedEvent} with its own inventory before it uses up the parts, so they are there to read.
 * A part swapped onto a built tool there re-grades it by the new part ({@link PartGrades}).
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
        if (PartGrades.onSwap(inventory, result)) {
            return;   // a part swapped on a built tool: re-graded by the new part
        }
        // Building: the station's inputs (after its tool slot) hold the parts in the tool's part order.
        int count = ToolPartsHook.parts(((IModifiable) result.getItem()).getToolDefinition()).size();
        List<ItemStack> parts = new ArrayList<>();
        for (int i = 1; i <= count && i < inventory.getContainerSize(); i++) {
            parts.add(inventory.getItem(i));
        }
        if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
            ToolStack assembled=ToolStack.from(result);
            // Repair and modifier recipes can also return the held tool. Do not treat those as a new assembly.
            if (inventory.getItem(0).is(result.getItem())) return;
            for (int i=0;i<parts.size();i++) if (PartState.matches(assembled,i,parts.get(i)))
                PartState.surface(result,i,parts.get(i));
            if (parts.stream().noneMatch(p->!p.isEmpty() && p.has(Forge.FORGED.get()))) {
                boolean changed=false;
                for (int i=0;i<parts.size();i++) changed|=PartState.record(assembled,i,parts.get(i));
                if (changed) assembled.updateStack(result);
                return;
            }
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
                out.add(gradeOf(part));
            }
        }
        return out;
    }

    /** One part's grade: its stamp's, or Plain for a part nobody worked by hand. */
    public static ForgeQuality gradeOf(ItemStack part) {
        Forged forged = part.get(Forge.FORGED.get());
        return forged == null ? ForgeQuality.PLAIN : forged.quality();
    }

    /** The grade a tool takes from these parts and, when it was fitted by hand, this fit. */
    public static ForgeQuality grade(List<ItemStack> parts, Optional<ForgeQuality> fit) {
        List<ForgeQuality> grades = grades(parts);
        return fit.map(f -> ToolGrade.of(grades, f)).orElseGet(() -> ToolGrade.ofParts(grades));
    }

    /**
     * Adds the modifiers the parts (in the tool's part order) and fit call for to a freshly built tool, and records
     * the parts' grades for a later part swap ({@link PartGrades}). Always true: the record is a change, so callers
     * write the tool back.
     */
    public static boolean apply(ToolStack tool, List<ItemStack> parts, Optional<ForgeQuality> fit) {
        PartGrades.record(tool, parts, fit);
        ForgeQuality quality = grade(parts, fit);
        Optional<Temper> temper = Optional.empty();
        Optional<ResourceLocation> fold = Optional.empty();
        for (ItemStack part : parts) {
            Forged forged = part.isEmpty() ? null : part.get(Forge.FORGED.get());
            if (forged != null && temper.isEmpty()) {
                temper = forged.temper();
            }
            if (forged != null && fold.isEmpty()) {
                fold = forged.fold();
            }
        }
        if (quality != ForgeQuality.PLAIN) {
            add(tool, qualityModifier(quality));
            if (quality == ForgeQuality.MASTERWORK) {
                add(tool, TinkersModifiers.SOCKET);
            }
        }
        temper.ifPresent(t -> add(tool, temperModifier(t)));
        PartGrades.applyEdges(tool, parts);
        fold.ifPresent(f -> add(tool, Folds.modifier(f)));   // the first folded part's trait (#302)
        Profile.lean(profiles(parts)).ifPresent(p -> add(tool, profileModifier(p)));   // the first shaped part's lean (#2912)
        fit.flatMap(ForgedTools::fitModifier).ifPresent(look -> add(tool, look));
        return true;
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

    /** One part's profile: its stamp's, or straight for a part nobody shaped. */
    public static Profile profileOf(ItemStack part) {
        Forged forged = part.isEmpty() ? null : part.get(Forge.FORGED.get());
        return forged == null ? Profile.STRAIGHT : forged.shape();
    }

    /** The profile of each part laid in, in part order; null for a slot laid empty. */
    public static List<Profile> profiles(List<ItemStack> parts) {
        List<Profile> out = new ArrayList<>();
        for (ItemStack part : parts) {
            out.add(part.isEmpty() ? null : profileOf(part));
        }
        return out;
    }

    /** The lean a profile gives the tool, {@code exile_tinkers:profile_<id>}. */
    public static ModifierId profileModifier(Profile profile) {
        return new ModifierId(ExileTinkers.id("profile_" + profile.id()));
    }

    public static ModifierId temperModifier(Temper temper) {
        return new ModifierId(ExileTinkers.id("temper_" + temper.id()));
    }

    private static void add(ToolStack tool, ModifierId id) {
        if (tool.getUpgrades().getLevel(id) == 0) {
            tool.addModifier(id, 1);
        }
    }
}
