package com.cybersicilian.exile_core.skills;

import java.util.*;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.SleeperRegister;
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
import com.cybersicilian.exile_core.purse.BeadText;
import static com.cybersicilian.exile_core.skills.FieldSociety.*;

public final class FeatTown {
    private record News(String text, long expires) {}
    private static final Map<ServerLevel, Map<String, News>> news = new WeakHashMap<>();

    static void init() {
        ServerPerkTicks.add(e -> {
            var p = (ServerPlayer) e.getEntity();
            StallTrial.tick(p);
            tick(p);
        });
        NeoForge.EVENT_BUS.addListener(FeatTown::peace);
        act("wet_blanket", "Smother flames on yourself and nearby people.",
                c -> !active(c.p, "fireBlanket") && (c.p.isOnFire() || !nearbyBurning(c.p).isEmpty()), c -> {
                    if (c.p.isOnFire()) smother(c.p);
                    nearbyBurning(c.p).forEach(FeatTown::smother);
                    return c.buff("fireBlanket", 600);
                });
        act("haggler_s_ear", "Listen to a merchant’s first quote.",
                c -> c.mob instanceof Merchant, c -> quote(c, false));
        act("name_keeper", "Learn a name, or recall names with an empty hand.", c -> c.town() || c.h.isEmpty(), c -> {
            if (c.town()) {
                remember(c.p, c.mob);
                pin(c.p, "contact", c.mob.blockPosition());
                return c.say(label(c.mob));
            }
            if (c.p.isShiftKeyDown() && pin(c.p, "contact") != null)
                return guide(c.p, pin(c.p, "contact"));
            var names = names(c.p);
            if (names.isEmpty()) return false;
            var sorted = new ArrayList<>(names.getAllKeys());
            sorted.sort(String.CASE_INSENSITIVE_ORDER);
            int from = Math.floorMod(c.data.getInt("namePage"), sorted.size());
            int end = Math.min(from + 60, sorted.size());
            com.cybersicilian.exile_core.cue.Words.read(c.p, sorted.subList(from, end).stream()
                    .map(net.minecraft.network.chat.Component::literal).toList());
            c.data.putInt("namePage", end == sorted.size() ? 0 : end);
            return true;
        });
        act("gossip_proof", "Clear the air with a resident who dislikes you.",
                c -> speaker(c) && host.story(c.p, c.mob, "standing").startsWith("-"), c -> {
                    if (active(c.p, "reconcile") || !host.favour(c.p, c.mob, 1)) return false;
                    start(c.p, "reconcile", 24000);
                    return c.say(label(c.mob) + " · +1");
                });
        act("rumour_mill", "Ask about the nearest town. Hold named paper to send news too.",
                c -> speaker(c), c -> {
                    String report = host.story(c.p, c.mob, "neighbour");
                    if (report.isBlank()) return false;
                    if (!c.h.is(Items.PAPER) || !c.h.has(DataComponents.CUSTOM_NAME)) return c.say(report);
                    String next = host.story(c.p, c.mob, "nextTown");
                    if (next.isBlank())
                        return false;
                    String text = label(c.h);
                    String line = text.substring(0, Math.min(120, text.length()));
                    long lifetime = rumourLife(c.l, line);
                    for (var m : near(c.p, Mob.class, 24))
                        if (village(m)) {
                            state(m).putString("heard", line);
                            start(m, "telling", lifetime);
                        }
                    news.computeIfAbsent(c.l, x -> new HashMap<>()).put(next, new News(line, c.now + lifetime));
                    return c.say(report);
                });
        act("stranger_s_welcome", "Knock at your first door in town.",
                c -> host != null && (c.block && c.s.is(BlockTags.DOORS)
                        || active(c.p, "guestBed") && close(c.p, pin(c.p, "bed"), 2) && night(c.p)), c -> {
                    if (active(c.p, "guestBed") && close(c.p, pin(c.p, "bed"), 2) && night(c.p)
                            && !c.l.getBlockState(pin(c.p, "bed")).is(BlockTags.BEDS)
                            && com.cybersicilian.exile_core.house.RoomUses.sharesRoom(c.l, c.p.blockPosition(), pin(c.p, "bed")))
                        return FeatRest.rest(c, "guest");
                    if (!c.block || !c.s.is(BlockTags.DOORS)) return false;
                    String town = host.story(c.p, null, "town");
                    if (town.isBlank() || c.data.getBoolean("stay:" + town)) return false;
                    BlockPos door = c.s.getOptionalValue(DoorBlock.HALF).orElse(null)
                            == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? c.b.below() : c.b;
                    BlockPos bed = com.cybersicilian.exile_core.house.RoomUses.guestBed(c.l, door);
                    if (bed == null) return false;
                    c.data.putBoolean("stay:" + town, true);
                    start(c.p, "guestBed", 24000 - Math.floorMod(c.l.getDayTime(), 24000L));
                    pin(c.p, "bed", bed);
                    if (!c.l.getBlockState(bed).is(BlockTags.BEDS)) c.say("☾  Alt + Use");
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
        act("good_tipper", "Tip a keeper one garnet bead to reserve the best.",
                c -> speaker(c) && tavern(c) && c.mob instanceof Merchant, c -> {
                    Merchant merchant = (Merchant) c.mob;
                    if (merchant.getTradingPlayer() != null || !KeeperStock.reserve(c.p, c.mob, merchant)) return false;
                    host.favour(c.p, c.mob, 2);
                    return quote(c, false);
                });
        act("regular", "Find your seat after three visits. Use again there to rest.",
                c
                -> tavern(c) && pin(c.p, "seat") != null && close(c.p, pin(c.p, "seat"), 12),
                c -> {
                    if (!close(c.p, pin(c.p, "seat"), 2)) return guide(c.p, pin(c.p, "seat"));
                    if (night(c.p)) return FeatRest.rest(c, "regular");
                    BodyTemperature.dry(c.p);
                    Stamina.refill(c.p);
                    return true;
                });
        act("card_sharp", "Stake a garnet bead on dice, or hold paper or a deck to play high card.", c -> c.town(), c -> {
            if (Purse.free(c.p) || !ready(c.p, "card_sharp", 200) || !Purse.pay(c.p, 1))
                return false;
            boolean cards = c.h.is(Items.PAPER) || c.hand(".*(deck|card).*");
            int mine, theirs;
            if (cards) {
                // High card, two draws for the sharp. Draw without replacement from a standard deck.
                var random = c.p.getRandom();
                int a = random.nextInt(52), b, other;
                do b = random.nextInt(52); while (a == b);
                do other = random.nextInt(52); while (other == a || other == b);
                mine = Math.max(a, b) / 4 + 2;
                theirs = other / 4 + 2;
            } else {
                mine = FeatLuck.roll(c.p, "dice", 6);
                theirs = c.p.getRandom().nextInt(6) + 1;
            }
            boolean win = mine >= theirs;
            if (!cards) FeatLuck.tried(c.p,"dice",win);
            if (win)
                Purse.refund(c.p, 2);
            return c.say(mine + (cards ? " ♠ " : " ⚄ ") + theirs + (win ? " +" : " −") + BeadText.format(1));
        });
        act("evil_eye", "Hold a townsperson’s gaze.",
                c -> speaker(c) && still(c.p) && c.mob.hasLineOfSight(c.p)
                        && (!c.mob.getMainHandItem().isEmpty() || !c.mob.getOffhandItem().isEmpty()), c -> {
                    if (!once(c.p, "evil_eye", 1))
                        return false;
                    for (var hand : net.minecraft.world.InteractionHand.values()) {
                        var carried = c.mob.getItemInHand(hand);
                        if (!carried.isEmpty() && c.mob.spawnAtLocation(carried.copy()) != null)
                            c.mob.setItemInHand(hand, ItemStack.EMPTY);
                    }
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
        act("well_wisher", "Offer a garnet bead at a town well.",
                c -> host != null && c.target == null && well(c),
                c -> {
                    String town = host.story(c.p, null, "town");
                    if (town.isBlank()) return false;
                    for (var m : near(c.p, Mob.class, 32))
                        if (village(m) && town.equals(host.story(c.p, m, "town")) && Purse.pay(c.p, 1)) {
                            host.favour(c.p, m, 1);
                            sound(c.p, SoundEvents.GENERIC_SPLASH, 1);
                            return true;
                        }
                    return false;
                });
    }
    private static List<LivingEntity> nearbyBurning(ServerPlayer p) {
        return near(p, LivingEntity.class, 6).stream().filter(e -> e.isOnFire() && p.hasLineOfSight(e)
                && (e instanceof ServerPlayer q && com.cybersicilian.exile_core.company.Fellows.sameParty(p, q)
                    || e instanceof Mob m && (village(m) || owns(m, p)))).toList();
    }
    private static void smother(LivingEntity e) {
        e.clearFire();
        fx(e, MobEffects.FIRE_RESISTANCE, 100);
    }
    private static boolean well(PerkAction c) {
        if (c.l.getBlockEntity(c.b) instanceof com.cybersicilian.exile_core.world.capture.CaptureBlockEntity capture)
            return capture.kind() == com.cybersicilian.exile_core.world.capture.CaptureKind.WELL && capture.stored() > 0;
        // A built town well has a roof over a filled shaft and a solid rim.
        BlockPos water = ((BlockHitResult) c.p.pick(4, 1, true)).getBlockPos();
        if (!c.l.hasChunkAt(water) || !c.l.getFluidState(water).is(FluidTags.WATER)
                || !c.l.getFluidState(water.below()).is(FluidTags.WATER)) return false;
        boolean roof = false;
        for (int n = 2; n <= 6; ++n) if (c.l.getBlockState(water.above(n)).isSolid()) roof = true;
        if (!roof) return false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int n = 1;
            while (n <= 3 && c.l.hasChunkAt(water.relative(d, n))
                    && c.l.getFluidState(water.relative(d, n)).is(FluidTags.WATER)) n++;
            if (n > 3 || !c.l.hasChunkAt(water.relative(d,n)) || !c.l.getBlockState(water.relative(d,n)).isSolid()) return false;
        }
        return true;
    }
    static boolean quote(PerkAction c, boolean sample) {
        var merchant = (Merchant) c.mob;
        var offers =
                merchant.getOffers().stream().filter(o -> !o.isOutOfStock() && !ShopPrice.buysFromPlayer(o)).toList();
        if (offers.isEmpty())
            return false;
        boolean tipped = KeeperStock.patron(c.p, c.mob);
        var o = tipped ? Collections.max(offers, Comparator.comparingLong(ShopPrice::coins)) : offers.getFirst();
        if (sample) {
            var selected = offers.stream().filter(line -> StallTrial.eligible(c.p, line.getResult())
                    && (c.h.isEmpty() || c.h.is(line.getResult().getItem()))).findFirst().orElse(null);
            if (selected == null || !once(c.p, "sample:" + c.mob.getUUID(), 1)) return false;
            o = selected;
            StallTrial.tryOne(c.p, o.getResult());
        }
        long cost = ShopPrice.coins(o);
        if (cost > 1 && feat(c.p, "haggler_s_ear"))
            start(c.p, "lowerQuote", 400);
        return c.say(label(o.getResult()) + " · " + BeadText.format(cost)
                + (cost > 1 && feat(c.p, "haggler_s_ear") ? " ↓ " + BeadText.format(Math.max(1, cost * 9 / 10)) : ""));
    }
    public static void saw(ServerPlayer p, UUID id) {
        if (feat(p, "honest_face"))
            state(p).putBoolean("seen:" + id, true);
    }
    public static boolean believed(ServerPlayer p) {
        return feat(p, "blank_face") || feat(p, "scar_teller") && scarred(p) && !p.isInvisible();
    }
    public static boolean admitted(ServerPlayer p, Entity guard) {
        return feat(p, "old_soldier") || feat(p, "honest_face") && !state(p).getBoolean("seen:" + guard.getUUID());
    }
    public static boolean anonymous(ServerPlayer p, Entity m) {
        return feat(p, "soot_face") && night(p) && active(p, "soot")
                || m != null && feat(p, "forgettable") && !feat(p, "unforgettable")
                && state(p).getInt("met:" + m.getUUID()) <= 1;
    }
    private static net.minecraft.nbt.CompoundTag names(ServerPlayer p) {
        var d = state(p);
        var names = d.getCompound("introductions");
        if (d.contains("names")) {
            for (String old : d.getString("names").split(" · ")) if (!old.isBlank()) names.putBoolean(old, true);
            d.remove("names");
        }
        d.put("introductions", names);
        return names;
    }
    static void remember(ServerPlayer p, Mob m) {
        names(p).putBoolean(label(m), true);
    }
    private static boolean scarred(ServerPlayer p) {
        var look = p.getData(com.cybersicilian.exile_core.character.Characters.DATA).look();
        return !look.own() && !look.pick("scar").isNone();
    }
    static boolean mentions(String line, String name) {
        return !name.isBlank() && java.util.regex.Pattern.compile("(?iu)(?<![\\p{L}\\p{N}_])"
                + java.util.regex.Pattern.quote(name) + "(?![\\p{L}\\p{N}_])").matcher(line).find();
    }
    static long rumourLife(ServerLevel level, String line) {
        for (ServerPlayer subject : level.getServer().getPlayerList().getPlayers())
            if (Characters.has(subject, "gossip_proof") && (mentions(line, Characters.name(subject)) || mentions(line, label(subject))
                    || mentions(line, subject.getGameProfile().getName())
                    || mentions(line, subject.getDisplayName().getString()))) return 24000;
        return SleeperRegister.get(level.getServer()).protectedSubject(s ->
                Characters.awake(level.getServer(), s.id()) == null && mentions(line, s.name())) ? 24000 : 72000;
    }
    static void peace(LivingChangeTargetEvent e) {
        if (!(e.getEntity() instanceof Mob m) || !(e.getNewAboutToBeSetTarget() instanceof Mob other) || !village(m)
                || !village(other) || !(m.level() instanceof ServerLevel))
            return;
        for (var p : near(m, ServerPlayer.class, 10))
            if (feat(p, "peacemaker")) {
                e.setNewAboutToBeSetTarget(null);
                other.setTarget(null);
                m.setLastHurtByMob(null);
                other.setLastHurtByMob(null);
                return;
            }
    }
    private static BlockPos findCounter(ServerPlayer p) {
        var prev = pin(p, "counter");
        if (prev != null && prev.closerThan(p.blockPosition(), 7) && counter(p, prev)) return prev;
        for (var b : BlockPos.withinManhattan(p.blockPosition(), 5, 2, 5))
            if (counter(p, b)) {
                pin(p, "counter", b);
                return b.immutable();
            }
        return null;
    }
    private static boolean counter(ServerPlayer p, BlockPos b) {
        if (!p.level().hasChunkAt(b)) return false;
        var id = name(p.level().getBlockState(b));
        return id.contains("barrel") || id.contains("keg") || id.contains("bar_counter") || id.contains("taproom");
    }
    static void tick(ServerPlayer p) {
        if (p.tickCount % 100 != 0 || host == null)
            return;
        var inbox = news.get(p.serverLevel());
        long now = p.level().getGameTime();
        if (inbox != null)
            inbox.values().removeIf(n -> n.expires <= now);
        if ((inbox == null || inbox.isEmpty())
                && !any(p, "forgettable", "unforgettable", "name_keeper", "good_listener",
                        "gossip_proof", "rumour_mill", "old_friend", "regular", "parting_gift", "scar_teller"))
            return;
        var d = state(p);
        String town = host.story(p, null, "town");
        String previous = d.getString("visiting");
        boolean arrive = !town.equals(previous);
        if (arrive && !previous.isBlank() && feat(p, "parting_gift") && once(p, "parting_gift", 1))
            give(p, new ItemStack(Items.BREAD));
        if (town.isBlank()) {
            d.remove("visiting");
            d.remove("inTavern");
            d.remove("dim:seat");
            return;
        }
        d.putString("visiting", town);
        if (feat(p, "regular")) {
            var anchor = findCounter(p);
            if (anchor == null) {
                d.remove("inTavern");
                d.remove("dim:seat");
            } else {
                String key = town + ":" + p.level().dimension().location() + ":" + anchor.asLong();
                if (!d.getString("inTavern").equals(key)) {
                    d.putString("inTavern", key);
                    String visits = "visits:" + key, seat = "seat:" + key;
                    d.putInt(visits, Math.min(3, d.getInt(visits) + 1));
                    if (d.getInt(visits) == 3) {
                        if (!d.contains(seat)) d.putLong(seat, p.blockPosition().asLong());
                        pin(p, "seat", BlockPos.of(d.getLong(seat)));
                    } else d.remove("dim:seat");
                }
            }
        }
        for (var m : near(p, Mob.class, 10))
            if (village(m)) {
                String key = "met:" + m.getUUID();
                int n = d.getInt(key);
                var seat = feat(p, "regular") ? pin(p, "seat") : null;
                if (seat != null && m.blockPosition().closerThan(seat, 1.5)) flee(m, p);
                if (!ready(p, "greet:" + m.getUUID(), 1200))
                    continue;
                d.putInt(key, n + 1);
                if (feat(p, "unforgettable") && n > 0) {
                    if (once(p, "recognised:" + m.getUUID(), 7)) host.favour(p, m, 1);
                    tell(p, m, label(p) + "!");
                }
                if (feat(p, "good_listener"))
                    tell(p, m, host.story(p, m, "wants"));
                if (inbox != null && inbox.containsKey(town)) {
                    var mail = inbox.get(town);
                    state(m).putString("heard", mail.text);
                    start(m, "telling", mail.expires - now);
                }
                if (active(m, "telling"))
                    tell(p, m, state(m).getString("heard"));
                if (feat(p, "old_friend") && arrive && d.contains("away:" + town)
                        && day(p) - d.getLong("away:" + town) >= 28) {
                    host.favour(p, m, 2);
                    tell(p, m, "Welcome back, " + label(p));
                }
                if (feat(p, "scar_teller") && scarred(p) && m.hasLineOfSight(p) && !p.isInvisible() && once(p, "scars:" + m.getUUID(), 7))
                    host.favour(p, m, 1);
            }
        d.putLong("away:" + town, day(p));
    }
}
