package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.order.CoreFaction;
import com.cybersicilian.exile.rules.order.CoreStandings;
import com.cybersicilian.exile.rules.story.Reward;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The core factions in the world (#2112, docs/factions.md § Joining and ranks): loads {@link CoreFactions}, swears a
 * character to a faction locked to towns (the Hollowed), lets its bands spare the sworn ({@link #sworn}, read by
 * {@link FactionHooks}'s kin rule), takes standing from a sworn character who kills one of their own, gives an order
 * line's titles their rank and standing ({@link #title}), and writes each standing and rank in the Ledger's Diary.
 *
 * <p>Swearing, until the Hollow Spire stands: sneak and use a member of the people with an empty hand while kin of them
 * (Illager kinship), or hand one of the faction's {@code bargain} takers its {@code bargain} item (a bargain). The
 * defector's way (#557) is not wired yet.
 */
public final class CoreFactionHooks {
    /** Standing a sworn character loses for killing one of their own people (struck first or not). */
    public static final int KILLED_KIN = 10;
    private static final String KEY = "exile_legends.core_faction.";

    private CoreFactionHooks() {
    }

    public static void register(IEventBus game) {
        game.addListener((AddReloadListenerEvent e) -> e.addListener(CoreFactions.INSTANCE));
        game.addListener(CoreFactionHooks::onInteract);
        game.addListener(CoreFactionHooks::onDeath);
        LedgerNotes.source(CoreFactionHooks::notes);
    }

    // --- API ---

    /** Whether the player's character is sworn to the core faction fronting {@code people}: its bands leave them be. */
    public static boolean sworn(Player player, Faction people) {
        if (!(player instanceof ServerPlayer sp)) return false;
        return CoreFactions.INSTANCE.ofPeople(people.id())
                .map(c -> CoreStandingData.get(sp.server).rules().spared(Characters.id(sp), c)).orElse(false);
    }

    /**
     * An order line's titled beat done for {@code faction} (a core faction id, its order file's {@code faction}):
     * earns the title's rank and the standing to hold it ({@link CoreStandings#award}). Returns whether the rank rose.
     * The order-line adapter calls this when a beat's {@code title} reward is given.
     */
    public static boolean title(ServerPlayer player, String faction, Reward.Title.Rank rank) {
        Optional<CoreFaction> f = CoreFactions.INSTANCE.get(faction);
        if (f.isEmpty()) return false;
        boolean rose = CoreStandingData.get(player.server).award(Characters.id(player), f.get(), rank);
        if (rose) {
            int held = CoreStandingData.get(player.server).rules().rank(Characters.id(player), f.get());
            if (held > 0) player.displayClientMessage(Component.translatable(KEY + "ranked", name(f.get()),
                    Component.translatable(f.get().rank(held).title())), false);
        }
        return rose;
    }

    /** Swears the character to {@code f} by {@code way}; false if already sworn or the faction takes no such oath. */
    public static boolean swear(ServerPlayer player, CoreFaction f, CoreFaction.Oath way) {
        CoreStandingData d = CoreStandingData.get(player.server);
        UUID id = Characters.id(player);
        if (d.rules().spared(id, f) || !d.swear(id, f, way)) return false;
        player.displayClientMessage(Component.translatable(KEY + "sworn", name(f)), false);
        return true;
    }

    public static Component name(CoreFaction f) {
        return Component.translatable(KEY + f.id());
    }

    // --- events ---

    /** Sneak-use on a member of a sworn faction's people: an oath, when the character has a way to swear one. */
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown()
                || event.getHand() != InteractionHand.MAIN_HAND || !(event.getTarget() instanceof LivingEntity member)
                || !(member.level() instanceof ServerLevel level)) return;
        String type = type(member);
        Optional<Faction> people = Factions.INSTANCE.ofMember(type);
        Optional<CoreFaction> core = people.flatMap(p -> CoreFactions.INSTANCE.ofPeople(p.id())).filter(CoreFaction::sworn);
        if (core.isEmpty()) return;
        ItemStack hand = event.getItemStack();
        Optional<CoreFaction.Oath> way = way(player, people.get(), core.get(), type, hand);
        if (way.isEmpty()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!swear(player, core.get(), way.get())) {
            Cue.no(player, member, Why.TURNED);
            return;
        }
        if (way.get() == CoreFaction.Oath.BARGAIN) hand.consume(1, player);
        if (member instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == player) mob.setTarget(null);
        Cue.done(level, member.blockPosition());
    }

    /** The way this character can swear here: kinship with an empty hand, or the faction's bargain in hand. */
    static Optional<CoreFaction.Oath> way(Player player, Faction people, CoreFaction core, String member, ItemStack hand) {
        if (hand.isEmpty() && core.oaths().contains(CoreFaction.Oath.KINSHIP) && FactionHooks.kin(player, people)) {
            return Optional.of(CoreFaction.Oath.KINSHIP);
        }
        if (!hand.isEmpty() && core.oaths().contains(CoreFaction.Oath.BARGAIN)) {
            Optional<CoreFactions.Bargain> b = CoreFactions.INSTANCE.bargain(core);
            String item = BuiltInRegistries.ITEM.getKey(hand.getItem()).toString();
            if (b.isPresent() && b.get().with().contains(member) && b.get().item().equals(item)) {
                return Optional.of(CoreFaction.Oath.BARGAIN);
            }
        }
        return Optional.empty();
    }

    /** A sworn character who kills one of their own people stands the worse with the faction. */
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel) || !(event.getSource().getEntity() instanceof ServerPlayer killer)) return;
        Optional<Faction> people = Factions.INSTANCE.ofMember(type(dead));
        Optional<CoreFaction> core = people.flatMap(p -> CoreFactions.INSTANCE.ofPeople(p.id()));
        if (core.isEmpty()) return;
        CoreStandingData d = CoreStandingData.get(killer.server);
        UUID id = Characters.id(killer);
        if (d.rules().spared(id, core.get())) d.move(id, core.get(), -KILLED_KIN);
    }

    // --- the Ledger ---

    /** One Diary line per core faction the character has anything with: name, the rank they hold, standing. */
    static List<LedgerNotes.Note> notes(ServerPlayer player) {
        CoreStandings rules = CoreStandingData.get(player.server).rules();
        UUID id = Characters.id(player);
        List<LedgerNotes.Note> out = new ArrayList<>();
        for (CoreFaction f : CoreFactions.INSTANCE.all()) {
            CoreStandings.Entry e = rules.entry(id, f);
            if (e.equals(CoreStandings.Entry.NONE)) continue;
            int held = rules.rank(id, f);
            Component rank = held > 0 ? Component.translatable(f.rank(held).title())
                    : Component.translatable(KEY + "no_rank");
            String key = e.earned() > held ? KEY + "ledger_lapsed" : KEY + "ledger";
            out.add(new LedgerNotes.Note(key, LedgerNotes.UNDATED,
                    List.of(name(f), rank, Component.literal(Integer.toString(e.standing())))));
        }
        return out;
    }

    private static String type(Entity e) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
    }
}
