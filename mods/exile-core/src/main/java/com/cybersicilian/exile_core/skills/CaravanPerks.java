package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

import java.util.Collection;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;

/** A leg belongs to the road simulation. Player rights use character-scoped data and survive a change of walker. */
public final class CaravanPerks {
    private CaravanPerks() {}
    public interface Road {
        boolean moving(Mob m);
        boolean inspect(ServerPlayer p, Mob m, boolean cargo);
        boolean guide(ServerPlayer p, Mob m);
    }
    private static Road road;
    public static void register(Road provider) { road = provider; }

    private static boolean moving(PerkAction c) {
        return road != null && c.mob != null && c.p.hasLineOfSight(c.mob) && road.moving(c.mob);
    }
    static void init() {
        add("caravaneering.road_news", "a merchant on the road", "Check the route, border, toll and safety at both ends.",
                CaravanPerks::moving, c -> road.inspect(c.p, c.mob, false));
        add("caravaneering.load_check", "a merchant on the road", "Read the remaining cargo and shortages at the next stop.",
                CaravanPerks::moving, c -> road.inspect(c.p, c.mob, true));
        add("caravaneering.spare_wheel", "a lead and a merchant on the road", "Hold a lead to guide a detour for up to fifteen seconds. Put it away to resume the route.",
                c -> moving(c) && c.h.is(Items.LEAD), c -> road.guide(c.p, c.mob));
    }

    /** The most recent delivery is good for one day. Store only the actual delivered commodity ids. */
    public static void delivered(ServerPlayer p, UUID town, Collection<String> goods) {
        if (goods.isEmpty() || !has(p, "caravaneering.fair_share")) return;
        CompoundTag terms = new CompoundTag();
        terms.putUUID("town", town);
        terms.putLong("until", p.level().getGameTime() + 24000L);
        var cargo = new CompoundTag();
        for (String good : goods) cargo.putBoolean(good, true);
        terms.put("cargo", cargo);
        state(p).put("caravanPrice", terms);
    }

    public static boolean discounted(ServerPlayer p, UUID town, String commodity) {
        var terms = state(p).getCompound("caravanPrice");
        return terms.hasUUID("town") && town.equals(terms.getUUID("town"))
                && p.level().getGameTime() < terms.getLong("until") && terms.getCompound("cargo").getBoolean(commodity)
                && has(p, "caravaneering.fair_share");
    }

    public static CompoundTag partnership(ServerPlayer p, UUID merchant) {
        var root = state(p);
        if (!root.contains("caravanPartners")) root.put("caravanPartners", new CompoundTag());
        var all = root.getCompound("caravanPartners");
        String id = merchant.toString();
        if (!all.contains(id)) all.put(id, new CompoundTag());
        return all.getCompound(id);
    }
}
