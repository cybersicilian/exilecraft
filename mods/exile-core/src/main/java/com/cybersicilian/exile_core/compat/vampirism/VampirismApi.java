package com.cybersicilian.exile_core.compat.vampirism;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Vampirism's and Werewolves' public API, read by name: Exile Core compiles against neither (as the client's
 * {@code compat/client/AfflictionMoves} reads them). The methods are found once, when the bridge starts; the registries
 * behind them are asked each time, since Vampirism fills them after Exile Core is built. Every call may throw, and
 * {@link VampirismForms} turns the bridge off at the first failure.
 */
final class VampirismApi {
    static final String API = "de.teamlapen.vampirism.api.";
    static final String LEVEL_PRE = API + "event.PlayerFactionEvent$FactionLevelChangePre",
            CAN_JOIN = API + "event.PlayerFactionEvent$CanJoinFaction",
            PLAYER_DRINK = API + "event.BloodDrinkEvent$PlayerDrinkBloodEvent";

    private final Method handlerOf, factionRegistry, factionById, currentFaction, currentLevel, setFactionAndLevel,
            leaveFaction, currentFactionPlayer, handlerPlayer, factionId, topLevel, skillHandler, skillEnabled,
            enableSkill, representing, sanguinare, vampireOf, biteEntity;
    private final Method eventHandler, eventFaction, preNewFaction, preNewLevel, joinFaction, joinBehavior, drinkVampire, drinkSource, sourceEntity;
    private final Object deny;
    private final java.lang.reflect.Field skills;
    private final Class<?> factionPlayerType;
    /** Werewolves' side, null without it. */
    private final Method wolfOf, wolfForm, formTransformed, lupus;

    VampirismApi(boolean werewolves) throws ReflectiveOperationException {
        Class<?> api = Class.forName(API + "VampirismAPI");
        Class<?> handler = Class.forName(API + "entity.factions.IFactionPlayerHandler");
        Class<?> playable = Class.forName(API + "entity.factions.IPlayableFaction");
        Class<?> factionPlayer = Class.forName(API + "entity.player.IFactionPlayer");
        factionPlayerType = factionPlayer;
        Class<?> skillHandlerType = Class.forName(API + "entity.player.skills.ISkillHandler");
        Class<?> skill = Class.forName(API + "entity.player.skills.ISkill");
        handlerOf = api.getMethod("factionPlayerHandler", Player.class);
        factionRegistry = api.getMethod("factionRegistry");
        factionById = Class.forName(API + "entity.factions.IFactionRegistry").getMethod("getFactionByID", ResourceLocation.class);
        currentFaction = handler.getMethod("getCurrentFaction");
        currentLevel = handler.getMethod("getCurrentLevel");
        setFactionAndLevel = handler.getMethod("setFactionAndLevel", playable, int.class);
        leaveFaction = handler.getMethod("leaveFaction", boolean.class);
        currentFactionPlayer = handler.getMethod("getCurrentFactionPlayer");
        handlerPlayer = handler.getMethod("getPlayer");
        factionId = Class.forName(API + "entity.factions.IFaction").getMethod("getID");
        topLevel = playable.getMethod("getHighestReachableLevel");
        skillHandler = factionPlayer.getMethod("getSkillHandler");
        skillEnabled = skillHandlerType.getMethod("isSkillEnabled", skill);
        enableSkill = skillHandlerType.getMethod("enableSkill", skill);
        representing = factionPlayer.getMethod("getRepresentingPlayer");
        skills = Class.forName(API + "VampirismRegistries").getField("SKILL");
        sanguinare = Class.forName("de.teamlapen.vampirism.effects.SanguinareEffect").getMethod("addRandom", LivingEntity.class, boolean.class);
        Class<?> vampire = Class.forName("de.teamlapen.vampirism.entity.player.vampire.VampirePlayer");
        vampireOf = vampire.getMethod("get", Player.class);
        biteEntity = vampire.getMethod("biteEntity", int.class);

        Class<?> event = Class.forName(API + "event.PlayerFactionEvent");
        eventHandler = event.getMethod("getPlayer");
        eventFaction = event.getMethod("getCurrentFaction");
        Class<?> pre = Class.forName(LEVEL_PRE);
        preNewFaction = pre.getMethod("getNewFaction");
        preNewLevel = pre.getMethod("getNewLevel");
        Class<?> join = Class.forName(CAN_JOIN);
        joinFaction = join.getMethod("getFactionToJoin");
        Class<?> behavior = Class.forName(CAN_JOIN + "$Behavior");
        joinBehavior = join.getMethod("setBehavior", behavior);
        deny = behavior.getField("DENY").get(null);
        Class<?> drink = Class.forName(PLAYER_DRINK);
        drinkVampire = drink.getMethod("getVampire");
        drinkSource = drink.getMethod("getBloodSource");
        sourceEntity = Class.forName(API + "entity.player.vampire.IDrinkBloodContext").getMethod("getEntity");

        if (werewolves) {
            Class<?> wolf = Class.forName("de.teamlapen.werewolves.entities.player.werewolf.WerewolfPlayer");
            wolfOf = wolf.getMethod("get", Player.class);
            wolfForm = wolf.getMethod("getForm");
            formTransformed = wolfForm.getReturnType().getMethod("isTransformed");
            lupus = Class.forName("de.teamlapen.werewolves.effects.LupusSanguinemEffect").getMethod("addSanguinemEffect", LivingEntity.class);
        } else {
            wolfOf = null;
            wolfForm = null;
            formTransformed = null;
            lupus = null;
        }
    }

