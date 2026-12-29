package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.character.Creation;
import com.cybersicilian.exile.rules.character.TraitDraw;
import com.cybersicilian.exile.rules.character.Origin;
import com.cybersicilian.exile.rules.character.Roster;
import com.cybersicilian.exile.rules.character.Sheet;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.kit.StarterKits;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.io.IOException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The sleepers' register at work (docs/characters.md): the first login, making a character, waking another and
 * retiring one. Every action answers by sending the register (or the creation screen) back, so the screen always
 * shows what is true: a refusal is the register's red line and a knock ({@code Cue.no}), and a wake is the pod's own
 * cycle (Exile Frontier's {@code CryoWake}), never chat or action-bar text (docs/feedback.md).
 */
public final class Sleepers {
    /** Accounts whose body waits in the pod for the creation screen: unharmed, and not yet woken by the Wake Hall. */
    private static final Set<UUID> AWAITING = ConcurrentHashMap.newKeySet();

    private Sleepers() {}

    /** Whether this player's body waits for its creation screen (Exile Frontier holds the first wake until it's done). */
    public static boolean awaitingCreation(Player p) { return AWAITING.contains(p.getUUID()); }

    /**
     * Wakes a body still in the pod as the default character, with no sheet: for a GameTest's player, who has no
     * creation screen to fill in (until then the body takes no harm, so every test of a hit fails).
     */
    public static void wakeUnmade(ServerPlayer p) {
        CharacterData d = p.getData(Characters.DATA);
        d.created = true;
        if (d.species.isEmpty()) d.species = CharacterTable.defaultSpecies();
        AWAITING.remove(p.getUUID());
        Characters.reapply(p);
    }

    static int slots() { return CharacterConfig.slots(); }

    static void onLogin(ServerPlayer p) {
        SleeperRegister reg = SleeperRegister.get(p.getServer());
        UUID account = p.getUUID();
        CharacterData d = p.getData(Characters.DATA);
        Roster roster = reg.find(account);
        if (roster == null) {
            roster = reg.of(account);
            d.id = account;
            if (!d.created && Characters.veteran(p)) {   // played before characters: their old self is their first
                d.created = true;
                if (d.species.isEmpty()) d.species = CharacterTable.defaultSpecies();
            }
        } else if (d.id == null) {
            d.id = account;
        }
        // The body is the truth: if a crash fell between a swap and the save, the register follows whoever woke.
        roster.put(Characters.summary(p, System.currentTimeMillis()));
        roster.wake(Characters.id(p));
        reg.slots(slots());
        reg.setDirty();
        p.syncData(Characters.DATA);
        Characters.reapply(p);
        if (!d.created && CharacterTable.species().isEmpty()) {   // no species data loaded: never strand a newcomer
            ExileCore.LOGGER.error("No exile/characters species loaded; {} wakes without a creation screen", p.getGameProfile().getName());
            d.created = true;
        }
        if (!d.created) {
            AWAITING.add(account);
            CharacterNet.openCreation(p, true);
        }
        ToClient.send(p, new CharacterNet.Rules(Characters.anywhere(p.getServer())));
        CharacterNet.showFace(p, true);
        CharacterNet.sendSlots(p);
    }

    static void onLogout(ServerPlayer p) {
        AWAITING.remove(p.getUUID());
        Roster roster = SleeperRegister.get(p.getServer()).find(p.getUUID());
        if (roster == null) return;
        roster.put(Characters.summary(p, System.currentTimeMillis()));
        SleeperRegister.get(p.getServer()).setDirty();
    }

    /** Refresh the cached list while connected, including level and clothes changed since login. */
    static void refreshList(ServerPlayer p) {
        SleeperRegister register = SleeperRegister.get(p.getServer());
        Roster roster = register.find(p.getUUID());
        if (roster == null) return;
        roster.put(Characters.summary(p, System.currentTimeMillis()));
        register.setDirty();
        CharacterNet.sendSlots(p);
    }

    static Roster roster(ServerPlayer p) { return SleeperRegister.get(p.getServer()).of(p.getUUID()); }

    /** Why the awake character can't hand over to another now (lang key suffix), or empty. */
    static Optional<String> refusal(ServerPlayer p) {
        if (awaitingCreation(p)) return Optional.of("unmade");
        if (!Characters.atHandOverPlace(p)) return Optional.of("away");
        return SleeperSwap.refusal(p);
    }

    /** The creation screen for a new sleeper, when there is room for one. */
    static void newSleeper(ServerPlayer p) {
        if (!roster(p).canAdd(slots()) || refusal(p).isPresent()) Cue.no(p, Why.FULL);
        else CharacterNet.openCreation(p, false);
    }

    static TraitDraw draw(ServerPlayer p, Creation.Catalog catalog) {
        return TraitDraw.deal(catalog, SleeperRegister.get(p.getServer()).drawSeed(p.getUUID()));
    }

    /** Makes a character from the sheet: the waiting body in place, or a new sleeper woken in a fresh body. */
    static void create(ServerPlayer p, Sheet sheet) {
        Creation.Catalog catalog = CharacterTable.catalog();
        Optional<String> problem = draw(p, catalog).problem(sheet, catalog);
        if (problem.isPresent()) {
            Cue.no(p, Why.CHOOSE);   // the sheet names the problem itself (CreationScreen)
            CharacterNet.openCreation(p, awaitingCreation(p));
            return;
        }
        Roster roster = roster(p);
        if (awaitingCreation(p)) {
            fill(p, sheet, Characters.id(p));
            AWAITING.remove(p.getUUID());
            roster.put(Characters.summary(p, System.currentTimeMillis()));
            woke(p, Characters.id(p), true);
            return;
        }
        if (!roster.canAdd(slots())) {
            Cue.no(p, Why.FULL);
            return;
        }
        Optional<String> refused = refusal(p);
        if (refused.isPresent()) {
            Cue.no(p, Why.PLACE);
            return;
        }
        UUID current = Characters.id(p), made = UUID.randomUUID();
        roster.put(Characters.summary(p, System.currentTimeMillis()));
        ServerPlayer body;
        try {
            body = SleeperSwap.swap(p, current, made, true);
        } catch (IOException e) {
            ExileCore.LOGGER.error("Could not put {} to sleep: {}", p.getGameProfile().getName(), e.getMessage());
            Cue.no(p, Why.BUSY);
            return;
        }
        fill(body, sheet, made);
        StarterKits.INSTANCE.give(body);
        roster.put(Characters.summary(body, System.currentTimeMillis()));
        roster.wake(made);
        woke(body, made, true);
    }

    /** Wakes a kept sleeper in place of the one awake. */
    static void wake(ServerPlayer p, UUID target) {
        Roster roster = roster(p);
        if (!roster.canWake(target)) {
            CharacterNet.sendRegister(p);
            return;
        }
        Optional<String> refused = refusal(p);
        if (refused.isPresent()) {
            Cue.no(p, Why.PLACE);
            return;
        }
        roster.put(Characters.summary(p, System.currentTimeMillis()));
        ServerPlayer body;
        try {
            body = SleeperSwap.swap(p, Characters.id(p), target, false);
        } catch (IOException e) {
            ExileCore.LOGGER.error("Could not wake sleeper {} of {}: {}", target, p.getGameProfile().getName(), e.getMessage());
            Cue.no(p, Why.BUSY);
            return;
        }
        body.getData(Characters.DATA).id = target;   // a body saved before ids existed takes the register's
        roster.wake(target);
        roster.put(Characters.summary(body, System.currentTimeMillis()));
        woke(body, target, false);
    }

    /** Retires a sleeper for good: its body and advancements are deleted. Never the one awake. */
    static void retire(ServerPlayer p, UUID target) {
        if (roster(p).retire(target)) {
            SleeperStore.delete(p.getServer(), p.getUUID(), target);
            SleeperRegister.get(p.getServer()).setDirty();
        }
        CharacterNet.sendRegister(p);
        CharacterNet.sendSlots(p);
    }

    /**
     * A one-pattern sleeper's death was final ({@link OnePattern}): it leaves the register for good (its grave and the
     * Chronicle's line stay), and the respawned body is emptied to a newborn's and waits in the pod for a new sleeper.
     */
    static void patternLost(ServerPlayer p) {
        UUID lost = Characters.id(p), made = UUID.randomUUID();
        Roster roster = roster(p);
        try {
            SleeperSwap.newborn(p);
        } catch (IOException e) {
            ExileCore.LOGGER.error("Lost pattern {} of {} left its advancements: {}", lost, p.getGameProfile().getName(), e.getMessage());
        }
        roster.bury(lost);
        SleeperStore.delete(p.getServer(), p.getUUID(), lost);
        CharacterData d = p.getData(Characters.DATA);   // a fresh attachment: the newborn() emptied the old one
        d.id = made;
        d.created = false;
        StarterKits.INSTANCE.give(p);
        roster.put(Characters.summary(p, System.currentTimeMillis()));
        roster.wake(made);
        SleeperRegister.get(p.getServer()).setDirty();
        AWAITING.add(p.getUUID());
        p.syncData(Characters.DATA);
        Characters.reapply(p);
        CharacterNet.openCreation(p, true);
        CharacterNet.sendSlots(p);
    }

    /** Writes the sheet onto a newborn body: who it is, how it looks and dresses, its background's head start and kit, and its boons. */
    private static void fill(ServerPlayer p, Sheet sheet, UUID id) {
        CharacterData d = p.getData(Characters.DATA);
        d.id = id;
        d.name = sheet.name();
        d.species = sheet.species();
        d.flaws.clear();
        d.flaws.addAll(sheet.flaws());
        d.created = true;
        d.dryTicks = 0;
        d.livesSpent = 0;
        d.turnings = 0;
        d.onePattern = sheet.onePattern();
        d.patternLost = false;
        d.look = sheet.look();
        Characters.reapply(p);   // the new species' verbs, so dress leaves out the places its body is bare in
        Wardrobe.dress(p, sheet.clothes());
        Progress progress = ExileXp.of(p).progress();
        for (String boon : sheet.boons()) progress.takeBoon(boon);   // first, so drawn boons are others
        Background bg = SkillTable.backgrounds().get(sheet.background());
        if (bg != null) BackgroundPick.take(p, bg);
        d.origin = "";
        Origin origin = CharacterTable.origins().get(sheet.origin());
        if (origin != null) {
            d.origin = origin.id();
            progress.startOrigin(origin.headStart());
            SkillTable.tree().open(progress);   // the superskills over its head start
            StarterKits.hand(p, CharacterTable.keepsake(origin.id()), "of origin " + origin.id());
        }
        SleeperRegister.get(p.getServer()).finishDraw(p.getUUID());
    }

    /** After any change of character: names, levers, the register saved, and the other mods told. */
    private static void woke(ServerPlayer body, UUID id, boolean fresh) {
        body.syncData(Characters.DATA);
        body.getRecipeBook().sendInitialRecipeBook(body);
        body.refreshDisplayName();
        body.refreshTabListName();
        CharacterNet.showFace(body, false);
        Characters.reapply(body);
        SleeperRegister.get(body.getServer()).setDirty();
        NeoForge.EVENT_BUS.post(new SleeperWokeEvent(body, id, fresh));
        body.getServer().getPlayerList().saveAll();
        CharacterNet.sendSlots(body);
    }
}
