package com.cybersicilian.exile_core.compat.vitae;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.breakinblocks.neovitae.api.NeoVitaeAPI;
import com.breakinblocks.neovitae.api.soul.AnimaTicket;
import com.breakinblocks.neovitae.api.soul.IAnima;
import com.breakinblocks.neovitae.api.soul.SyphonResult;
import com.breakinblocks.neovitae.common.item.IActivatable;
import com.cybersicilian.exile.rules.spellcraft.Concentration.Kind;
import com.cybersicilian.exile_core.spellcraft.Concentrating;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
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

    /**
     * #383: a sigil's syphon of 40 LP takes 40 R off a full bar and leaves the soul network alone; an empty bar leaves
     * the syphon to Neo Vitae. Needs Iron's (the bar) as well.
     */
    public static void aSigilDrawsOnTheOneBar(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-sigil-bar");
        SpellBody body = Spellcraft.body();
        body.addMana(p, body.maxMana(p));
        float full = body.mana(p);
        expectTrue(full >= 40, "the bar holds at least 40 R: " + full);
        IAnima network = NeoVitaeAPI.getInstance().getAnima(p.getUUID());
        int ev = network.getCurrentEV();

        SyphonResult paid = network.syphonAndDamage(p, AnimaTicket.create(40));
        expectTrue(paid.success() && paid.amount() == 40, "the sigil is paid: " + paid);
        expectTrue(Math.abs(full - 40 - body.mana(p)) < 1e-3, "40 R came off the bar: " + body.mana(p));
        expectTrue(network.getCurrentEV() == ev, "the soul network was not touched");

        body.addMana(p, -body.maxMana(p));
        expectTrue(SigilBodyBar.pay(p, AnimaTicket.create(40)) == null, "an empty bar leaves the syphon to Neo Vitae");
        h.succeed();
    }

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

    /**
     * #99: syphons the bar pays train Channeling (StationXpGameTest runs it as a real player; needs Iron's bar). Ten
     * 40 LP syphons, 16 XP before multipliers: one alone (1.6) can carry as a fraction and show no gain yet.
     */
    public static void syphon(ServerPlayer p) {
        SpellBody body = Spellcraft.body();
        for (int i = 0; i < 10; i++) {
            body.addMana(p, body.maxMana(p));
            expectTrue(SigilBodyBar.pay(p, AnimaTicket.create(40)) != null, "the bar paid the sigil");
        }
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
