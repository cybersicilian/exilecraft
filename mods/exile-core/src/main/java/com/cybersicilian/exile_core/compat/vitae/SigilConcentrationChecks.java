package com.cybersicilian.exile_core.compat.vitae;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.breakinblocks.neovitae.api.NeoVitaeAPI;
import com.breakinblocks.neovitae.api.soul.AnimaTicket;
import com.breakinblocks.neovitae.api.soul.IAnima;
import com.breakinblocks.neovitae.api.soul.SyphonResult;
import com.breakinblocks.neovitae.common.item.IActivatable;
import com.breakinblocks.neovitae.common.item.sigil.SigilItem;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.function.Consumer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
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

    private static final String FROST = "neovitae:sigil_frost", SUPPRESSION = "neovitae:sigil_suppression";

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

    /** A real binding is required. Neo Vitae refuses to bind to a fake player. */
    public static void aShortSigilActivationPays(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "sigil_interval");
        try {
            SpellBody body = Spellcraft.body();
            body.addMana(p, body.maxMana(p));
            float full = body.mana(p);
            expectTrue(full >= 100, "the player needs one Frost payment");
            ItemStack stack = sigil(FROST);
            SigilItem item = (SigilItem) stack.getItem();
            p.getInventory().setItem(0, stack);
            item.bind(p, stack);
            expectTrue(item.getBinding(stack) != null, "bound to this player");
            p.tickCount = 37;
            on(stack, true);
            item.serverTickActive(stack, p.level(), p, 0, true);
            float remaining = body.mana(p);
            expectTrue(on(stack) && Math.abs(full - remaining - 100) < 0.001, "paid before the first effect");
            on(stack, false);
            p.tickCount = 100;
            on(stack, true);
            item.serverTickActive(stack, p.level(), p, 0, true);
            expectTrue(on(stack) && body.mana(p) == remaining, "the paid window survives a brief pause");
            body.addMana(p, -body.maxMana(p));
            p.tickCount = 137;
            // Both sacrifice types bypass vanilla invulnerability. Refuse this player's incoming hit at its event.
            boolean[] attempted = {false};
            Consumer<LivingIncomingDamageEvent> reject = event -> {
                if (event.getEntity() == p) {
                    attempted[0] = true;
                    event.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(reject);
            try {
                item.serverTickActive(stack, p.level(), p, 0, true);
            } finally {
                NeoForge.EVENT_BUS.unregister(reject);
            }
            expectTrue(attempted[0], "empty bar reached the blood fallback");
            expectTrue(!on(stack), "a refused blood cost must switch off the sigil");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    /** Frost on, then Suppression on: Frost switches off, and Suppression is what's held. */
    public static void aSecondSigilEndsTheFirst(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-sigils");
        ItemStack frost = sigil(FROST), suppression = sigil(SUPPRESSION);
        SigilUpkeep.Window window = new SigilUpkeep.Window();
        expectTrue(!window.covers(frost.getItem(), 37), "a short activation owes upkeep");
        window.accept(frost.getItem(), 37, 100);
        expectTrue(window.covers(frost.getItem(), 100), "no second bill at the old global boundary");
        expectTrue(window.covers(frost.getItem(), 136), "last paid tick");
        expectTrue(!window.covers(frost.getItem(), 137), "renewal due");
        expectTrue(!window.covers(suppression.getItem(), 51), "switching cannot inherit a cheaper interval");
        expectTrue(window.claim(51) && !window.claim(51) && window.claim(52), "one effect per tick");
        p.getInventory().setItem(7, frost);
        p.getInventory().setItem(1, suppression);

        on(frost, true);
        SigilConcentration.look(p);
        expectTrue(held(p, FROST), "Frost is held once switched on");

        on(suppression, true);
        SigilConcentration.look(p);
        expectTrue(!on(frost), "Frost switched off when Suppression came on");
        expectTrue(on(suppression), "Suppression stays on");
        expectTrue(held(p, SUPPRESSION), "Suppression is held now");

        ItemStack copy = sigil(SUPPRESSION);
        p.getInventory().setItem(3, copy);
        on(copy, true);
        SigilConcentration.toggled(p, copy);
        expectTrue(on(copy) && !on(suppression), "the newly toggled copy wins");
        on(suppression, true);
        SigilConcentration.look(p);
        expectTrue(on(copy) != on(suppression), "only one restored copy remains active");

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
