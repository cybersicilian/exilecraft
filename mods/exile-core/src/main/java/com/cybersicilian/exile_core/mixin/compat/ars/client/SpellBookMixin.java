package com.cybersicilian.exile_core.mixin.compat.ars.client;

import com.cybersicilian.exile_core.compat.client.FlightEditor;
import com.cybersicilian.exile_core.compat.client.SpellPage;
import com.cybersicilian.exile_core.compat.client.SpellReading;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.ISpellValidator;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Read the draft after the book has checked it, including its own discounts. Paint on the paper before buttons and
 * tooltips. Only the client with Ars Nouveau loads this mixin. No key bindings, slot changes or packets of our own.
 */
@Mixin(targets = "com.hollingsworth.arsnouveau.client.gui.book.GuiSpellBook", remap = false)
abstract class SpellBookMixin implements FlightEditor.Book {
    @Shadow public abstract void onBookstackUpdated(ItemStack stack);
    @Override public Spell exile$flightDraft() { return getSpell(); }
    @Shadow protected abstract Spell getSpell();
    @Shadow int currentCostCache;
    @Shadow public int spellWindowOffset;
    @Shadow public List<AbstractSpellPart> spell;
    @Shadow public List<AbstractSpellPart> unlockedSpells;
    @Unique private SpellReading exile$reading;

    @Inject(method = "init", at = @At("RETURN"))
    private void exile$completeHelp(CallbackInfo ci) {
        SpellReading.completeHelp(unlockedSpells);
    }

    @Inject(method = "validate(Lcom/hollingsworth/arsnouveau/api/spell/ISpellValidator;)V", at = @At("RETURN"))
    private void exile$readDraft(ISpellValidator validator, CallbackInfo ci) {
        exile$reading = SpellReading.read(getSpell(), currentCostCache, validator);
    }

    @Inject(method = "drawBackgroundElements", at = @At("TAIL"))
    private void exile$drawDraft(GuiGraphics g, int mouseX, int mouseY, float tick, CallbackInfo ci) {
        if (exile$reading != null) {
            SpellPage.draw(g, (Screen) (Object) this, exile$reading, spell, spellWindowOffset, mouseX, mouseY);
        }
    }
}
