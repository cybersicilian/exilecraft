package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/**
 * Trade's perks at a townsperson's counter (#2421), asked by the service gate (Commons' {@code TownspersonEntity}):
 * <ul>
 *   <li><b>Beloved</b>: no townsperson refuses you for how they feel about you (the liking gates); a shop short of
 *       stock or an errand still undone is another matter.</li>
 *   <li><b>Persuade</b>: once a day, any refusal is talked into a yes; that townsperson serves you until the next
 *       day.</li>
 * </ul>
 */
public final class TradePerks {
    public static final String BELOVED = "trade.beloved", PERSUADE = "trade.persuade";
    static final long DAY = 24000;
    private static final String PERSUADED = "exile_persuaded";

    private TradePerks() {}

    /**
     * Whether a refusal from townsperson {@code person} is set aside for {@code p}. {@code liking} is true when the refusal
     * is about how they feel about the player.
     */
    public static boolean waives(ServerPlayer p, UUID person, boolean liking) {
        if (!NicheActs.real(p)) return false;
        if (liking && ExileSkills.has(p, BELOVED)) return true;
        if (!ExileSkills.has(p, PERSUADE)) return false;
        CompoundTag root = p.getPersistentData();
        CompoundTag talked = root.getCompound(PERSUADED);
        long now = p.level().getGameTime();
        String key = person.toString();
        if (talked.contains(key) && now < talked.getLong(key)) return true;
        if (!NicheActs.rationed(p, "persuade", (int) DAY)) return false;
        talked.putLong(key, now + DAY);
        root.put(PERSUADED, talked);
        return true;
    }
}
