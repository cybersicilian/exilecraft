package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** One real item put aside at home. A sale is a separate, explicitly priced action. */
public final class HoardStock {
    static final String LOT = OddJobsWaveFivePerks.BULK_LOT + ".";
    private static final String RESERVE = "homeReserve", USED = "drewReserve";
    private HoardStock() {}

    static void register() {
        HoardLure.register();
        add(HoardPerks.GUARD_DOG, "an empty hand and a sitting guard pet beside a bed at home",
                "Put your pet to bed near the hoard or wake it. While you’re online, it wakes to defend against thieves within eight blocks.",
                c -> c.h.isEmpty() && HoardPerks.bed(c,false), c -> HoardPerks.bed(c,true));
        add("hoarding.just_in_case", "an item at home or an empty hand", "Set aside one item at home. Retrieve it anywhere once a day.",
                c -> available(c.p), c -> reserve(c.p));
    }

    static boolean available(ServerPlayer p) {
        var d = state(p);
        var held = p.getMainHandItem();
        if (d.contains(RESERVE)) return held.isEmpty() && (!d.contains(USED) || d.getLong(USED) != WorldCalendar.today(p.server));
        return !held.isEmpty() && Houses.inHome(p,p.blockPosition()) && FieldObjects.packable(held)
                && !Purse.refuses(held) && !ShopPrice.marked(held);
    }

    public static boolean reserve(ServerPlayer p) {
        if (!has(p,OddJobsWaveFivePerks.JUST_IN_CASE) || !available(p)) return false;
        var d = state(p);
        if (d.contains(RESERVE)) {
            var stock = ItemStack.parse(p.registryAccess(),d.get(RESERVE)).orElse(ItemStack.EMPTY);
            if (stock.getCount() != 1) return false;
            d.remove(RESERVE);
            d.putLong(USED,WorldCalendar.today(p.server));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stock);
        } else {
            var held = p.getMainHandItem();
            var stock = GiftDelivery.stamped(p.serverLevel(),held.copyWithCount(1));
            d.put(RESERVE,stock.save(p.registryAccess()));
            held.shrink(1);
            Cue.show(p,p.blockPosition(),stock);
        }
        return true;
    }

    public record Quote(int count, long garnets) {
        String key() { return LOT + count + "." + garnets; }
    }

    /** Limit the offer to the buyer's purse, seller's remaining capacity, and the promised thousand. */
    public static Quote price(int units, long unit, long purse, long balance) {
        if (unit <= 0 || units < 2 || purse <= 0 || balance < 0) return null;
        int count = (int)Math.min(Math.min(1000,units),Math.min(purse,Long.MAX_VALUE-balance)/unit);
        return count < 2 ? null : new Quote(count,unit*count);
    }

    private static Quote offer(PerkAction c) {
        if (c.mob == null || c.h.isEmpty() || !has(c.p,OddJobsWaveFivePerks.BULK_LOT) || FieldSociety.host == null) return null;
        return FieldSociety.host.bulk(c.p,c.mob,null);
    }

    static void options(PerkAction c, List<String> rows, Set<String> ids) {
        var q = offer(c);
        if (q == null || !ids.add(q.key())) return;
        String price = Purse.format(q.garnets);
        rows.add(q.key()+"\nSell "+q.count+" · "+price+"\n"+q.count+" × "+label(c.h)+"\nSell to "+label(c.mob)+" for "+price+".");
    }

    static boolean sell(PerkAction c, String id) {
        var q = offer(c);
        return q != null && q.key().equals(id) && FieldSociety.host.bulk(c.p,c.mob,q) != null;
    }
}
