package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Technique;
import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_core.spellcraft.deck.VesselHolder;
import com.cybersicilian.exile_core.spellcraft.deck.WandCheck;
import com.cybersicilian.exile_core.progress.Acts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Channeling's vessel perks (#2421); the bolt perks are {@link SpellBolts}, the hit perks {@link ChannelPerks}, the deck
 * perks read in {@link DeckRuntime}.
 * <ul>
 *   <li><b>Staff Parry</b>: while you hold a staff drawn, a blow from in front is parried (as a shield blocks it).</li>
 *   <li><b>Trade Cards</b>: use your wand on a party member and its last card goes into the wand they hold.</li>
 *   <li><b>Next Card</b>: holding a wand shows the cards left in its deck over your hands, the next one first, with a
 *       gauge of how much of the deck is left; again each time the deck moves on.</li>
 *   <li><b>Field Shuffle</b>: by a campfire or a bed, a wand's cards are laid and taken as at an Arcana bench
 *       ({@link com.cybersicilian.exile_core.spellcraft.deck.DeckLaying}).</li>
 * </ul>
 */
public final class ChannelingPerks {
    public static final String SPILLOVER = "channeling.spillover", BANK_SHOT = "channeling.bank_shot",
            STAFF_PARRY = "channeling.staff_parry", TRADE_CARDS = "channeling.trade_cards",
            NEXT_CARD = "channeling.next_card", FIELD_SHUFFLE = "channeling.field_shuffle";
    /** Staff Parry: how far round from straight ahead a blow may come and still be parried (cosine; 0 is 90 degrees). */
    static final double PARRY_DOT = 0.0;
    static final double PARRY_PUSH = 0.5;
    /** Field Shuffle: how near a campfire or bed must be, in blocks each way (the bench's own reach). */
    static final int REST_REACH = 4;
    /** Next Card: how often the held wand is looked at, in ticks. */
    static final int LOOK_EVERY = 10;

    /** Next Card: what each player's held wand last showed, so it shows again only when the deck has moved on. */
    private static final Map<UUID, Integer> SHOWN = new ConcurrentHashMap<>();