    private Object handler(Player p) throws ReflectiveOperationException { return handlerOf.invoke(null, p); }

    private Object faction(ResourceLocation id) throws ReflectiveOperationException {
        return factionById.invoke(factionRegistry.invoke(null), id);
    }

    /** A faction object's id, or null for none. */
    ResourceLocation id(Object faction) throws ReflectiveOperationException {
        return faction == null ? null : (ResourceLocation) factionId.invoke(faction);
    }

    /** The player's faction, or null when in none. */
    ResourceLocation faction(Player p) throws ReflectiveOperationException { return id(currentFaction.invoke(handler(p))); }

    int level(Player p) throws ReflectiveOperationException { return (Integer) currentLevel.invoke(handler(p)); }

    /** The highest level the faction reaches. */
    int top(ResourceLocation faction) throws ReflectiveOperationException { return (Integer) topLevel.invoke(faction(faction)); }

    /** Puts the player in {@code faction} at {@code level}. */
    void set(Player p, ResourceLocation faction, int level) throws ReflectiveOperationException {
        setFactionAndLevel.invoke(handler(p), faction(faction), level);
    }

    /** Takes the player out of their faction, alive. */
    void leave(Player p) throws ReflectiveOperationException { leaveFaction.invoke(handler(p), false); }

    /** Enables one of the mod's skills for the player's current faction; false when it was already on or isn't known. */
    boolean enable(Player p, ResourceLocation skillId) throws ReflectiveOperationException {
        Optional<?> fp = (Optional<?>) currentFactionPlayer.invoke(handler(p));
        Object s = ((Registry<?>) ((Supplier<?>) skills.get(null)).get()).get(skillId);
        if (fp.isEmpty() || s == null) return false;
        Object sh = skillHandler.invoke(fp.get());
        if ((Boolean) skillEnabled.invoke(sh, s)) return false;
        enableSkill.invoke(sh, s);
        return true;
    }

    /** Vampirism's catching: Sanguinare, which turns the player when it runs out. */
    void infectVampire(LivingEntity e) throws ReflectiveOperationException { sanguinare.invoke(null, e, true); }

    /** Werewolves' catching: Lupus Sanguinem. */
    void infectWerewolf(LivingEntity e) throws ReflectiveOperationException { if (lupus != null) lupus.invoke(null, e); }

    /** Starts Vampirism's bite on {@code target}. */
    void bite(Player p, Entity target) throws ReflectiveOperationException { biteEntity.invoke(vampireOf.invoke(null, p), target.getId()); }

    /** Whether Werewolves has the player in a beast form now. */
    boolean transformed(Player p) throws ReflectiveOperationException {
        if (wolfOf == null) return false;
        Object form = wolfForm.invoke(wolfOf.invoke(null, p));
        return form != null && (Boolean) formTransformed.invoke(form);
    }

    // Events, read by name.

    /** The player a faction event is about. */
    Player eventPlayer(Object event) throws ReflectiveOperationException {
        return (Player) handlerPlayer.invoke(eventHandler.invoke(event));
    }

    /** A level change's faction before and after, and the level after. */
    ResourceLocation preFaction(Object event) throws ReflectiveOperationException {
        return id(eventFaction.invoke(event));
    }

    ResourceLocation preNewFaction(Object event) throws ReflectiveOperationException { return id(preNewFaction.invoke(event)); }

    int preNewLevel(Object event) throws ReflectiveOperationException { return (Integer) preNewLevel.invoke(event); }

    ResourceLocation joining(Object event) throws ReflectiveOperationException { return id(joinFaction.invoke(event)); }

    void denyJoin(Object event) throws ReflectiveOperationException { joinBehavior.invoke(event, deny); }

    /** The drinking player and the creature drunk from, or null for a bottle, a block or anyone else. */
    Player drinker(Object event) throws ReflectiveOperationException {
        Object vampire = drinkVampire.invoke(event);
        return factionPlayerType.isInstance(vampire) ? (Player) representing.invoke(vampire) : null;
    }

    LivingEntity drunkFrom(Object event) throws ReflectiveOperationException {
        Object source = drinkSource.invoke(event);
        return source == null ? null : ((Optional<?>) sourceEntity.invoke(source)).map(LivingEntity.class::cast).orElse(null);
    }
}
