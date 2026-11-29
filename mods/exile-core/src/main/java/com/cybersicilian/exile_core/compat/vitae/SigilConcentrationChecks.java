package com.cybersicilian.exile_core.compat.vitae;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.breakinblocks.neovitae.common.item.IActivatable;
import com.cybersicilian.exile.rules.spellcraft.Concentration.Kind;
import com.cybersicilian.exile_core.spellcraft.Concentrating;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The Neo Vitae half of SpellcraftGameTest; loaded only when Neo Vitae is. */
public final class SigilConcentrationChecks {
    private SigilConcentrationChecks() {}

    private static final String GROVE = "neovitae:sigil_green_grove", MAGNET = "neovitae:sigil_magnetism";

    /** Green Grove on, then Magnetism on: Green Grove switches off, and Magnetism is what's held. */
    public static void aSecondSigilEndsTheFirst(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-sigils");
        ItemStack grove = sigil(GROVE), magnet = sigil(MAGNET);
        p.getInventory().setItem(0, grove);
        p.getInventory().setItem(1, magnet);

        on(grove, true);
        SigilConcentration.look(p);
        expectTrue(held(p, GROVE), "Green Grove is held once switched on");

        on(magnet, true);
        SigilConcentration.look(p);
        expectTrue(!on(grove), "Green Grove switched off when Magnetism came on");
        expectTrue(on(magnet), "Magnetism stays on");
        expectTrue(held(p, MAGNET), "Magnetism is held now");

        p.getInventory().clearContent();
        SigilConcentration.look(p);
        expectTrue(Concentrating.held(p).isEmpty(), "nothing is held once the sigils are gone");
        h.succeed();
    }

    private static ItemStack sigil(String id) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        expectTrue(item instanceof IActivatable, id + " is a sigil that switches on");
        return new ItemStack(item);
    }

    private static void on(ItemStack st, boolean on) { ((IActivatable) st.getItem()).setActivatedState(st, on); }

    private static boolean on(ItemStack st) { return ((IActivatable) st.getItem()).getActivated(st); }

    private static boolean held(ServerPlayer p, String id) {
        return Concentrating.held(p).map(s -> s.kind() == Kind.SIGIL && s.id().equals(id)).orElse(false);
    }
}
