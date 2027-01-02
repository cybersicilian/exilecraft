package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.power.thaumic.LensSpell;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.cybersicilian.exile_core.spellcraft.deck.Tomes;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import java.util.Set;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;

public final class IronsLens {
    private IronsLens() {}

    private static final ResourceLocation ROOM = ResourceLocation.fromNamespaceAndPath("exile_core", "lens_supply");

    /** A paid cast may cost more than the sentry's personal bar. The temporary room lasts only for this cast. */
    public static Runnable supply(ServerPlayer caster, int amount) {
        var capacity = caster.getAttribute(AttributeRegistry.MAX_MANA);
        if (capacity == null || capacity.getValue() >= amount) return () -> {};
        capacity.addTransientModifier(new AttributeModifier(ROOM, amount, AttributeModifier.Operation.ADD_VALUE));
        return () -> capacity.removeModifier(ROOM);
    }

    // Iron's exposes cast time but no delivery metadata. Its summoned bodies and ground effects
    // need an origin at the endpoint. Native aimed spells need room to travel from the lens.
    private static final Set<String> AT_IMPACT = Set.of("raise_dead", "raise_hell", "summon_vex", "summon_horse",
            "summon_polar_bear", "summon_swords", "summon_ender_chest", "wisp", "starfall", "blizzard",
            "earthquake", "thunderstorm", "healing_circle", "cloud_of_regeneration", "ice_spikes", "fang_swirl",
            "fang_ward", "firefly_swarm", "wall_of_fire", "sculk_tentacles", "black_hole", "arrow_volley");
    private static final Set<String> SELF = Set.of("invisibility", "haste", "fortify", "oakskin", "angel_wings",
            "evasion", "shield", "cleanse", "echoing_strikes", "blessing_of_life", "heal", "greater_heal",
            "spider_aspect", "gluttony", "planar_sight", "abyssal_shroud", "ice_block", "frost_step");

    static LensSpell.Delivery delivery(AbstractSpell spell) {
        String id = spell.getSpellResource().getPath();
        if (SELF.contains(id)) return LensSpell.Delivery.SELF;
        return AT_IMPACT.contains(id) ? LensSpell.Delivery.END : LensSpell.Delivery.PROJECTILE;
    }

    public static LensSpell read(ItemStack stack, ServerPlayer writer) {
        if (!ISpellContainer.isSpellContainer(stack)) return null;
        var container = ISpellContainer.get(stack);
        if (container.isEmpty()) return null;
        var data = IronsCards.scrollSpell(stack).orElse(null);
        if (data == null && writer != null) {
            var selected = new SpellSelectionManager(writer).getSelectedSpellData();
            int slot = selected == null ? -1 : container.getIndexForSpell(selected.getSpell());
            if (slot >= 0) data = container.getSpellAtIndex(slot);
            else if (container.getActiveSpellCount() == 1) data = container.getActiveSpells().getFirst().spellData();
        }
        if (data == null || data == SpellData.EMPTY) return null;
        var spell = data.getSpell();
        int level = data.getLevel();
        if (spell instanceof PageSpell page && writer != null && stack.getItem() instanceof io.redspace.ironsspellbooks.item.SpellBook)
            return LensSpell.selected(writer, Tomes.page(stack, page.place()));
        if (!spell.isEnabled() || spell instanceof PageSpell || level < spell.getMinLevel() || level > spell.getMaxLevel())
            return null;
        if (!writer.isCreative() && !spell.isLearned(writer)
                || IronsSpellcraft.school(spell.getSchoolType()).filter(s -> !CircleGate.mayBind(writer, s)).isPresent())
            return null;
        var page = new ItemStack(ItemRegistry.SCROLL.get());
        ISpellContainer.set(page, ISpellContainer.createScrollContainer(spell, level, page));
        var cards = new IronsCards();
        return new LensSpell(page, data.getDisplayName().getString(), Math.max(1, spell.getManaCost(level)),
                IronsCards.circle(spell, level), Math.max(20, spell.getSpellCooldown()), delivery(spell),
                (p, origin) -> {
                    var magic = MagicData.getPlayerMagicData(p);
                    if (!spell.checkPreCastConditions(p.serverLevel(), level, p, magic)) return false;
                    float before = magic.getMana();
                    return cards.fire(p, page.copy(), origin) && (spell.getManaCost(level) == 0 || magic.getMana() < before);
                });
    }
}
