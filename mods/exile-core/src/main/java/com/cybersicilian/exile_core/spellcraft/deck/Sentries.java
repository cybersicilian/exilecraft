package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.Circles;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Sentries play a deck (docs/progression/spellcraft.md, Vessels; #3398). A sentry is Ars Nouveau's spell turret, no
 * new block: use a card on it to lay the card at the end of its short deck, sneak-use it with an empty hand to take the
 * last card back. A redstone pulse plays the deck's next cast through {@link DeckRuntime#play}, from the turret's mouth
 * along its facing, so it takes what a wand takes: deck cards, logic cards, Iron's scrolls and Ars parchments. A
 * school's sentry is any sentry whose deck holds that school's cards (#1831's rule).
 *
 * <p>The cast is made by a fake player stood at the mouth, its bar full; what the cast took off the bar is the sentry's
 * bill, paid in Source from the jars in reach ({@link Bank}, compat/ars). A sentry that could not pay its last cast
 * stays silent, with the dispenser's empty click, until the jars can. Its circle is the Channeling of whoever laid its
 * last card: a deck beyond that is refused as it would be in their hand. A found card's charges run down in a sentry
 * as they do on a wand. Breaking the turret drops its cards.
 *
 * <p>The deck lives on the turret's block entity as a data attachment, on a test wand stack that is never seen: the
 * deck runtime reads and moves a deck on a stack. Ars' own one-sentence cast still goes off for a turret with no deck
 * (one set before this); a written parchment used on a turret is now laid as a card instead.
 */
public final class Sentries {
    private Sentries() {}

    /** The sentry's deck: four slots, one card a cast, a second between casts, two to recharge, full burn, no school. */
    public static final Vessel.Stats SENTRY = new Vessel.Stats(new Vessel.Crystal(4, 1, Set.of()),
            new Vessel.Shaft(20, 0), new Vessel.Binding(40, 1f), false, false);

    /** The turrets whose cast runs through {@code BasicSpellTurretTile.shootSpell} (the rotating one has its own aim and stays Ars'). */
    private static final Set<ResourceLocation> TURRETS = Set.of(
            ResourceLocation.fromNamespaceAndPath("ars_nouveau", "basic_spell_turret"),
            ResourceLocation.fromNamespaceAndPath("ars_nouveau", "timer_spell_turret"),
            ResourceLocation.fromNamespaceAndPath("ars_nouveau", "spell_turret"));

    /**
     * What a sentry holds: the stack its deck is laid on, the Resonance it still owes, the circle cap of whoever laid
     * its last card, and the game time it can next cast at.
     */
    public record Held(ItemStack vessel, int debt, int cap, long ready) {
        static final Codec<Held> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStack.OPTIONAL_CODEC.fieldOf("vessel").forGetter(Held::vessel),
                Codec.INT.fieldOf("debt").forGetter(Held::debt),
                Codec.INT.fieldOf("cap").forGetter(Held::cap),
                Codec.LONG.fieldOf("ready").forGetter(Held::ready)).apply(i, Held::new));

        static Held none() { return new Held(ItemStack.EMPTY, 0, 0, 0); }

        ItemStack deck() { return vessel.isEmpty() ? new ItemStack(DeckItems.WAND.get()) : vessel; }
    }

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    public static final Supplier<AttachmentType<Held>> HELD = ATTACHMENTS.register("sentry_deck",
            () -> AttachmentType.builder(Held::none).serialize(Held.CODEC).build());

    /** How a sentry's mod pays for a cast and keeps its own mana pool in step with the bar (compat/ars). */
    public interface Bank {
        /** Takes {@code amount} Resonance from the stores in reach of {@code at}; false, taking nothing, when they hold less. */
        boolean pay(ServerLevel level, BlockPos at, int amount);

        /** Settles the mod's own pool with {@code caster}'s bar (before a cast: fills it; after: books what it spent). */
        void settle(ServerPlayer caster);
    }

    private static volatile Bank bank;

    public static void bank(Bank b) { bank = b; }

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        // Ahead of the turret's own use, which would set a parchment as Ars' one sentence.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Sentries::use);
        NeoForge.EVENT_BUS.addListener(Sentries::broken);
    }

    // ------------------------------------------------------------------ the caster

    private static final GameProfile WHO = new GameProfile(
            UUID.nameUUIDFromBytes("exile-sentry".getBytes(StandardCharsets.UTF_8)), "[Sentry]");
    /** The circle cap of the sentry casting now; the circle gate asks {@link #within}. */
    private static int casting;

    /** The fake player every sentry casts as. */
    public static ServerPlayer caster(ServerLevel level) {
        return FakePlayerFactory.get(level, WHO);
    }

    /** Whether {@code p} is the sentries' caster. */
    public static boolean is(ServerPlayer p) {
        return WHO.getId().equals(p.getUUID());
    }

    /** Whether a cast of {@code circle} is within the sentry now casting: its layer's reach, one over allowed. */
    public static boolean within(int circle) {
        return Circles.reach(circle, casting) != Circles.Reach.BEYOND;
    }

    /** A Rune has checked its own live owner and page. Scope its authorized circle to this
     * synchronous resolver only. Neither a second Rune nor a nested turret inherits the cap. */
    public static boolean castPage(ServerPlayer sentry,int circle,java.util.function.BooleanSupplier resolve) {
        if (!is(sentry) || !sentry.serverLevel().getServer().isSameThread() || circle<1 || circle>Circles.MAX) return false;
        int outer=casting;
        casting=circle-1; // within() includes the single permitted overreach
        try {return resolve.getAsBoolean();}
        finally {casting=outer;}
    }

    // ------------------------------------------------------------------ the deck on a turret

    /** Whether the block at {@code pos} is a turret that plays a deck. */
    public static boolean is(BlockState state) {
        return TURRETS.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /** The cards on the sentry at {@code pos}, in order; empty for a turret with none. */
    public static List<ItemStack> cards(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be == null || !be.hasData(HELD.get()) ? List.of() : DeckRuntime.cards(be.getData(HELD.get()).deck());
    }

    /**
     * Lays one of {@code card} at the end of the sentry's deck, for a layer whose circle cap is {@code cap}. False when
     * the block is no sentry, the stack no card, or the deck won't take it (full). The caller takes it from the hand.
     */
    public static boolean lay(ServerLevel level, BlockPos pos, ItemStack card, int cap) {
        return lay(level, pos, card, cap, Integer.MAX_VALUE);
    }

    private static boolean lay(ServerLevel level, BlockPos pos, ItemStack card, int cap, int act) {
        BlockEntity be = level.getBlockEntity(pos);
        Card c = DeckRuntime.card(card).orElse(null);
        if (be == null || c == null || !is(level.getBlockState(pos))) return false;
        Held held = be.getData(HELD.get());
        ItemStack deck = held.deck();
        if (!DeckLaying.takes(deck, SENTRY, c, act)) return false;
        List<ItemStack> cards = DeckRuntime.cards(deck);
        cards.add(card.copyWithCount(1));
        DeckLaying.relay(deck, cards);
        be.setData(HELD.get(), new Held(deck, held.debt(), cap, held.ready()));
        be.setChanged();
        return true;
    }

    /** Takes the last card off the sentry's deck; empty when it has none. */
    public static ItemStack takeLast(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || !be.hasData(HELD.get())) return ItemStack.EMPTY;
        Held held = be.getData(HELD.get());
        ItemStack deck = held.deck();
        List<ItemStack> cards = DeckRuntime.cards(deck);
        if (cards.isEmpty()) return ItemStack.EMPTY;
        ItemStack card = cards.remove(cards.size() - 1);
        DeckLaying.relay(deck, cards);
        be.setData(HELD.get(), new Held(deck, held.debt(), held.cap(), held.ready()));
        be.setChanged();
        return card;
    }

    private static void use(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !is(e.getLevel().getBlockState(e.getPos()))) return;
        ItemStack held = e.getItemStack();
        boolean take = held.isEmpty() && e.getEntity().isShiftKeyDown();
        if (!take && DeckRuntime.card(held).isEmpty()) return;   // anything else is the turret's own
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        if (take) {
            ItemStack card = takeLast(level, pos);
            if (card.isEmpty()) {
                Cue.no(p, pos, Why.EMPTY);
                return;
            }
            p.setItemInHand(InteractionHand.MAIN_HAND, card);
        } else {
            int cap = p.isCreative() ? Integer.MAX_VALUE / 2 : Circles.capAt(ExileSkills.level(p, Skill.CHANNELING));
            if (!lay(level, pos, held, cap, com.cybersicilian.exile_core.progress.Acts.of(p))) {
                Cue.no(p, pos, Why.FULL);   // the deck is full; the card stays in hand
                return;
            }
            if (!p.getAbilities().instabuild) held.shrink(1);
        }
        level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 1.2f);
    }

    /** A broken sentry drops its cards. Not a creative break's, as no block's are; an explosion or a piston leaves them behind. */
    private static void broken(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !is(e.getState()) || e.getPlayer().isCreative()) return;
        BlockPos pos = e.getPos();
        for (ItemStack card : cards(level, pos)) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, card);
    }

    // ------------------------------------------------------------------ one pulse

    /**
     * The turret at {@code pos} was set off. Returns false for a turret with no deck (its own cast goes on); true when
     * the deck took the pulse, whether a cast went off, the sentry is still between casts, or it could not pay.
     */
    public static boolean fire(ServerLevel level, BlockPos pos) {
        return pulse(level,pos,false);
    }

    public static boolean pulse(ServerLevel level,BlockPos pos,boolean wire) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return false;
        if (!com.cybersicilian.exile_core.skills.SentryOrders.permits(level,pos,be,wire))return true;
        BlockState state=level.getBlockState(pos);
        Direction facing=state.hasProperty(BlockStateProperties.FACING) ? state.getValue(BlockStateProperties.FACING) : Direction.UP;
        Vec3 mouth=pos.getCenter().add(Vec3.atLowerCornerOf(facing.getNormal()).scale(.7));
        Vec3 aim=com.cybersicilian.exile_core.skills.SentryOrders.aim(level,pos,be,mouth,facing);
        return aim==null || fireDeck(level,pos,be,mouth,aim);
    }

    /** The same payment, circle, deck cursor and cooldown follow a sentry onto a carrier. */
    public static boolean fireDeck(ServerLevel level,BlockPos pos,BlockEntity be,Vec3 mouth,Vec3 aim) {
        if (!be.hasData(HELD.get())) return false;
        Held held=be.getData(HELD.get());
        ItemStack deck=held.deck();
        if(DeckRuntime.cards(deck).isEmpty())return false;
        long now=level.getGameTime();
        if(now<held.ready())return true;
        Bank b=bank;
        if(held.debt()>0 && (b==null || !b.pay(level,pos,held.debt()))) {
            level.playSound(null,pos,SoundEvents.DISPENSER_FAIL,SoundSource.BLOCKS,1f,1.2f);
            return true;
        }
        int debt=0;
        ServerPlayer p=caster(level);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.moveTo(mouth.x,mouth.y-p.getEyeHeight(),mouth.z,
                (float)Math.toDegrees(Math.atan2(-aim.x,aim.z)),(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())));
        p.setYHeadRot(p.getYRot());

        SpellBody body = Spellcraft.body();
        body.addMana(p, body.maxMana(p));
        if (b != null) b.settle(p);
        float before = body.mana(p);
        int outer = casting;
        casting = held.cap();
        DeckRuntime.Played played;
        try {
            played = DeckRuntime.play(p, deck, SENTRY, 0);
        } finally {
            casting = outer;
        }
        if (b != null) b.settle(p);
        int spent = (int) Math.ceil(Math.max(0, before - body.mana(p)) - 1e-4);
        if (spent > 0 && (b == null || !b.pay(level, pos, spent))) debt = spent;
        long ready = now;
        switch (played.outcome()) {
            case CAST -> ready = now + (played.recharge() ? SENTRY.binding().recharge() : SENTRY.shaft().castDelay());
            case EMPTY -> ready = now + (played.recharge() ? SENTRY.binding().recharge() : 0);
            case BEYOND -> level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1f, 1.2f);
        }
        be.setData(HELD.get(), new Held(deck, debt, held.cap(), ready));
        be.setChanged();
        return true;
    }
}
