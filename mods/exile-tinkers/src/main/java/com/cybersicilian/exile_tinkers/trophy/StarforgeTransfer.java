package com.cybersicilian.exile_tinkers.trophy;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.combat.FightArchetype;
import com.cybersicilian.exile.rules.combat.TrophyLadder.Trophy;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.registry.TinkersItems;
import com.cybersicilian.exile_tinkers.vessel.VesselItem;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The Starforge transfer (Act 11, Afterlight; docs/progression/combat-classes.md § Starforge transfer, #2987): set the
 * Archon's {@link TinkersItems#STARFORGE_PLATE} on a gunsmith's vise to make it the Starforge, clamp a Tinkers tool,
 * lay a boss's trophy part of a different {@link FightArchetype} on it and strike with a hammer while carrying an
 * {@link TinkersItems#ECHO_GLASS}. The trophy's modifier is copied onto the target tool as a free upgrade (no slot
 * spent) and the trophy part is kept intact; {@link #STARFORGED} is written to the tool's Tinkers persistent data so a
 * second transfer onto the same tool is always refused.
 */
public final class StarforgeTransfer {
    /** Tinkers persistent-data key marking a tool that has received a Starforge transfer (holds the lifted modifier id). */
    public static final ResourceLocation STARFORGED = ExileTinkers.id("starforged");

    public static final TagKey<Item> MELEE = archetypeTag("melee");
    public static final TagKey<Item> RANGED = archetypeTag("ranged");
    public static final TagKey<Item> MAGIC = archetypeTag("magic");
    public static final TagKey<Item> SUMMONING = archetypeTag("summoning");

    private StarforgeTransfer() {}

    private static TagKey<Item> archetypeTag(String name) {
        return TagKey.create(Registries.ITEM, ExileTinkers.id("archetype/" + name));
    }

    /** Why a Starforge transfer was refused. */
    public enum Refusal {
        NOT_A_TOOL,
        NOT_A_TROPHY,
        NO_TRAIT,
        UNKNOWN_ARCHETYPE,
        SAME_ARCHETYPE,
        ALREADY_STARFORGED,
        ALREADY_HAS_MODIFIER,
        NO_FUEL
    }

    /** Result of checking or running a Starforge transfer. */
    public record Outcome(Optional<ItemStack> result, Optional<Refusal> refusal, Optional<ModifierId> lifted) {
        public boolean ok() { return refusal.isEmpty(); }
        static Outcome refused(Refusal reason) { return new Outcome(Optional.empty(), Optional.of(reason), Optional.empty()); }
        static Outcome ready(ModifierId trait) { return new Outcome(Optional.empty(), Optional.empty(), Optional.of(trait)); }
        static Outcome applied(ItemStack stack, ModifierId trait) {
            return new Outcome(Optional.of(stack), Optional.empty(), Optional.of(trait));
        }
    }

    /** Whether {@code stack} can be laid on {@code clamped} at a Starforge vise for a transfer check. */
    public static boolean canLay(ItemStack clamped, ItemStack stack) {
        return !clamped.isEmpty() && clamped.getItem() instanceof IModifiable && ToolStack.isInitialized(clamped)
                && TrophyParts.INSTANCE.of(stack).isPresent();
    }

    /** Whether {@code stack} has already received a Starforge transfer. */
    public static boolean isStarforged(ItemStack stack) {
        return !liftedModifier(stack).isEmpty();
    }

    /** The trophy modifier id lifted onto {@code stack} by the Starforge, if any. */
    public static Optional<ModifierId> liftedModifier(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) {
            return Optional.empty();
        }
        String raw = ToolStack.from(stack).getPersistentData().getString(STARFORGED);
        if (raw == null || raw.isEmpty()) return Optional.empty();
        ResourceLocation id = ResourceLocation.tryParse(raw);
        return id == null ? Optional.empty() : Optional.of(new ModifierId(id));
    }

    /**
     * The {@link FightArchetype} a tool belongs to: data tags ({@code #exile_tinkers:archetype/*}) first, with
     * ranged/magic/summoning checked ahead of melee so thrown blades resolve as ranged, then code fallbacks for
     * vessels, projectile weapons, firearms, whips, melee weapons, shields and armour.
     */
    public static Optional<FightArchetype> toolArchetype(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        if (stack.is(RANGED)) return Optional.of(FightArchetype.RANGED);
        if (stack.is(MAGIC)) return Optional.of(FightArchetype.MAGIC);
        if (stack.is(SUMMONING)) return Optional.of(FightArchetype.SUMMONING);
        if (stack.is(MELEE)) return Optional.of(FightArchetype.MELEE);
        if (stack.getItem() instanceof VesselItem) return Optional.of(FightArchetype.MAGIC);
        if (CombatEvents.isGun(stack) || stack.getItem() instanceof ProjectileWeaponItem) {
            return Optional.of(FightArchetype.RANGED);
        }
        Skill combat = CombatEvents.classOf(stack);
        if (combat == Skill.SUMMONING) return Optional.of(FightArchetype.SUMMONING);
        if (combat == Skill.WARRIOR || stack.getItem() instanceof ShieldItem || stack.getItem() instanceof ArmorItem) {
            return Optional.of(FightArchetype.MELEE);
        }
        return Optional.empty();
    }

    /** Validates the tool and trophy part before fuel is checked or consumed. */
    public static Outcome check(ItemStack tool, ItemStack trophyPart) {
        if (tool.isEmpty() || !(tool.getItem() instanceof IModifiable) || !ToolStack.isInitialized(tool)) {
            return Outcome.refused(Refusal.NOT_A_TOOL);
        }
        if (com.cybersicilian.exile_tinkers.bridge.Hollowing.isHollowed(tool)) {
            return Outcome.refused(Refusal.ALREADY_STARFORGED);
        }
        Optional<Trophy<TrophyParts.Part>> found = TrophyParts.INSTANCE.of(trophyPart);
        if (found.isEmpty()) return Outcome.refused(Refusal.NOT_A_TROPHY);
        Trophy<TrophyParts.Part> trophy = found.get();
        ModifierId trait = trophy.part().trait();
        if (trait == null) return Outcome.refused(Refusal.NO_TRAIT);
        Optional<FightArchetype> targetArch = toolArchetype(tool);
        if (targetArch.isEmpty()) return Outcome.refused(Refusal.UNKNOWN_ARCHETYPE);
        if (targetArch.get() == trophy.archetype()) return Outcome.refused(Refusal.SAME_ARCHETYPE);
        if (isStarforged(tool)) return Outcome.refused(Refusal.ALREADY_STARFORGED);
        if (ToolStack.from(tool).getModifierLevel(trait) > 0) return Outcome.refused(Refusal.ALREADY_HAS_MODIFIER);
        return Outcome.ready(trait);
    }

    /**
     * Lifts the trophy part's modifier onto a copy of {@code tool}, consuming one {@link TinkersItems#ECHO_GLASS}
     * from {@code smith} (unless in creative). The trophy part itself is never consumed or modified.
     */
    public static Outcome transfer(ItemStack tool, ItemStack trophyPart, ServerPlayer smith) {
        Outcome pre = check(tool, trophyPart);
        if (!pre.ok()) return pre;
        if (!smith.getAbilities().instabuild && !consumeFuel(smith)) {
            return Outcome.refused(Refusal.NO_FUEL);
        }
        ModifierId trait = pre.lifted().orElseThrow();
        ItemStack copy = tool.copy();
        ToolStack worked = ToolStack.from(copy);
        worked.addModifier(trait, 1);
        worked.getPersistentData().putString(STARFORGED, trait.toString());
        worked.rebuildStats();
        worked.updateStack(copy);
        return Outcome.applied(copy, trait);
    }

    /** Maps a transfer refusal to its diegetic Cue why-mark. */
    public static Why why(Refusal refusal) {
        return switch (refusal) {
            case ALREADY_STARFORGED, ALREADY_HAS_MODIFIER -> Why.DONE;
            case NO_FUEL -> Why.MISSING;
            case NOT_A_TOOL, NOT_A_TROPHY, NO_TRAIT, UNKNOWN_ARCHETYPE, SAME_ARCHETYPE -> Why.WRONG_TOOL;
        };
    }

    private static boolean consumeFuel(ServerPlayer smith) {
        Inventory inv = smith.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            if (s.is(TinkersItems.ECHO_GLASS.get()) && !s.isEmpty()) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }
}
