package com.cybersicilian.exile_core.compat.vitae;

import com.cybersicilian.exile.rules.spellcraft.Concentration.Kind;
import com.cybersicilian.exile.rules.spellcraft.Concentration.Sustained;
import com.cybersicilian.exile_core.spellcraft.Concentrating;
import com.breakinblocks.neovitae.common.item.IActivatable;
import com.breakinblocks.neovitae.common.item.sigil.ISigil;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Neo Vitae's switched-on sigils are sustained spells under concentration (docs/progression/spellcraft.md, Casting
 * feel): switch a second one on and the first switches off. The use hook selects the activated stack immediately.
 * Reconcile restored and transferred stacks twice a second. Loaded only with Neo Vitae.
 */
public final class SigilConcentration {
    private SigilConcentration() {}

    private static final int EVERY = 10;

    public static void init() {
        Concentrating.ender(Kind.SIGIL, SigilConcentration::switchOff);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % EVERY == 0) look(p);
        });
    }

    /** A manual toggle identifies the exact stack, even among two copies of one sigil. */
    public static void toggled(ServerPlayer p, ItemStack stack) {
        if (active(stack)) select(p, stack);
        else look(p);
    }

    /** Resolve one winner before ending anything. A later slot must never restart a sigil just switched off. */
    public static void look(ServerPlayer p) {
        Inventory inv = p.getInventory();
        Optional<Sustained> held = Concentrating.held(p).filter(h -> h.kind() == Kind.SIGIL);
        ItemStack winner = ItemStack.EMPTY;
        boolean multiple = false;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!active(stack)) continue;
            if (!winner.isEmpty()) multiple = true;
            if (winner.isEmpty() || held.isPresent() && !held.get().equals(sigil(stack))) winner = stack;
        }
        if (winner.isEmpty()) held.ifPresent(h -> Concentrating.drop(p, h));
        else if (multiple || held.isEmpty() || !held.get().equals(sigil(winner))) select(p, winner);
    }

    private static boolean active(ItemStack stack) {
        return isSigil(stack) && stack.getItem() instanceof IActivatable a && a.getActivated(stack);
    }

    private static void select(ServerPlayer p, ItemStack winner) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack other = inv.getItem(i);
            if (other != winner && active(other)) ((IActivatable) other.getItem()).setActivatedState(other, false);
        }
        Sustained next = sigil(winner);
        if (Concentrating.held(p).filter(next::equals).isEmpty()) Concentrating.begin(p, next);
    }

    private static boolean isSigil(ItemStack st) { return st.getItem() instanceof ISigil; }

    private static Sustained sigil(ItemStack st) {
        return new Sustained(Kind.SIGIL, BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
    }

    private static void switchOff(ServerPlayer p, Sustained s) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (isSigil(st) && st.getItem() instanceof IActivatable a && a.getActivated(st) && sigil(st).equals(s)) {
                a.setActivatedState(st, false);
            }
        }
    }
}