    private ChannelingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ChannelingPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(ChannelingPerks::onInteract);
        ServerPerkTicks.add(ChannelingPerks::onTick);
        SpellBolts.init();
    }

    // ------------------------------------------------------------------ Staff Parry

    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isUsingItem() || !NicheActs.real(p)) return;
        Vessel.Stats held = VesselHolder.of(p.getUseItem());
        DamageSource src = e.getSource();
        Vec3 from = src.getSourcePosition();
        if (held == null || !held.staff() || from == null || src.is(DamageTypeTags.BYPASSES_SHIELD)) return;
        Vec3 to = from.subtract(p.position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 1e-4 || to.normalize().dot(p.getLookAngle().multiply(1, 0, 1).normalize()) <= PARRY_DOT) return;
        if (com.cybersicilian.exile_core.skills.superskill.MomentPerks.unguardable(src)) return;
        if (!ExileSkills.has(p, STAFF_PARRY)) {
            int level = ExileSkills.level(p, Skill.CHANNELING);
            if (p.getTicksUsingItem() > Technique.ticks(level, 4, 9)
                    || to.normalize().dot(p.getLookAngle().multiply(1, 0, 1).normalize())
                    < Technique.facing(level, 18, 45)) return;
        }
        com.cybersicilian.exile_core.skills.superskill.MomentPerks.defended(p);
        WarriorPerks.parried(p);
        e.setCanceled(true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9F, 1.3F);
        if (src.getDirectEntity() instanceof LivingEntity foe) foe.knockback(PARRY_PUSH, p.getX() - foe.getX(), p.getZ() - foe.getZ());
    }

    // ------------------------------------------------------------------ Trade Cards

    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND
                || !(e.getTarget() instanceof ServerPlayer friend) || !NicheActs.real(p)) return;
        ItemStack mine = p.getMainHandItem();
        if (VesselHolder.of(mine) == null || !SentinelPerks.ally(p, friend) || friend == p
                || !friend.isAlive() || friend.isSpectator()) return;
        if (!ExileSkills.has(p, TRADE_CARDS) && !p.isShiftKeyDown()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        ItemStack theirs = VesselHolder.of(friend.getMainHandItem()) != null ? friend.getMainHandItem() : friend.getOffhandItem();
        Vessel.Stats to = VesselHolder.of(theirs);
        List<ItemStack> give = DeckRuntime.cards(mine);
        if (to == null || give.isEmpty()) {
            Cue.no(p, friend, Why.MISSING);
            return;
        }
        ItemStack card = give.get(give.size() - 1);   // the last laid, as taking a card back at the bench
        List<ItemStack> have = DeckRuntime.cards(theirs);
        List<Card> laid = new ArrayList<>();
        have.forEach(s -> DeckRuntime.card(s).ifPresent(laid::add));
        Optional<Card> c = DeckRuntime.card(card);
        if (c.isEmpty() || card.getCount() != 1
                || Vessel.accepts(to, laid, c.get(), friend.isCreative() ? Integer.MAX_VALUE : Acts.of(friend), false).isPresent()
                || !WandCheck.adding(friend, theirs, card).fits()) {
            Cue.no(p, friend, Why.FULL);
            return;
        }
        give.remove(give.size() - 1);
        have.add(card);
        DeckRuntime.store(mine, give);
        DeckRuntime.store(theirs, have);
        com.cybersicilian.exile_core.spellcraft.deck.CastHandling.clear(mine);
        com.cybersicilian.exile_core.spellcraft.deck.CastHandling.clear(theirs);
        mine.set(DeckItems.STATE.get(), DeckItems.State.TOP);
        theirs.set(DeckItems.STATE.get(), DeckItems.State.TOP);
        p.level().playSound(null, friend.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.9F, 1.1F);
    }

    // ------------------------------------------------------------------ Next Card

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % LOOK_EVERY != 0 || !NicheActs.real(p)) return;
        ItemStack wand = p.getMainHandItem();
        List<ItemStack> cards = VesselHolder.of(wand) == null ? List.of() : DeckRuntime.cards(wand);
        if (cards.isEmpty()) {
            SHOWN.remove(p.getUUID());
            return;
        }
        DeckItems.State st = wand.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP);
        int next = Math.floorMod(st.cursor(), cards.size());
        int seen = 31 * (31 * (31 * p.getInventory().selected + cards.size()) + next) + st.cycle();
        seen = 31 * seen + com.cybersicilian.exile_core.spellcraft.deck.CastHandling.deferred(wand,st);
        Integer before = SHOWN.put(p.getUUID(), seen);
        if ((before != null && before == seen) || !ExileSkills.has(p, NEXT_CARD)) return;
        List<ItemStack> left = com.cybersicilian.exile_core.spellcraft.deck.CastHandling.preview(wand,VesselHolder.of(wand),cards).subList(next,cards.size());
        Cue.glance(p, Cue.hands(p), Cue.Gauge.FILL, (double) left.size() / cards.size(), left.toArray(ItemStack[]::new));
    }

    // ------------------------------------------------------------------ Field Shuffle

    /** Work beside a campfire or bed. Field Shuffle extends working distance to four blocks. */
    public static boolean fieldShuffle(Player player) {
        if (!(player instanceof ServerPlayer p) || !NicheActs.real(p)) return false;
        int reach = ExileSkills.has(p, FIELD_SHUFFLE) ? REST_REACH : 1;
        BlockPos at = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-reach, -reach, -reach), at.offset(reach, reach, reach))) {
            if (!p.level().hasChunkAt(pos) || at.distSqr(pos)>reach*reach) continue;
            BlockState st = p.level().getBlockState(pos);
            if (st.is(BlockTags.CAMPFIRES) || st.is(BlockTags.BEDS)) return true;
        }
        return false;
    }
}
