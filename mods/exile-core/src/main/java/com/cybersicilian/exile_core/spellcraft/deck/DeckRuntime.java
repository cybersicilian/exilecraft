package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.Deck;
import com.cybersicilian.exile.rules.spellcraft.DeckCard;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile.rules.spellcraft.Shot;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile.rules.spellcraft.WandLoad.Assists;
import java.util.ArrayList;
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
 * {@link Deck} decide what one cast sends out, spends found cards' charges, and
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
        SpellWounds.init();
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
    static Optional<CardSource> binding(ItemStack stack) {
        for (CardSource source:SOURCES) if (source.bound(stack).isPresent()) return Optional.of(source);
        return Optional.empty();
    }

    static Optional<Card> inVessel(ItemStack vessel,ItemStack stack) {
        var loose=card(stack);
        if (loose.isPresent() || vessel==null || VesselHolder.inspect(vessel)==null) return loose;
        return binding(stack).flatMap(source -> source.bound(stack)).map(p -> (Card)p);
    }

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

    static Optional<CardSource> sourceOf(ItemStack s) {
        for (CardSource src : SOURCES) if (src.read(s).isPresent()) return Optional.of(src);
        return Optional.empty();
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

    /** Ordinary casts preserve the open-practice contract; overcast is deliberately requested. */
    public enum Intent { NORMAL, OVERCAST }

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
        return use(player, hand, stats, empowered, Intent.NORMAL);
    }

    /** Explicit opt-in; the server validates the actual draw against the caster’s Channeling. */
    public static InteractionResultHolder<ItemStack> use(Player player, InteractionHand hand, Vessel.Stats stats, int empowered, Intent intent) {
        java.util.Objects.requireNonNull(intent);
        ItemStack vessel = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(vessel.getItem())) return InteractionResultHolder.fail(vessel);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(vessel);
        if (sp.isShiftKeyDown() && !sp.isUsingItem()) return cutTheDeck(sp, vessel);
        var live=VesselHolder.of(vessel);
        if (live!=null) stats=live;
        Played r = play(sp, vessel, stats, empowered, intent);
        if (r.outcome() == Outcome.BEYOND) return InteractionResultHolder.fail(vessel);
        player.getCooldowns().addCooldown(vessel.getItem(),
                CastHandling.delay(sp,r.recharge() ? stats.binding().recharge() : stats.shaft().castDelay()));
        return InteractionResultHolder.consume(vessel);
    }

    /** One use of {@code wand} by {@code p}: draws, gates, pays charges, fires, and moves the deck on. */
    public static Played play(ServerPlayer p, ItemStack wand, Vessel.Stats stats) {
        return play(p, wand, stats, 0);
    }

    /** One use, its cards {@code empowered} levels up for free (a charged staff). */
    public static Played play(ServerPlayer p, ItemStack wand, Vessel.Stats stats, int empowered) {
        return play(p, wand, stats, empowered, Intent.NORMAL);
    }

    public static Played play(ServerPlayer p, ItemStack wand, Vessel.Stats stats, int empowered, Intent intent) {
        return play(p, wand, stats, empowered, Optional.empty(), java.util.Objects.requireNonNull(intent));
    }

    private static Played play(ServerPlayer p, ItemStack wand, Vessel.Stats stats, int empowered,
                               Optional<Assists> fixed, Intent intent) {
        CastCards laid = CastCards.deck(wand);
        if (laid.frame()!=null) stats=laid.frame().stats();
        DeckItems.State st = wand.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP);
        int deferred = CastHandling.deferred(wand,st);
        Deck deck = Vessel.deck(stats, laid.cards(), Optional.empty(), st.seed()).at(st.cursor(), st.cycle());
        var mode = WandCheck.admit(p, laid, deck, deferred, false, fixed, intent);
        if (mode.isEmpty()) return new Played(Outcome.BEYOND, 0, false);
        Deck.Cast cast = deck.cast(deferred, mode.get().draw());
        Deck after = cast.after();
        var next=new DeckItems.State(after.cursor(),after.cycle(),st.seed());
        boolean staged=laid.modern() && cast.shot().isPresent();
        if (!staged) {
            wand.set(DeckItems.STATE.get(),next);
            if (cast.recharge()) CastHandling.clear(wand);
        }
        if (cast.shot().isEmpty()) {
            return new Played(Outcome.EMPTY, 0, cast.recharge());
        }
        Shot shot = cast.shot().get();
        Cast c = new Cast(p, laid, stats.binding().burn(), stats.shaft().spread(), Math.max(0, empowered));
        walk(c, shot, Origin.caster(p), 1f);
        // Reprise plays the last draw again without spending a second card charge.
        if (cast.recharge() && mode.get().reprise()) {
            walk(c, shot, Origin.caster(p), 1f);
        }
        if (staged) {
            // A denied native play spends no turn. A deliberately skipped branch still moves to the next card.
            if (laid.fired()==0 && laid.fizzles()>0) return new Played(Outcome.BEYOND,0,false);
            wand.set(DeckItems.STATE.get(),next);
            if (cast.recharge()) CastHandling.clear(wand);
        }
        return new Played(Outcome.CAST, laid.fired(), cast.recharge());
    }

    /**
     * One card cast on its own from the caster's eyes, in full: a tome's page (#735, {@link Tomes}). A found
     * card's charges hold as on a wand. Only payloads can be pages.
     * Returns whether it went off (false: not a payload card, spent, or it fizzled).
     */
    public static boolean page(ServerPlayer p, ItemStack card) {
        return page(p, card, 1, 0);
    }

    /** The same charge checks as a tome page, spread over a bounded arc. */
    public static boolean page(ServerPlayer p, ItemStack card, int rays, int degrees) {
        if (rays < 1 || rays > 8 || degrees < 0 || degrees > 360) return false;
        CastCards laid = CastCards.page(card);
        if (laid.cards().isEmpty() || !(laid.cards().getFirst() instanceof Card.Payload payload)) return false;
        Shot shot = new Shot.Leaf(payload);
        Cast cast = new Cast(p, laid, 1f, 0f, 0);
        Origin eye = Origin.caster(p);
        for (int i = 0; i < rays; i++) {
            double yaw = rays == 1 ? 0 : degrees == 360 ? 360.0 * i / rays : degrees * (i / (rays - 1.0) - 0.5);
            Origin from = yaw == 0 ? eye : Origin.at(eye.pos(), eye.dir().yRot((float)Math.toRadians(yaw)), Optional.empty());
            walk(cast, shot, from, 1f / rays);
        }
        return laid.fired() > 0;
    }

    /** Channeling's Grand Deck (#2421): a staff let go at its full charge plays every cast left in its deck at once. */
    public static final String GRAND_DECK = "channeling.grand_deck";
    static final int MOST_CASTS = 32;

    /** Grand Deck: plays cast after cast until the deck runs out (or a draw fails validation), then recharges. */
    public static void playAll(ServerPlayer p, InteractionHand hand, Vessel.Stats stats, int empowered) {
        ItemStack vessel = p.getItemInHand(hand);
        if (p.getCooldowns().isOnCooldown(vessel.getItem())) return;
        var hadState=vessel.has(DeckItems.STATE.get());
        var previous = vessel.getOrDefault(DeckItems.STATE.get(),DeckItems.State.TOP);
        var all=CastCards.deck(vessel);
        Optional<Assists> mode = Optional.empty();
        if (all.modern()) {
            stats=all.frame().stats();
            var deck = Vessel.deck(stats, all.cards(), Optional.empty(), previous.seed()).at(0, previous.cycle());
            mode = WandCheck.admit(p, all, deck, CastHandling.deferred(vessel, previous), true, Optional.empty(), Intent.NORMAL);
            if (mode.isEmpty()) return;
        }
        vessel.set(DeckItems.STATE.get(),new DeckItems.State(0,previous.cycle(),previous.seed()));
        for (int i = 0; i < Math.max(MOST_CASTS,stats.crystal().capacity()); i++) {
            Played r = play(p, vessel, stats, empowered, mode, Intent.NORMAL);
            if (r.outcome() == Outcome.BEYOND) {
                if (i==0) {
                    if (hadState) vessel.set(DeckItems.STATE.get(),previous);
                    else vessel.remove(DeckItems.STATE.get());
                    return;
                }
                break;
            }
            if (r.recharge()) break;
        }
        p.getCooldowns().addCooldown(vessel.getItem(), CastHandling.delay(p,stats.binding().recharge()));
    }

    /** Channeling's Spellwright perks read here: Cut the Deck (sneak-use) and Reprise (the last cast again, free). */
    public static final String CUT_THE_DECK = "channeling.cut_the_deck", REPRISE = "channeling.reprise";

    /** Cut the Deck: a sneak-use turns the wand's deck back to its first card, without casting. */
    private static InteractionResultHolder<ItemStack> cutTheDeck(ServerPlayer p, ItemStack wand) {
        DeckItems.State st = wand.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP);
        CastHandling.clear(wand);
        wand.set(DeckItems.STATE.get(), new DeckItems.State(0, st.cycle(), st.seed()));
        p.getCooldowns().addCooldown(wand.getItem(), com.cybersicilian.exile_core.skills.ExileSkills.has(p, CUT_THE_DECK) ? 10 : 20);
        p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.2F);
        return InteractionResultHolder.consume(wand);
    }

    /** Delayed plays keep this draw's charges, burn, spread and free Empowered levels. */
    record Cast(ServerPlayer caster, CastCards cards, float burn, float spread, int empowered) {}

    // ------------------------------------------------------------------ walking a shot

    /** Quiet Casting: a caster with it walks every shot (follow-ups too) with the sounds it makes left unplayed. */
    public static final String QUIET_CASTING = "channeling.quiet_casting";
    /** Above zero while a quiet caster's shot is being walked; casts run on the server thread, start to end. */
    private static int quiet, walking;

    /** Drops a sound made while a quiet cast is walked: the cast, its payloads' own cast sounds, the shots leaving. */
    private static void hush(PlayLevelSoundEvent e) {
        if (quiet > 0) e.setCanceled(true);
    }

    /** Sends {@code shot} out from {@code from}; returns every projectile it spawned now. */
    static List<Projectile> walk(Cast c, Shot shot, Origin from, float strength) {
        boolean hushed = quiet > 0 || com.cybersicilian.exile_core.skills.ExileSkills.has(c.caster(), QUIET_CASTING);
        if (hushed) quiet++;
        walking++;
        try {
            var bolts = walkShot(c, shot, from, strength);
            if (walking == 1) DirectedCasts.deliver(c.caster(),from,bolts,hushed);
            return bolts;
        } finally {
            walking--;
            if (hushed) quiet--;
        }
    }

    private static List<Projectile> walkShot(Cast c, Shot shot, Origin from, float strength) {
        List<Projectile> out = new ArrayList<>();
        switch (shot) {
            case Shot.Leaf l -> c.cards().play(c.caster(), l.card(),
                    (source, card) -> fire(c, l.card(), source, card, spread(c, from, source, card),
                            strength*c.cards().parts().strength(l.card().schoolTags()), out));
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
                int before = c.cards().fired();
                List<Projectile> carried = walk(c, f.carrier(), from, strength);
                out.addAll(carried);
                // An instant spell can carry a follow-up. A failed spell cannot.
                if (c.cards().fired() > before) {
                    Follows.track(c, carried.isEmpty() ? null : carried.getFirst(), f.when(), f.then(), from, strength);
                }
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

    /** {@code from} turned a random amount within the vessel's spread, each way: a shaft's aim, shot by shot. */
    private static Origin spread(Cast c, Origin from, CardSource source, ItemStack card) {
        if (c.spread() <= 0 || !source.usesSpread(card)) return from;
        var rnd = c.caster().getRandom();
        float yaw = (float) Math.toRadians((rnd.nextFloat() * 2 - 1) * c.spread());
        float pitch = (float) Math.toRadians((rnd.nextFloat() * 2 - 1) * c.spread());
        return from.aimed(from.dir().xRot(pitch).yRot(yaw).normalize());
    }

    private static boolean fire(Cast c, Card.Payload payload, CardSource source, ItemStack card, Origin from, float strength,
                                List<Projectile> out) {
        ServerPlayer p = c.caster();
        List<Projectile> caught = new ArrayList<>();
        List<Projectile> outerCatch = catching;
        ServerPlayer outerFor = catchingFor;
        float outerStrength = firing;
        float outerBurn = burning;
        int outerEmpowered = empowering;
        catching = caught;
        catchingFor = p;
        var parent=active;
        active=new LoadedCard(c.cards(),payload,card,from);
        firing = strength;
        burning = c.cards().parts().burn(c.burn(),payload.schoolTags());
        empowering = c.empowered();
        // A source that casts from the caster's eyes (Iron's) goes off at another point with the caster stood in there.
        var aim = SpellWounds.begin(p,from);
        StandIn back = StandIn.forCast(p, from, source);
        try {
            if (!source.fire(p, card, from)) return false;
        } finally {
            SpellWounds.restore(aim);
            if (back != null) back.restore(p);
            catching = outerCatch;
            catchingFor = outerFor;
            active=parent;
            firing = outerStrength;
            burning = outerBurn;
            empowering = outerEmpowered;
        }
        if (back==null && (!from.atCaster() || from.dir().distanceToSqr(p.getLookAngle())>1.0e-8)) relocate(caught, Origin.caster(p), from);
        float reach=c.cards().parts().reach();
        if (reach!=1f) caught.forEach(pr -> pr.setDeltaMovement(pr.getDeltaMovement().scale(reach)));
        if (strength != 1f) caught.forEach(pr -> STRENGTH.put(pr, strength));
        out.addAll(caught);
        return true;
    }

    /** Channeling's Close Quarters (#2421): a spell cast at a foe within 3 blocks can't miss. */
    public static final String CLOSE_QUARTERS = "channeling.close_quarters";
    static final double CLOSE = 3;

    private static void joined(EntityJoinLevelEvent e) {
        if (catching == null || e.loadedFromDisk() || !(e.getEntity() instanceof Projectile pr)) return;
        Entity owner = pr.getOwner();
        if (owner == null || owner == catchingFor) {
            SpellWounds.capture(pr);
            catching.add(pr);
        }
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
     * The share of its Resonance the card being fired costs: the vessel's binding burn while a deck card goes off, 1
     * otherwise. Each mod's cost hook multiplies by it (Ars' cost event; Iron's cards settle the difference after the
     * cast, {@code compat/irons/IronsCards}).
     */
    private static LoadedCard active;
    public static LoadedCard active(ServerPlayer player) { return catchingFor==player ? active : null; }
    public static float reach() { return active==null?1f:active.parts().reach(); }
    public static float burn() { return burning; }

    /** The free Empowered levels on the card being fired: a source raises its spell that many levels, at no cost. */
    public static int empowered() { return empowering; }

    /** The player whose deck card is being fired now, or null between casts (a vessel's traits watch what it spawns). */
    public static ServerPlayer casting() { return catchingFor; }

    /** The divided damage multiplier on a captured projectile or the current instant spell. */
    public static float strength(Entity direct) {
        Float s = direct == null ? null : STRENGTH.get(direct);
        return s != null ? s : firing;
    }
}
