package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile.rules.spellcraft.Circles;
import com.cybersicilian.exile.rules.spellcraft.Deck;
import com.cybersicilian.exile.rules.spellcraft.DeckCard;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile.rules.spellcraft.Shot;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The deck runtime (docs/progression/spellcraft.md, Cards and decks; #552): reads the cards laid along a wand, lets
 * {@link Deck} decide what one cast sends out, checks its circle against Channeling, spends found cards' charges, and
 * walks the {@link Shot} tree, handing each payload to its mod's {@link CardSource} with the right {@link Origin}.
 * Projectiles a payload spawns are caught as they join the level, moved to the origin, and followed by {@link Follows}
 * for Trigger, Timer and Expiry, and by {@link Logic} for Branch, Seek and Repeat. Mod-agnostic: Iron's and Ars plug in through {@link #source}.
 */
public final class DeckRuntime {
    private DeckRuntime() {}

    private static final List<CardSource> SOURCES = new CopyOnWriteArrayList<>();
    /** How wide a fan spreads, in degrees, from its first card to its last. */
    private static final float FAN_DEGREES = 30;

    /** The test wand: six slots, one card per cast, a short delay, a full burn and no school (Building order 3). */
    public static final Vessel.Stats TEST_WAND = new Vessel.Stats(new Vessel.Crystal(6, 1, Set.of()),
            new Vessel.Shaft(8, 0), new Vessel.Binding(20, 1f), false, false);

    public static void init() {
        NeoForge.EVENT_BUS.addListener(DeckRuntime::joined);
        NeoForge.EVENT_BUS.addListener((PlayLevelSoundEvent.AtPosition e) -> hush(e));
        NeoForge.EVENT_BUS.addListener((PlayLevelSoundEvent.AtEntity e) -> hush(e));
        Follows.init();
        Logic.init();
        LogicCardWriting.init();
        CardRefill.init();
        WandUnravel.init();
    }

    /** A mod's payload cards (compat/irons, compat/ars). */
    public static void source(CardSource s) { SOURCES.add(s); }

    // ------------------------------------------------------------------ reading cards

    /** What the rules see of a stack: a deck card, a logic card, a mod's payload card, or nothing. */
    public static Optional<Card> card(ItemStack s) {
        DeckCard kind = s.get(DeckItems.KIND.get());
        if (kind != null) return Optional.of(kind);
        LogicCard logic = s.get(DeckItems.LOGIC.get());
        if (logic != null) return Optional.of(logic);
        for (CardSource src : SOURCES) {
            Optional<Card.Payload> p = src.read(s);
            if (p.isPresent()) return Optional.of(p.get());
        }
        return Optional.empty();
    }

    /** Whether a stack is a found card (it has charges); a deck card or a card written from known words isn't. */
    public static boolean found(ItemStack s) {
        return sourceOf(s).map(src -> src.found(s)).orElse(false);
    }

    /** Whether a stack is a found card for {@code holder}: a card of words they have learned has no charges (#3041). */
    public static boolean found(ServerPlayer holder, ItemStack s) {
        return sourceOf(s).map(src -> src.found(holder, s)).orElse(false);
    }

    /** The words on {@code card} that {@code p} doesn't know yet, by id (#3042); empty for a deck or logic card. */
    public static List<String> unknown(ServerPlayer p, ItemStack card) {
        return sourceOf(card).map(src -> src.unknown(p, card)).orElse(List.of());
    }

    /** Puts the words on {@code card} on {@code p}'s known lists, through its mod's source (#3042). */
    public static void teach(ServerPlayer p, ItemStack card) {
        sourceOf(card).ifPresent(src -> src.teach(p, card));
    }

    private static Optional<CardSource> sourceOf(ItemStack s) {
        for (CardSource src : SOURCES) if (src.read(s).isPresent()) return Optional.of(src);
        return Optional.empty();
    }

    /** A wand's cards as laid, each payload tied back to its stack (by identity: two equal cards stay two). */
    record Laid(List<Card> cards, Map<Card.Payload, ItemStack> stacks, List<ItemStack> all) {
        static Laid of(List<ItemStack> stacks) {
            List<Card> cards = new ArrayList<>();
            Map<Card.Payload, ItemStack> by = new IdentityHashMap<>();
            for (ItemStack s : stacks) card(s).ifPresent(c -> {
                cards.add(c);
                if (c instanceof Card.Payload p) by.put(p, s);
            });
            return new Laid(cards, by, stacks);
        }
    }

    /** The cards on a wand, in order. */
    public static List<ItemStack> cards(ItemStack wand) {
        List<ItemStack> out = new ArrayList<>();
        wand.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemsCopy().forEach(out::add);
        return out;
    }

    /**
     * A found wand's deck (#2403): up to {@code count} cards rolled from the mods' sources at the act's rarity
     * ({@link Vessel#foundRarity}), each kept only where {@code wand} would accept it laid there ({@link Vessel#accepts}),
     * so a school crystal holds only its school's spells. May come back short, or empty with no source loaded.
     */
    public static List<ItemStack> roll(Vessel.Stats wand, int act, net.minecraft.util.RandomSource random, int count) {
        List<ItemStack> out = new ArrayList<>();
        List<Card> laid = new ArrayList<>();
        for (int tries = 0; out.size() < count && tries < count * 8 && !SOURCES.isEmpty(); tries++) {
            Optional<ItemStack> s = SOURCES.get(random.nextInt(SOURCES.size())).roll(random, Vessel.foundRarity(act));
            Optional<Card> c = s.flatMap(DeckRuntime::card);
            if (c.isEmpty() || Vessel.accepts(wand, laid, c.get(), act, false).isPresent()) continue;
            laid.add(c.get());
            out.add(s.get());
        }
        return out;
    }

    /** Lays {@code cards} on {@code wand}, in order, replacing what was there. */
    public static void store(ItemStack wand, List<ItemStack> cards) {
        wand.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(cards));
    }

    // ------------------------------------------------------------------ one cast

    /** What a use of the wand did. */
    public enum Outcome { CAST, EMPTY, BEYOND }

    /** The outcome, how many payloads went off now (follow-ups go off later), and whether the wand now recharges. */
    public record Played(Outcome outcome, int fired, boolean recharge) {}

    /**
     * A vessel item's use (the test wand, Exile Tinkers' wand and staff): plays the next cast of the held vessel's
     * deck, then cools the item down for its shaft's cast delay, or its binding's recharge when the deck ran out.
     */
    public static InteractionResultHolder<ItemStack> use(Player player, InteractionHand hand, Vessel.Stats stats) {
        return use(player, hand, stats, 0);
    }

    /**
     * As {@link #use(Player, InteractionHand, Vessel.Stats)}, with {@code empowered} free Empowered levels on every card
     * of the cast: a staff let go after charging (#2399, {@link Vessel#chargeLevels}).
     */
    public static InteractionResultHolder<ItemStack> use(Player player, InteractionHand hand, Vessel.Stats stats, int empowered) {
        ItemStack vessel = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(vessel.getItem())) return InteractionResultHolder.fail(vessel);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(vessel);
        if (sp.isShiftKeyDown() && com.cybersicilian.exile_core.skills.ExileSkills.has(sp, CUT_THE_DECK)) return cutTheDeck(sp, vessel);
        Played r = play(sp, vessel, stats, empowered);
        if (r.outcome() == Outcome.BEYOND) return InteractionResultHolder.fail(vessel);
        player.getCooldowns().addCooldown(vessel.getItem(),
                r.recharge() ? stats.binding().recharge() : stats.shaft().castDelay());
        return InteractionResultHolder.consume(vessel);
    }

    /** One use of {@code wand} by {@code p}: draws, gates, pays charges, fires, and moves the deck on. */
    public static Played play(ServerPlayer p, ItemStack wand, Vessel.Stats stats) {
        return play(p, wand, stats, 0);
    }

    /** One use, its cards {@code empowered} levels up for free (a charged staff). */
    public static Played play(ServerPlayer p, ItemStack wand, Vessel.Stats stats, int empowered) {
        List<ItemStack> stacks = cards(wand);
        Laid laid = Laid.of(stacks);
        DeckItems.State st = wand.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP);
        Deck.Cast cast = Vessel.deck(stats, laid.cards(), Optional.empty(), st.seed()).at(st.cursor(), st.cycle()).cast();
        Deck after = cast.after();
        wand.set(DeckItems.STATE.get(), new DeckItems.State(after.cursor(), after.cycle(), st.seed()));
        if (cast.shot().isEmpty()) return new Played(Outcome.EMPTY, 0, cast.recharge());
        Shot shot = cast.shot().get();
        if (!CircleGate.mayCast(p, Circles.ofShot(shot))) {
            wand.set(DeckItems.STATE.get(), st);
            return new Played(Outcome.BEYOND, 0, false);
        }
        Set<Card.Payload> spent = spendCharges(p, laid, shot);
        store(wand, stacks);
        Cast c = new Cast(p, laid, spent, stats.binding().burn(), stats.shaft().spread(), Math.max(0, empowered));
        int fired = walk(c, shot, Origin.caster(p), 1f).size();
        // Reprise: the cast that empties the deck goes off a second time, free.
        if (cast.recharge() && com.cybersicilian.exile_core.skills.ExileSkills.has(p, REPRISE)) fired += walk(c, shot, Origin.caster(p), 1f).size();
        return new Played(Outcome.CAST, fired, cast.recharge());
    }

    /**
     * One card cast on its own from the caster's eyes, in full: a tome's page (#735, {@link Tomes}). The circle gate
     * and a found card's charges hold as they do on a wand; there is no deck, so no deck or logic card can be a page.
     * Returns whether it went off (false: not a payload card, beyond the caster's circle, spent, or it fizzled).
     */
    public static boolean page(ServerPlayer p, ItemStack card) {
        return page(p, card, 1, 0);
    }

    /** The same charge and circle checks as a tome page, spread over a bounded arc. */
    public static boolean page(ServerPlayer p, ItemStack card, int rays, int degrees) {
        if (rays < 1 || rays > 8 || degrees < 0 || degrees > 360) return false;
        if (!(card(card).orElse(null) instanceof Card.Payload)) return false;
        Laid laid = Laid.of(List.of(card));
        Shot shot = new Shot.Leaf((Card.Payload) laid.cards().get(0));
        if (!CircleGate.mayCast(p, Circles.ofShot(shot))) return false;
        Set<Card.Payload> spent = spendCharges(p, laid, shot);
        if (!spent.isEmpty()) return false;
        int before = fizzles;
        Cast cast = new Cast(p, laid, spent, 1f, 0f, 0);
        Origin eye = Origin.caster(p);
        for (int i = 0; i < rays; i++) {
            double yaw = rays == 1 ? 0 : degrees == 360 ? 360.0 * i / rays : degrees * (i / (rays - 1.0) - 0.5);
            Origin from = yaw == 0 ? eye : Origin.at(eye.pos(), eye.dir().yRot((float)Math.toRadians(yaw)), Optional.empty());
            walk(cast, shot, from, 1f / rays);
        }
        return fizzles - before < rays;
    }

    /** Channeling's Grand Deck (#2421): a staff let go at its full charge plays every cast left in its deck at once. */
    public static final String GRAND_DECK = "channeling.grand_deck";
    static final int MOST_CASTS = 32;

    /** Grand Deck: plays cast after cast until the deck runs out (or a cast is beyond the caster), then recharges. */
    public static void playAll(ServerPlayer p, InteractionHand hand, Vessel.Stats stats, int empowered) {
        ItemStack vessel = p.getItemInHand(hand);
        if (p.getCooldowns().isOnCooldown(vessel.getItem())) return;
        for (int i = 0; i < MOST_CASTS; i++) {
            Played r = play(p, vessel, stats, empowered);
            if (r.outcome() != Outcome.CAST || r.recharge()) break;
        }
        p.getCooldowns().addCooldown(vessel.getItem(), stats.binding().recharge());
    }

    /** Channeling's Spellwright perks read here: Cut the Deck (sneak-use) and Reprise (the last cast again, free). */
    public static final String CUT_THE_DECK = "channeling.cut_the_deck", REPRISE = "channeling.reprise";

    /** Cut the Deck: a sneak-use turns the wand's deck back to its first card, without casting. */
    private static InteractionResultHolder<ItemStack> cutTheDeck(ServerPlayer p, ItemStack wand) {
        DeckItems.State st = wand.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP);
        wand.set(DeckItems.STATE.get(), new DeckItems.State(0, st.cycle(), st.seed()));
        p.getCooldowns().addCooldown(wand.getItem(), 10);
        p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.2F);
        return InteractionResultHolder.consume(wand);
    }

    /**
     * One cast in flight: who, the cards, the found cards that had no charge left, and the vessel's burn (the share of
     * each card's Resonance it costs) and spread (degrees off true, each shot). Follow-ups keep both: a Trigger's
     * card costs what its wand's binding says, however late it goes off, and keeps a charged staff's free Empowered levels.
     */
    record Cast(ServerPlayer caster, Laid laid, Set<Card.Payload> spent, float burn, float spread, int empowered) {}

    /** Takes a charge from every found card in the shot; returns the ones that had none left (they fizzle). */
    private static Set<Card.Payload> spendCharges(ServerPlayer p, Laid laid, Shot shot) {
        Set<Card.Payload> spent = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Card.Payload c : shot.payloads()) {
            ItemStack s = laid.stacks().get(c);
            if (s == null || sourceOf(s).map(src -> !src.found(p, s)).orElse(true)) continue;
            Casting.Charges ch = s.getOrDefault(DeckItems.CHARGES.get(), Casting.foundCharges(c.circle()));
            if (ch.spent()) {
                spent.add(c);
            } else {
                s.set(DeckItems.CHARGES.get(), ch.use());
            }
        }
        if (!spent.isEmpty()) Cue.no(p, Why.EMPTY);   // a spent card fizzles in the hand: the knock, no words
        return spent;
    }

    // ------------------------------------------------------------------ walking a shot

    /** Quiet Casting: a caster with it walks every shot (follow-ups too) with the sounds it makes left unplayed. */
    public static final String QUIET_CASTING = "channeling.quiet_casting";
    /** Above zero while a quiet caster's shot is being walked; casts run on the server thread, start to end. */
    private static int quiet;

    /** Drops a sound made while a quiet cast is walked: the cast, its payloads' own cast sounds, the shots leaving. */
    private static void hush(PlayLevelSoundEvent e) {
        if (quiet > 0) e.setCanceled(true);
    }

    /** Sends {@code shot} out from {@code from}; returns every projectile it spawned now. */
    static List<Projectile> walk(Cast c, Shot shot, Origin from, float strength) {
        boolean hushed = quiet > 0 || com.cybersicilian.exile_core.skills.ExileSkills.has(c.caster(), QUIET_CASTING);
        if (hushed) quiet++;
        try {
            return walkShot(c, shot, from, strength);
        } finally {
            if (hushed) quiet--;
        }
    }

    private static List<Projectile> walkShot(Cast c, Shot shot, Origin from, float strength) {
        List<Projectile> out = new ArrayList<>();
        switch (shot) {
            case Shot.Leaf l -> {
                ItemStack s = c.laid().stacks().get(l.card());
                if (s != null && !c.spent().contains(l.card())) out.addAll(fire(c, s, spread(c, from), strength));
            }
            case Shot.Together t -> t.shots().forEach(x -> out.addAll(walk(c, x, from, strength)));
            case Shot.Fanned f -> {
                List<Shot> parts = f.shot() instanceof Shot.Together t ? t.shots() : List.of(f.shot());
                for (int i = 0; i < parts.size(); i++) {
                    float deg = parts.size() == 1 ? 0 : -FAN_DEGREES / 2 + FAN_DEGREES * i / (parts.size() - 1);
                    out.addAll(walk(c, parts.get(i), from.aimed(from.dir().yRot((float) Math.toRadians(deg))), strength));
                }
            }
            case Shot.Divided d -> {
                for (int i = 0; i < d.times(); i++) out.addAll(walk(c, d.shot(), from, strength / d.times()));
            }
            case Shot.Follow f -> {
                List<Projectile> carried = walk(c, f.carrier(), from, strength);
                out.addAll(carried);
                Follows.track(c, carried.isEmpty() ? null : carried.get(0), f.when(), f.then(), from, strength);
            }
            case Shot.Branch b -> out.addAll(Logic.branch(c, b, from, strength));
            case Shot.Seek k -> out.addAll(Logic.seek(c, k, from, strength));
            case Shot.Repeat r -> out.addAll(Logic.repeat(c, r, from, strength));
        }
        return out;
    }

    // ------------------------------------------------------------------ firing one card

    /** Projectiles that join the level while a card is being fired. Server thread only. */
    private static List<Projectile> catching;
    private static ServerPlayer catchingFor;
    /** A divided cast's strength, for its spells' damage: on projectiles it spawned, and while it is being fired. */
    private static final Map<Entity, Float> STRENGTH = new WeakHashMap<>();
    private static float firing = 1f;
    /** The burn of the vessel whose card is being fired, 1 when none is. */
    private static float burning = 1f;
    /** The free Empowered levels of the cast whose card is being fired (a charged staff), 0 when none. */
    private static int empowering;
    /** How many cards have fizzled since the server started: a Repeat stops when one of its plays fizzles. */
    private static int fizzles;

    static int fizzles() { return fizzles; }

    /** {@code from} turned a random amount within the vessel's spread, each way: a shaft's aim, shot by shot. */
    private static Origin spread(Cast c, Origin from) {
        if (c.spread() <= 0) return from;
        var rnd = c.caster().getRandom();
        float yaw = (float) Math.toRadians((rnd.nextFloat() * 2 - 1) * c.spread());
        float pitch = (float) Math.toRadians((rnd.nextFloat() * 2 - 1) * c.spread());
        return from.aimed(from.dir().xRot(pitch).yRot(yaw).normalize());
    }

    private static List<Projectile> fire(Cast c, ItemStack card, Origin from, float strength) {
        ServerPlayer p = c.caster();
        Optional<CardSource> src = sourceOf(card);
        if (src.isEmpty()) return List.of();
        List<Projectile> caught = new ArrayList<>();
        List<Projectile> outerCatch = catching;
        ServerPlayer outerFor = catchingFor;
        float outerStrength = firing;
        float outerBurn = burning;
        int outerEmpowered = empowering;
        catching = caught;
        catchingFor = p;
        firing = strength;
        burning = c.burn();
        empowering = c.empowered();
        // A source that casts from the caster's eyes (Iron's) goes off at another point with the caster stood in there.
        StandIn back = !from.atCaster() && !src.get().placesItself() ? StandIn.at(p, from) : null;
        try {
            if (!src.get().fire(p, card, from)) fizzles++;
        } finally {
            if (back != null) back.restore(p);
            catching = outerCatch;
            catchingFor = outerFor;
            firing = outerStrength;
            burning = outerBurn;
            empowering = outerEmpowered;
        }
        if (!from.atCaster() && back == null) relocate(caught, Origin.caster(p), from);
        if (strength != 1f) caught.forEach(pr -> STRENGTH.put(pr, strength));
        if (from.atCaster() && !caught.isEmpty() && com.cybersicilian.exile_core.skills.ExileSkills.has(p, CLOSE_QUARTERS)) closeQuarters(p, caught);
        return caught;
    }

    /** Channeling's Close Quarters (#2421): a spell cast at a foe within 3 blocks can't miss. */
    public static final String CLOSE_QUARTERS = "channeling.close_quarters";
    static final double CLOSE = 3, CLOSE_DOT = 0.5;

    /** Turns every shot of the cast straight at the nearest hostile within 3 blocks ahead of the caster. */
    private static void closeQuarters(ServerPlayer p, List<Projectile> caught) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        net.minecraft.world.entity.LivingEntity foe = null;
        double best = CLOSE * CLOSE;
        for (net.minecraft.world.entity.LivingEntity o : p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                p.getBoundingBox().inflate(CLOSE), o -> o.isAlive() && o instanceof net.minecraft.world.entity.monster.Enemy && p.hasLineOfSight(o))) {
            Vec3 to = o.getBoundingBox().getCenter().subtract(eye);
            if (to.lengthSqr() < best && to.normalize().dot(look) >= CLOSE_DOT) {
                best = to.lengthSqr();
                foe = o;
            }
        }
        if (foe == null) return;
        for (Projectile pr : caught) {
            double speed = pr.getDeltaMovement().length();
            Vec3 aim = foe.getBoundingBox().getCenter().subtract(pr.position()).normalize().scale(Math.max(speed, 0.5));
            pr.setDeltaMovement(aim);
            pr.hurtMarked = true;
        }
    }

    private static void joined(EntityJoinLevelEvent e) {
        if (catching == null || e.loadedFromDisk() || !(e.getEntity() instanceof Projectile pr)) return;
        Entity owner = pr.getOwner();
        if (owner == null || owner == catchingFor) catching.add(pr);
    }

    /**
     * Moves projectiles cast from the caster's eyes to {@code to}, turning their flight from the caster's look onto
     * {@code to}'s heading and keeping each one's offset and spread.
     */
    private static void relocate(List<Projectile> caught, Origin from, Origin to) {
        Quaternionf turn = new Quaternionf().rotationTo(from.dir().toVector3f(), to.dir().toVector3f());
        for (Projectile pr : caught) {
            Vec3 offset = turned(turn, pr.position().subtract(from.pos()));
            Vec3 v = turned(turn, pr.getDeltaMovement());
            pr.setPos(to.pos().add(offset));
            pr.setDeltaMovement(v);
            double h = v.horizontalDistance();
            pr.setYRot((float) Math.toDegrees(Math.atan2(v.x, v.z)));
            pr.setXRot((float) Math.toDegrees(Math.atan2(v.y, h)));
        }
    }

    private static Vec3 turned(Quaternionf q, Vec3 v) {
        Vector3f f = q.transform(v.toVector3f());
        return new Vec3(f.x, f.y, f.z);
    }

    /**
     * The strength a spell's damage goes out at: a third for each of a Divide's three casts, 1 otherwise. Damage
     * adapters pass the hit's direct entity (the projectile, or the caster for an instant spell).
     */
    /**
     * The share of its Resonance the card being fired costs: the vessel's binding burn while a deck card goes off, 1
     * otherwise. Each mod's cost hook multiplies by it (Ars' cost event; Iron's cards settle the difference after the
     * cast, {@code compat/irons/IronsCards}).
     */
    public static float burn() { return burning; }

    /** The free Empowered levels on the card being fired: a source raises its spell that many levels, at no cost. */
    public static int empowered() { return empowering; }

    /** The player whose deck card is being fired now, or null between casts (a vessel's traits watch what it spawns). */
    public static ServerPlayer casting() { return catchingFor; }

    public static float strength(Entity direct) {
        Float s = direct == null ? null : STRENGTH.get(direct);
        return s != null ? s : firing;
    }
}
