package com.cybersicilian.exile_core.compat.botania;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import vazkii.botania.api.mana.ManaItemHandler;

/** The Botania half of SpellcraftGameTest (#383); loaded only when Botania and Iron's are. */
public final class ManaItemChecks {
    private ManaItemChecks() {}

    /** A 1,000-mana request from a player with no mana items takes 10 R off a full bar; a simulated one takes none. */
    public static void manaItemsDrawOnTheOneBar(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-botania-bar");
        SpellBody body = Spellcraft.body();
        body.addMana(p, body.maxMana(p));
        float full = body.mana(p);
        expectTrue(full >= 10, "the bar holds at least 10 R: " + full);
        ManaItemHandler mana = ManaItemHandler.instance();

        expectTrue(mana.requestManaExact(ItemStack.EMPTY, p, 1000, false), "a simulated request is covered");
        expectTrue(Math.abs(full - body.mana(p)) < 1e-3, "a simulated request takes nothing");
        expectTrue(mana.requestManaExact(ItemStack.EMPTY, p, 1000, true), "the request is paid with no mana item");
        expectTrue(Math.abs(full - 10 - body.mana(p)) < 1e-3, "10 R came off the bar: " + body.mana(p));
        expectTrue(mana.requestMana(ItemStack.EMPTY, p, 250, true) == 250, "a partial request is paid in full");

        body.addMana(p, -body.maxMana(p));
        expectTrue(!mana.requestManaExact(ItemStack.EMPTY, p, 1000, true), "an empty bar and no items pay nothing");
        h.succeed();
    }
}
