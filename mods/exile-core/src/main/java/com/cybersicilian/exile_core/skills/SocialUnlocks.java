package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Social's fixed unlocks and its Warm Welcome (#2104, docs/progression/skills-niche-11.md). The XP and the flat bonus are
 * {@link Social}'s; the field perks are {@code SocialFieldPerks} and {@code AlongsidePerks}.
 * <ul>
 *   <li>20 <b>Headcount</b>: party members' health shows over their figures on the compass bar ({@link Social#headcount},
 *       sent in {@code company.FellowEvents}' marks).</li>
 *   <li>45 <b>Shared Plate</b>: a meal you eat with a party member within 16 blocks gives them a quarter of its calories.</li>
 *   <li>70 <b>Second Wind</b>: when a party member within 32 blocks goes down, your stamina fills.</li>
 *   <li>99 <b>Old Friends</b>: a party member you've spent ten hours near keeps your Social bonus wherever they are.</li>
 *   <li><b>Warm Welcome</b> (perk): someone who joins your party gets the places on your map, charted (Exile Wilderness
 *       listens, {@link #onWelcome}).</li>
 * </ul>
 */
public final class SocialUnlocks {
    public static final String WARM_WELCOME = "social.warm_welcome";
    public static final int SHARED_PLATE = 45, SECOND_WIND = 70, OLD_FRIENDS = 99;
    static final double PLATE_SHARE = 0.25, PLATE_NEAR = 16, WIND_NEAR = 32;
    /** Ten hours together, in game ticks, counted a step at a time while within the party's share range. */
    static final long TOGETHER = 10L * 60 * 60 * 20;
    static final int STEP = 400;
    /** On the body: per own character, the ticks spent near each other character. */
    static final String TOGETHER_KEY = "exile_social_together";
    private static final List<BiConsumer<ServerPlayer, ServerPlayer>> WELCOMES = new CopyOnWriteArrayList<>();

    private SocialUnlocks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SocialUnlocks::onDeath);
        NeoForge.EVENT_BUS.addListener(SocialUnlocks::onTick);
    }

    // ---- Warm Welcome ----------------------------------------------------------------------------------------------

    /** Warm Welcome: {@code share} gives a joiner (second) what the host (first) has on their map. */
    public static void onWelcome(BiConsumer<ServerPlayer, ServerPlayer> share) { WELCOMES.add(share); }

    /** {@code joiner} came into a party whose awake members are {@code party}: each host with Warm Welcome shares. */
    public static void welcome(ServerPlayer joiner, List<ServerPlayer> party) {
        for (ServerPlayer host : party) {
            if (host == joiner || !NicheActs.real(host) || !ExileSkills.has(host, WARM_WELCOME)) continue;
            for (BiConsumer<ServerPlayer, ServerPlayer> w : WELCOMES) w.accept(host, joiner);
        }
    }

    // ---- Shared Plate ----------------------------------------------------------------------------------------------

    /** Shared Plate: {@code eater} ate a meal of {@code calories}; party members near get a quarter of it. */
    public static void sharedPlate(ServerPlayer eater, int calories) {
        if (calories <= 0 || !NicheActs.real(eater) || ExileSkills.level(eater, Social.SKILL) < SHARED_PLATE) return;
        for (ServerPlayer o : Fellows.partyNear(eater, eater.position(), PLATE_NEAR)) {
            if (o != eater) ExileXp.of(o).calories().eat(calories * PLATE_SHARE);
        }
    }

    // ---- Second Wind -----------------------------------------------------------------------------------------------

    /** After Never Alone has had its say: a party member who still goes down fills the stamina of those near with it. */
    private static void onDeath(LivingDeathEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer down)) return;
        for (ServerPlayer o : Fellows.partyNear(down, down.position(), WIND_NEAR)) {
            if (o != down && o.isAlive() && NicheActs.real(o) && ExileSkills.level(o, Social.SKILL) >= SECOND_WIND) Stamina.refill(o);
        }
    }

    // ---- Old Friends -----------------------------------------------------------------------------------------------

    /** Counts time spent near party members, a step at a time, up to the ten hours Old Friends needs. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % STEP != 0 || !NicheActs.real(p)) return;
        List<ServerPlayer> near = Social.fellowsNear(p);
        if (near.isEmpty()) return;
        CompoundTag all = p.getPersistentData().getCompound(TOGETHER_KEY);
        String me = Characters.id(p).toString();
        CompoundTag mine = all.getCompound(me);
        for (ServerPlayer o : near) {
            String them = Characters.id(o).toString();
            mine.putLong(them, Math.min(TOGETHER, mine.getLong(them) + STEP));
        }
        all.put(me, mine);
        p.getPersistentData().put(TOGETHER_KEY, all);
    }

    /** Old Friends: whether {@code friend} keeps {@code holder}'s Social bonus away from them (Social 99, ten hours near). */
    public static boolean oldFriends(ServerPlayer holder, ServerPlayer friend) {
        if (ExileSkills.level(holder, Social.SKILL) < OLD_FRIENDS) return false;
        CompoundTag mine = holder.getPersistentData().getCompound(TOGETHER_KEY).getCompound(Characters.id(holder).toString());
        return mine.getLong(Characters.id(friend).toString()) >= TOGETHER;
    }
}
