package com.cybersicilian.exile_core.compat.vitae;

import com.cybersicilian.exile.rules.spellcraft.Concentration.Kind;
import com.cybersicilian.exile.rules.spellcraft.Concentration.Sustained;
import com.cybersicilian.exile_core.spellcraft.Concentrating;
import com.breakinblocks.neovitae.common.item.IActivatable;
import com.breakinblocks.neovitae.common.item.sigil.ISigil;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Neo Vitae's switched-on sigils are sustained spells under concentration (docs/progression/spellcraft.md, Casting
 * feel): switch a second one on and the first switches off. Neo Vitae has no toggle event, so the carried sigils are
 * looked over twice a second; a sigil found on that wasn't the one held is the newest. Loaded only with Neo Vitae.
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

    /** Settles concentration with the sigils {@code p} has switched on. */
    public static void look(ServerPlayer p) {
        Set<Sustained> on = switchedOn(p.getInventory());
        Optional<Sustained> held = Concentrating.held(p);
        held.filter(h -> h.kind() == Kind.SIGIL && !on.contains(h)).ifPresent(h -> Concentrating.drop(p, h));
        for (Sustained s : on) {
            if (!Concentrating.held(p).map(s::equals).orElse(false)) Concentrating.begin(p, s);
        }
    }

    private static Set<Sustained> switchedOn(Inventory inv) {
        Set<Sustained> out = new LinkedHashSet<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (isSigil(st) && st.getItem() instanceof IActivatable a && a.getActivated(st)) out.add(sigil(st));
        }
        return out;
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
