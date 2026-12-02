package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_commons.world.Showing;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The Realtor's verb ({@code exile_commons:appraise}): they come home with you and assess how each room looks
 * ({@link Showing}), for {@code copper} a room by the price level and their mood. Pressing it again sends them home.
 */
final class Appraise implements Verb {
    @Override
    public Component label(Context c) {
        return Component.translatable("exile_commons.verb.appraise." + (c.entity().showing().with(c.player()) ? "stop" : "button"));
    }

    @Override
    public List<ItemStack> icons(Context c) {
        return c.entity().showing().on() || Houses.unseen(c.player()) <= 0 ? List.of() : Purse.asCoins(fee(c));
    }

    @Override
    public Component press(Context c) {
        Showing showing = c.entity().showing();
        if (showing.with(c.player())) {
            showing.end();
            return line("stopped");
        }
        if (showing.on()) return line("busy");
        int rooms = Houses.unseen(c.player());
        if (rooms < 0) return line("homeless");
        if (!Houses.homeHere(c.player())) return line("far");
        if (rooms == 0) return line("seen");
        showing.begin(c.player(), rooms, fee(c));
        return Component.translatable("exile_commons.verb.appraise.lead", rooms);
    }

    private static Component line(String key) { return Component.translatable("exile_commons.verb.appraise." + key); }

    private static long fee(Context c) { return Verbs.price(c, c.spec().copper() > 0 ? c.spec().copper() : 20); }
}
