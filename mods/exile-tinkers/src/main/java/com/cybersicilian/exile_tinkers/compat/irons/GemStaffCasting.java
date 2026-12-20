package com.cybersicilian.exile_tinkers.compat.irons;

import com.cybersicilian.exile_tinkers.jewel.GemStaves;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import java.util.Optional;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Gem staves on Iron's Spells (#1515): a staff carries its gem's bolt as an imbued spell, the way an imbued weapon
 * does, so Iron's own tooltip, spell wheel and cast key see it; using the staff casts it too. The bolt is rewritten
 * whenever {@link GemStaves#refresh} is called (the vise sets or pries a gem, a staff is seated) and on every use, so
 * a datapack reload is picked up. A staff with no bolt carries no spell. Loaded only with Iron's Spells present.
 */
public final class GemStaffCasting {
    private GemStaffCasting() {
    }

    public static void register() {
        GemStaves.onRefresh(GemStaffCasting::imbue);
        NeoForge.EVENT_BUS.addListener(GemStaffCasting::onUse);
    }

    /** Writes the staff's bolt as its one imbued spell, at its purity's level within the spell's range; or clears it. */
    static void imbue(ItemStack staff) {
        Optional<SpellData> bolt = GemStaves.bolt(staff).flatMap(GemStaffCasting::spell);
        if (bolt.isEmpty()) {
            if (ISpellContainer.isSpellContainer(staff)) ISpellContainer.remove(staff);
            return;
        }
        SpellData spell = bolt.get();
        boolean same = imbued(staff).map(s -> s.getSpell() == spell.getSpell() && s.getLevel() == spell.getLevel()).orElse(false);
        if (same) return;   // unchanged: leave the stack alone, so a cast doesn't re-equip it
        ISpellContainer.set(staff, ISpellContainer.createImbuedContainer(spell.getSpell(), spell.getLevel(), staff));
    }

    /** The bolt as Iron's spell, its level held to the spell's own range; none for an unknown or disabled spell. */
    static Optional<SpellData> spell(GemStaves.Bolt bolt) {
        return SpellRegistry.REGISTRY.getOptional(bolt.spell()).filter(AbstractSpell::isEnabled)
                .map(s -> new SpellData(s, Mth.clamp(bolt.level(), s.getMinLevel(), s.getMaxLevel())));
    }

    /** The id and level of the spell a staff carries, for checks that must not name Iron's classes (GameTests). */
    public static Optional<GemStaves.Bolt> carried(ItemStack staff) {
        return imbued(staff).map(s -> new GemStaves.Bolt(s.getSpell().getSpellResource(), s.getLevel()));
    }

    /** The spell imbued in a staff, if it carries one. */
    static Optional<SpellData> imbued(ItemStack staff) {
        if (!ISpellContainer.isSpellContainer(staff)) return Optional.empty();
        ISpellContainer container = ISpellContainer.get(staff);
        return container.isEmpty() ? Optional.empty() : Optional.of(container.getSpellAtIndex(0))
                .filter(s -> s != SpellData.EMPTY);
    }

    /** Using a staff casts its bolt: mana and cooldown as an imbued weapon's cast (Iron's {@link CastSource#SWORD}). */
    static void onUse(PlayerInteractEvent.RightClickItem e) {
        ItemStack staff = e.getItemStack();
        if (!GemStaves.isStaff(staff)) return;
        if (!e.getLevel().isClientSide) imbue(staff);
        Optional<SpellData> bolt = imbued(staff);
        if (bolt.isEmpty()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide) return;
        String slot = e.getHand() == InteractionHand.MAIN_HAND ? SpellSelectionManager.MAINHAND : SpellSelectionManager.OFFHAND;
        bolt.get().getSpell().attemptInitiateCast(staff, bolt.get().getLevel(), e.getLevel(), e.getEntity(),
                CastSource.SWORD, true, slot);
    }
}
