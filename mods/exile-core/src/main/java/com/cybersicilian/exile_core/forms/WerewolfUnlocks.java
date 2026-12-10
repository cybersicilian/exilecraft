package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Werewolf skill's level unlocks (#1107); its nodes are {@code skills/WerewolfHunt}, {@code WerewolfPerks} and
 * {@code WildPerks}.
 * <ul>
 *   <li>20 <b>Keen Nose</b>: in beast shape, wounded creatures within 16 blocks show through walls, to you alone (lit
 *       with the species' own outlines, {@link CharacterVerbs#sight}).</li>
 *   <li>45 <b>Call the Change</b>: a howl on any Overworld night lets the beast out until dawn.</li>
 *   <li>70 <b>Pack Howl</b>: a howl in beast shape gets every wolf you've tamed within 64 blocks up and at your side.</li>
 *   <li>99 <b>Master of the Moon</b>: the full moon no longer forces the turn; the beast comes only when called
 *       ({@link Werewolf#turns}).</li>
 * </ul>
 * The howl is a pose, not a key: a werewolf crouches under the night sky and looks straight up for two seconds. It is
 * heard all round, at any level; what it does comes with the unlocks.
 */
public final class WerewolfUnlocks {
    public static final int KEEN_NOSE = 20, CALL_THE_CHANGE = 45, PACK_HOWL = 70, MASTER_OF_THE_MOON = 99;
    static final double NOSE = 16, PACK_REACH = 64, AT_SIDE = 6;
    /** The howl's pose: looking at least this far up (pitch in degrees, up is negative), held this many seconds. */
    static final float SKYWARD = -60F;
    static final int HOWL_SECONDS = 2;
    /** Ten seconds between howls. */
    static final long HOWL_GAP = 200;
    /** Seconds each werewolf has held the howl's pose. */
    private static final Map<UUID, Integer> HELD = new ConcurrentHashMap<>();

    private WerewolfUnlocks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(WerewolfUnlocks::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> HELD.remove(e.getEntity().getUUID()));
        CharacterVerbs.sight(WerewolfUnlocks::scented);
    }

    /** The player's Werewolf level (0 before the skill is known). */
    public static int level(ServerPlayer p) { return Skill.byId(Werewolf.FORM).map(s -> ExileSkills.level(p, s)).orElse(0); }

    /** Keen Nose: the wounded creatures this player smells now; none unless in beast shape at 20. */
    public static List<LivingEntity> scented(ServerPlayer p) {
        if (!Werewolf.beast(p) || level(p) < KEEN_NOSE) return List.of();
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(NOSE),
                l -> l != p && wounded(l) && l.distanceTo(p) <= NOSE);
    }

    /** Whether Keen Nose smells this creature: alive and hurt, not a player or a stand. */
    static boolean wounded(LivingEntity l) {
        return l.isAlive() && !(l instanceof Player) && !(l instanceof ArmorStand) && l.getHealth() < l.getMaxHealth();
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || p.tickCount % 20 != 0) return;
        if (!howling(p)) {
            HELD.remove(p.getUUID());
            return;
        }
        if (HELD.merge(p.getUUID(), 1, Integer::sum) < HOWL_SECONDS) return;
        HELD.remove(p.getUUID());
        if (NicheActs.rationed(p, "werewolf_howl", HOWL_GAP)) howl(p);
    }

    /** Whether the player holds the howl's pose: a werewolf crouched on an Overworld night, looking up. */
    static boolean howling(ServerPlayer p) {
        return p.isCrouching() && p.getXRot() <= SKYWARD && Forms.has(p, Werewolf.FORM) && Werewolf.night(p.level());
    }

    /** The howl: as a human it calls the change (45), in beast shape the pack (70). */
    static void howl(ServerPlayer p) {
        p.level().playSound(null, p.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.PLAYERS, 2F, 0.8F);
        int level = level(p);
        if (!Werewolf.beast(p)) {
            if (level >= CALL_THE_CHANGE) callTheChange(p);
        } else if (level >= PACK_HOWL) {
            packHowl(p);
        }
    }

    /** Call the Change: the beast is out from now until dawn. */
    static void callTheChange(ServerPlayer p) { Forms.state(p).calledNight = Werewolf.nightOf(p.level()); }

    /** Pack Howl: each wolf the player has tamed nearby stands up and comes to them; how many came. */
    static int packHowl(ServerPlayer p) {
        int came = 0;
        for (Wolf w : p.serverLevel().getEntitiesOfClass(Wolf.class, p.getBoundingBox().inflate(PACK_REACH),
                w -> w.isAlive() && w.isOwnedBy(p))) {
            w.setOrderedToSit(false);
            w.setInSittingPose(false);
            if (w.distanceTo(p) > AT_SIDE) w.teleportTo(p.getX(), p.getY(), p.getZ());
            came++;
        }
        return came;
    }
}
