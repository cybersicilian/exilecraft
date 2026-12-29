package com.cybersicilian.exile_core.skills;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile_core.body.BodyTemperature;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import net.minecraft.world.item.trading.Merchant;
import com.cybersicilian.exile_core.shop.ShopPrice;
import com.cybersicilian.exile_core.purse.Purse;
import static com.cybersicilian.exile_core.skills.FieldSociety.*;

public final class FeatTown {
    private record News(String text, long expires) {}
    private static final Map<ServerLevel, Map<String, News>> news = new WeakHashMap<>();

    static void init() {
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        NeoForge.EVENT_BUS.addListener(FeatTown::peace);
        act("haggler_s_ear", "Listen to a merchant’s first quote.",
                c -> c.mob instanceof Merchant, c -> quote(c, false));
        act("name_keeper", "Learn a name, or recall names with an empty hand.", c -> c.town() || c.h.isEmpty(), c -> {
            if (c.town())
                remember(c.p, c.mob);
            return c.say(c.data.getString("names"));
        });
        act("rumour_mill", "Tell a townsperson news from a named paper.",
                c -> speaker(c) && c.h.is(Items.PAPER) && c.h.has(DataComponents.CUSTOM_NAME), c -> {
                    String next = host.story(c.p, c.mob, "nextTown");
                    if (next.isBlank())
                        return false;
                    String line = label(c.h);
                    for (var m : near(c.p, Mob.class, 24))
                        if (village(m))
                            rumour(m, c.p, line);
                    var inbox = news.computeIfAbsent(c.l, x -> new HashMap<>());
                    inbox.put(next,
                            new News(line.substring(0, Math.min(120, line.length())),
                                    c.now + (feat(c.p, "gossip_proof") ? 24000 : 72000)));
                    return c.say(next);
                });
        act("stranger_s_welcome", "Knock at your first door in town.",
                c -> c.block && c.s.is(BlockTags.DOORS) && host != null, c -> {
                    String town = host.story(c.p, null, "town");
                    if (town.isBlank() || c.data.getBoolean("stay:" + town))
                        return false;
                    BlockPos bed = find(c.p, 16, s -> s.is(BlockTags.BEDS));
                    if (bed == null)
                        return false;
                    c.data.putBoolean("stay:" + town, true);
                    start(c.p, "guestBed", 12000);
                    pin(c.p, "bed", bed);
                    return guide(c.p, bed);
                });
        act("hearth_friend", "Rest at a lit hearth.", c -> hearth(c.s), c -> {
            BodyTemperature.dry(c.p);
            BodyTemperature.warmFor(c.p, 2400);
            Stamina.refill(c.p);
            return night(c.p) ? FeatRest.rest(c, "hearth") : true;
        });
        act("free_sample", "Sample one merchant’s wares before buying.",
                c -> c.mob instanceof Merchant, c -> quote(c, true));
        act("good_tipper", "Tip a keeper one copper to reserve the best.",
                c -> speaker(c) && tavern(c) && c.mob instanceof Merchant, c -> {
                    if (((Merchant) c.mob)
                                    .getOffers()
                                    .stream()
                                    .noneMatch(o -> !o.isOutOfStock() && !ShopPrice.buysFromPlayer(o))
                            || !Purse.pay(c.p, 1))
                        return false;
                    host.favour(c.p, c.mob, 2);
                    c.data.putUUID("keeper", c.mob.getUUID());
                    return quote(c, false);
                });
        act("regular", "Return to your usual seat after three visits.",
                c
                -> tavern(c) && pin(c.p, "seat") != null && close(c.p, pin(c.p, "seat"), 12),
                c -> guide(c.p, pin(c.p, "seat")));
        act("card_sharp", "Play dice for a copper.", c -> c.town(), c -> {
            if (Purse.free(c.p) || !ready(c.p, "card_sharp", 200) || !Purse.pay(c.p, 1))
                return false;
            int mine = FeatLuck.roll(c.p, "dice", 6), theirs = c.p.getRandom().nextInt(6) + 1;
            boolean win = mine >= theirs;
            FeatLuck.tried(c.p,"dice",win);
            if (win)
                Purse.refund(c.p, 2);
            return c.say(mine + " ⚄ " + theirs + (win ? " +1" : " −1"));
        });
        act("evil_eye", "Hold a townsperson’s gaze.",
                c -> speaker(c) && still(c.p) && !c.mob.getMainHandItem().isEmpty(), c -> {
                    if (!once(c.p, "evil_eye", 1))
                        return false;
                    c.mob.spawnAtLocation(c.mob.getMainHandItem().split(1));
                    host.favour(c.p, c.mob, -3);
                    return true;
                });
        act("crocodile_tears", "Weep in front of a townsperson.", c -> speaker(c), c -> {
            if (!once(c.p, "crocodile_tears", 1))
                return false;
            sound(c.p, SoundEvents.GHAST_AMBIENT, 2);
            return host.favour(c.p, c.mob, 2);
        });
        act("belly_laugh", "Laugh with the crowd.", c -> host != null, c -> {
            if (!once(c.p, "belly_laugh", 1))
                return false;
            sound(c.p, SoundEvents.VILLAGER_YES, 1.6f);
            for (var m : near(c.p, Mob.class, 12))
                if (village(m))
                    host.favour(c.p, m, 1);
            return true;
        });
        act("tea_leaves", "Read a cup at the bottom of your tea.",
                c -> host != null && c.hand(".*(tea|cup|bowl|glass_bottle).*"), c -> {
                    String t = host.story(c.p, null, "tomorrow");
                    return !t.isBlank() && c.say(t);
                });
        act("palm_reader", "Read a townsperson’s palm.",
                c -> speaker(c), c -> c.say(host.story(c.p, c.mob, "job") + " · " + host.story(c.p, c.mob, "wants")));
        act("well_wisher", "Drop a copper into a town well.",
                c
                -> host != null
                        && (c.at(".*well.*") || !c.l.getFluidState(look(c.p, 4)).isEmpty()
                                || c.s.is(Blocks.WATER_CAULDRON)),
                c -> {
                    for (var m : near(c.p, Mob.class, 32))
                        if (village(m) && !host.story(c.p, m, "town").isBlank() && Purse.pay(c.p, 1)) {
                            host.favour(c.p, m, 1);
                            sound(c.p, SoundEvents.GENERIC_SPLASH, 1);
                            return true;
                        }
                    return false;
                });
    }
    static boolean quote(PerkAction c, boolean sample) {
        var merchant = (Merchant) c.mob;
        var offers =
                merchant.getOffers().stream().filter(o -> !o.isOutOfStock() && !ShopPrice.buysFromPlayer(o)).toList();
        if (offers.isEmpty())
            return false;
        boolean tipped = c.data.hasUUID("keeper") && c.mob.getUUID().equals(c.data.getUUID("keeper"));
        var o = tipped ? Collections.max(offers, Comparator.comparingLong(ShopPrice::coins)) : offers.getFirst();
        if (sample) {
            if (!once(c.p, "sample:" + c.mob.getUUID(), 1))
                return false;
            if (o.getResult().has(DataComponents.FOOD))
                c.p.getFoodData().eat(1, .1f);
            else {
                fx(c.p, MobEffects.DIG_SPEED, 100);
                return c.say(FieldWays.compare(o.getResult()).getString());
            }
        }
        long cost = ShopPrice.coins(o);
        if (tipped)
            start(c.p, "keeperDeal", 400);
        if (cost > 1 && feat(c.p, "haggler_s_ear"))
            start(c.p, "lowerQuote", 400);
        return c.say(label(o.getResult()) + " · " + cost
                + (cost > 1 && feat(c.p, "haggler_s_ear") ? " ↓ " + Math.max(1, cost * 9 / 10) : ""));
    }
    public static void saw(ServerPlayer p, UUID id) {
        if (feat(p, "honest_face"))
            state(p).putBoolean("seen:" + id, true);
    }
    public static boolean believed(ServerPlayer p) {
        return feat(p, "blank_face") || feat(p, "scar_teller") && p.getHealth() < p.getMaxHealth();
    }
    public static boolean admitted(ServerPlayer p, Entity guard) {
        return feat(p, "old_soldier") || feat(p, "honest_face") && !state(p).getBoolean("seen:" + guard.getUUID());
    }
    public static boolean anonymous(ServerPlayer p, Entity m) {
        return feat(p, "soot_face") && night(p) && active(p, "soot")
                || m != null && feat(p, "forgettable") && !feat(p, "unforgettable")
                && state(p).getInt("met:" + m.getUUID()) <= 1;
    }
    static void remember(ServerPlayer p, Mob m) {
        String old = state(p).getString("names");
        if (old.length() < 8192 && !Arrays.asList(old.split(" · ")).contains(label(m)))
            state(p).putString("names", old.isBlank() ? label(m) : old + " · " + label(m));
    }
    static void rumour(Mob m, ServerPlayer p, String text) {
        state(m).putString("heard", text.substring(0, Math.min(120, text.length())));
        start(m, "telling", feat(p, "gossip_proof") ? 24000 : 72000);
    }
    static void peace(LivingChangeTargetEvent e) {
        if (!(e.getEntity() instanceof Mob m) || !(e.getNewAboutToBeSetTarget() instanceof Mob other) || !village(m)
                || !village(other) || !(m.level() instanceof ServerLevel))
            return;
        for (var p : near(m, ServerPlayer.class, 10))
            if (any(p, "peacemaker", "wet_blanket")) {
                e.setNewAboutToBeSetTarget(null);
                other.setTarget(null);
                m.setLastHurtByMob(null);
                other.setLastHurtByMob(null);
                return;
            }
    }
    static void tick(ServerPlayer p) {
        if (p.tickCount % 100 != 0 || host == null)
            return;
        var inbox = news.get(p.serverLevel());
        long now = p.level().getGameTime();
        if (inbox != null)
            inbox.values().removeIf(n -> n.expires <= now);
        if ((inbox == null || inbox.isEmpty())
                && !any(p, "forgettable", "unforgettable", "name_keeper", "peacemaker", "wet_blanket", "good_listener",
                        "gossip_proof", "rumour_mill", "old_friend", "regular", "parting_gift", "scar_teller"))
            return;
        var d = state(p);
        String town = host.story(p, null, "town");
        if (town.isBlank()) {
            if (!d.getString("visiting").isBlank() && feat(p, "parting_gift") && once(p, "parting_gift", 1))
                give(p, new ItemStack(Items.BREAD));
            d.remove("visiting");
            d.remove("inTavern");
            return;
        }
        boolean arrive = !town.equals(d.getString("visiting"));
        d.putString("visiting", town);
        if (feat(p, "regular")) {
            if (!tavern(new PerkAction(p)))
                d.remove("inTavern");
            else if (!d.getBoolean("inTavern")) {
                String key = "visits:" + town;
                d.putBoolean("inTavern", true);
                d.putInt(key, d.getInt(key) + 1);
                if (d.getInt(key) >= 3)
                    pin(p, "seat", p.blockPosition());
            }
        }
        for (var m : near(p, Mob.class, 10))
            if (village(m)) {
                String key = "met:" + m.getUUID();
                int n = d.getInt(key);
                if (!ready(p, "greet:" + m.getUUID(), 1200))
                    continue;
                d.putInt(key, n + 1);
                if (feat(p, "name_keeper"))
                    remember(p, m);
                if (feat(p, "unforgettable") && n > 0)
                    tell(p, m, label(p) + "!");
                if (feat(p, "good_listener"))
                    tell(p, m, host.story(p, m, "wants"));
                if (inbox != null && inbox.containsKey(town)) {
                    var mail = inbox.get(town);
                    state(m).putString("heard", mail.text);
                    start(m, "telling", mail.expires - now);
                }
                if (feat(p, "regular") && pin(p, "seat") != null && m.blockPosition().closerThan(pin(p, "seat"), 1.5))
                    flee(m, p);
                if (active(m, "telling"))
                    tell(p, m, state(m).getString("heard"));
                if (feat(p, "old_friend") && arrive && d.contains("away:" + town)
                        && day(p) - d.getLong("away:" + town) >= 28) {
                    host.favour(p, m, 2);
                    tell(p, m, "Welcome back, " + label(p));
                }
                if (feat(p, "scar_teller") && p.getHealth() < p.getMaxHealth() && once(p, "scars:" + m.getUUID(), 7))
                    host.favour(p, m, 1);
            }
        d.putLong("away:" + town, day(p));
    }
}
