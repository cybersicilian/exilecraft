package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Trade's perks with townsfolk (#2421). The refusals are asked by the service gate (Commons' {@code TownspersonEntity}),
 * the greeting by Commons' first impression ({@code TownFolk}):
 * <ul>
 *   <li><b>Warm Greeting</b>: a townsperson you have never dealt with starts one regard level warmer toward you
 *       (neutral strangers start friendly), while you are awake in the world ({@link #greeting}).</li>
 *   <li><b>Beloved</b>: no townsperson refuses you for how they feel about you (the liking gates); a shop short of
 *       stock or an errand still undone is another matter.</li>
 *   <li><b>Persuade</b>: once a day, any refusal is talked into a yes; that townsperson serves you until the next
 *       day.</li>
 * </ul>
 */
public final class TradePerks {
    public static final String BELOVED = "trade.beloved", PERSUADE = "trade.persuade", WARM_GREETING = "trade.warm_greeting";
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

    /**
     * Warm Greeting: a first impression {@code felt} (from prejudice and kinship) raised to the next regard level's floor
     * when {@code character} is awake and holds the perk; unchanged otherwise, so it is also where the feeling fades back.
     */
    public static int greeting(@Nullable MinecraftServer server, UUID character, int felt) {
        ServerPlayer p = server == null ? null : Characters.awake(server, character);
        if (p == null || !ExileSkills.has(p, WARM_GREETING)) return felt;
        Regard.Level[] levels = Regard.Level.values();
        int next = Regard.level(felt).ordinal() + 1;
        return next < levels.length ? Math.max(felt, levels[next].from) : felt;
    }
}
