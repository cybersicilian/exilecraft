package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile.rules.spellcraft.WandParts;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * An item that casts a deck (the test wand, Exile Tinkers' wand and staff): what it is, read from the stack. Lets code
 * that knows only Exile Core tell a wand from a staff and check a card against a vessel's slots (Channeling's perks, #2421).
 */
public interface VesselHolder extends com.cybersicilian.exile_core.api.OffhandUse.Tool {
    /** This vessel's casting stats; {@link Vessel.Stats#staff()} tells a staff. */
    Vessel.Stats stats(ItemStack stack);

    /** Optional physical fittings. The test wand and third party holders keep their own rules. */
    default Frame frame(ItemStack stack) { return null; }
    /** Remember the first deliberate change. Merely opening an old deck leaves its original rules intact. */
    default void checkFutureDraws(ItemStack stack) {}
    default List<ItemStack> cuts(ItemStack stack) { return List.of(); }
    default List<Fitting> fittings() { return List.of(); }

    record Fitting(WandParts.Part part, ItemStack item, List<ItemStack> bill) {}
    record Frame(Vessel.Stats cut, WandParts.Build build, boolean broken, boolean valid, boolean checked) {
        public Vessel.Stats stats() { return build.stats(cut); }
        public WandParts.Limits limits() { return build.limits(cut); }
    }
    static Frame inspect(ItemStack stack) {
        return stack.getItem() instanceof VesselHolder v ? v.frame(stack) : null;
    }

    /** The vessel's stats when {@code stack} is one, else null. */
    static Vessel.Stats of(ItemStack stack) {
        return stack.getItem() instanceof VesselHolder v ? v.stats(stack) : null;
    }
}
