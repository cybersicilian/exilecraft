package com.cybersicilian.exile_command.skill;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CoreSkills;
import com.cybersicilian.exile_command.order.Lookout;
import com.cybersicilian.exile_command.post.Alarms;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.squad.SquadTowns;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The Commanding skill in play (docs/progression/skills-niche-10.md): what directing units from the post trains and
 * gives. "Under your orders" is a unit whose standing order you gave last ({@code Order.by}), so it all follows the
 * order after its giver steps off the post. Every check runs when its event fires, on the order's giver, so the skill
 * costs nothing per tick. Without Exile Core no one has the skill and nothing here changes play.
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class Commanding {
    public static final ResourceLocation ORDER_KILL = id("order_kill"), PLAN_RAISED = id("plan_raised"), BATTLE_HELD = id("battle_held");
    static final ResourceLocation ALARM_BELL = id("alarm_bell"), VETERAN = id("veteran");
    public static final int READ_THE_RAID = 20, RUNNERS = 45, RALLY_CRY = 70, VETERANS = 99;
    public static final double DOUBLE_TIME = 1.3, PAY_PARADE = 0.75, RALLY_REACH = 32;
    static final int RALLY_TICKS = 600, RALLY_EVERY = 6000, NOT_TODAY_EVERY = 6000;
    static final float SECOND_WIND = 4, NOT_TODAY_HEALTH = 2, VETERAN_STEP = 2, VETERAN_MOST = 10;
    static final String RALLIED = "exile_command.rallied", SPARED = "exile_command.spared";
    /** The mark Legends puts on an invasion's army (Core's turrets read it the same way). */
    static final String INVADER = "exile_legends_invasion";
    /** A battle's training counts this many hostiles felled at most. */
    static final int BATTLE_MOST = 5;
    /** Hostiles felled in each town at battle, by anyone; its end turns the count into training. Only towns at battle. */
    private static final Map<UUID, Integer> FELLED = new HashMap<>();

    private Commanding() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCommand.MODID, path);
    }

    /** The online player whose standing order this unit carries, if any. */
    @Nullable
    public static ServerPlayer giver(@Nullable Entity e) {
        if (!(e instanceof PathfinderMob m) || !(m.level() instanceof ServerLevel level) || !m.hasData(CommandRegistries.ORDER)) return null;
        return m.getData(CommandRegistries.ORDER).by().map(level.getServer().getPlayerList()::getPlayer).orElse(null);
    }

    /** Read the Raid (20): whether this commander's weak-points layer marks what each raider goes for. Always without Core. */
    public static boolean readsRaid(ServerLevel level, UUID commander) {
        if (!CoreSkills.present()) return true;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(commander);
        return p != null && CoreSkills.level(p) >= READ_THE_RAID;
    }

    /** Runners (45): a unit out of the post's sight still takes this commander's orders while it stands on the town's land. */
    public static boolean runners(Player player, Lookout look, Entity unit) {
        return player instanceof ServerPlayer p && look.land().contains(unit.getX(), unit.getZ()) && CoreSkills.level(p) >= RUNNERS;
    }

    /** Double Time: the speed a unit walks to its order's spot, a run for a commander with the perk. */
    public static double pace(PathfinderMob unit, double walk) {
        ServerPlayer p = giver(unit);
        return p != null && CoreSkills.has(p, "commanding.double_time") ? walk * DOUBLE_TIME : walk;
    }

    /** Pay Parade: the share of today's pay a soldier takes, three quarters while a commander with the perk is at its town's post. */
    public static double pay(ServerLevel level, PathfinderMob soldier) {
        UUID town = null;
        for (Map.Entry<UUID, Sessions.Session> e : Sessions.open().entrySet()) {
            if (e.getValue().dimension() != level.dimension()) continue;
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
            if (p == null || !CoreSkills.has(p, "commanding.pay_parade")) continue;
            if (town == null) town = SquadTowns.key(level, SquadTowns.home(level, soldier));
            if (SquadTowns.key(level, e.getValue().post()).equals(town)) return PAY_PARADE;
        }
        return 1;
    }

    /** A planned block raised by a builder trains whoever drew the plan, if they're online. */
    public static void planRaised(ServerLevel level, UUID drawer) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(drawer);
        if (p != null) CoreSkills.credit(p, PLAN_RAISED, 1);
    }

    /**
     * The town's alarm moved ({@code post/Alarms}). When a battle begins, the hostiles felled in the town start to be
     * counted. When it ends, every commander at the town's post trains, more for more felled. A battle where nothing
     * fell (a bell rung for nothing) trains no one.
     */
    public static void alarmMoved(ServerLevel level, UUID town, Alarm.State was, Alarm.State next) {
        if (next == Alarm.State.BATTLE) {
            FELLED.putIfAbsent(town, 0);
            return;
        }
        if (was != Alarm.State.BATTLE) return;
        int felled = FELLED.getOrDefault(town, 0);
        FELLED.remove(town);
        if (felled == 0) return;
        for (Map.Entry<UUID, Sessions.Session> e : Sessions.open().entrySet()) {
            if (e.getValue().dimension() != level.dimension() || !Alarms.town(level, e.getValue().post()).equals(town)) continue;
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
            if (p != null) CoreSkills.credit(p, BATTLE_HELD, Math.min(BATTLE_MOST, felled));
        }
    }

    /** The bonuses: harm dealt by units under your orders, and harm they take. */
    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent e) {
        ServerPlayer by = giver(e.getSource().getEntity());
        if (by != null) e.setAmount(e.getAmount() * (float) (1 + CoreSkills.bonus(by, "commanding.harm_dealt_units")));
        ServerPlayer mine = giver(e.getEntity());
        if (mine != null) e.setAmount(e.getAmount() * (float) (1 - CoreSkills.bonus(mine, "commanding.harm_taken_units")));
    }

    /** Steady Ranks: units under your orders can't be knocked back. */
    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent e) {
        ServerPlayer p = giver(e.getEntity());
        if (p != null && CoreSkills.has(p, "commanding.steady_ranks")) e.setCanceled(true);
    }

    /** Not Today for a falling unit; else the battle's count, then training, Second Wind and Veterans for the unit that felled a foe. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (spare(dead, e.getSource())) {
            e.setCanceled(true);
            return;
        }
        boolean raider = raider(dead);
        if (!FELLED.isEmpty() && (raider || dead instanceof Enemy) && dead.level() instanceof ServerLevel level) {
            FELLED.computeIfPresent(Alarms.town(level, dead.blockPosition()), (town, n) -> n + 1);
        }
        if (!(e.getSource().getEntity() instanceof PathfinderMob unit) || !unit.isAlive()) return;
        ServerPlayer p = giver(unit);
        if (p == null || !(raider || dead instanceof Enemy)) return;
        CoreSkills.credit(p, ORDER_KILL, raider ? 3 : 1);
        if (CoreSkills.has(p, "commanding.second_wind")) unit.heal(SECOND_WIND);
        if (raider && CoreSkills.level(p) >= VETERANS) promote(unit);
    }

    /** Rally Cry (70): ringing an alarm bell yourself, once every five minutes. */
    @SubscribeEvent
    public static void onRing(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)) return;
        if (!ALARM_BELL.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(e.getPos()).getBlock())) || CoreSkills.level(p) < RALLY_CRY) return;
        if (!ready(p, RALLIED, RALLY_EVERY)) return;
        rally(level, e.getPos(), p);
    }

    /** Every guard, and every unit under {@code p}'s orders, within 32 blocks of the bell hits harder and moves faster for 30 s. */
    public static int rally(ServerLevel level, BlockPos bell, ServerPlayer p) {
        int n = 0;
        for (PathfinderMob m : level.getEntitiesOfClass(PathfinderMob.class, new AABB(bell).inflate(RALLY_REACH), Roles::unit)) {
            if (!p.equals(giver(m)) && Roles.role(m) != RoleKind.GUARD) continue;
            m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, RALLY_TICKS));
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, RALLY_TICKS));
            n++;
        }
        return n;
    }

    /** Not Today (90): a unit under the orders of a commander with the perk is left at one heart, once every five minutes. */
    private static boolean spare(LivingEntity dead, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        ServerPlayer p = giver(dead);
        if (p == null || !CoreSkills.has(p, "commanding.not_today") || !ready(dead, SPARED, NOT_TODAY_EVERY)) return false;
        dead.setHealth(NOT_TODAY_HEALTH);
        ServerLevel level = (ServerLevel) dead.level();
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, dead.getX(), dead.getY(0.6), dead.getZ(), 24, 0.3, 0.5, 0.3, 0.3);
        level.playSound(null, dead.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 0.6F, 1.3F);
        return true;
    }

    /** Veterans (99): a heart of health for good for each raider felled, up to five. */
    private static void promote(PathfinderMob unit) {
        AttributeInstance hp = unit.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        AttributeModifier old = hp.getModifier(VETERAN);
        double had = old == null ? 0 : old.amount();
        if (had >= VETERAN_MOST) return;
        hp.removeModifier(VETERAN);
        hp.addPermanentModifier(new AttributeModifier(VETERAN, Math.min(VETERAN_MOST, had + VETERAN_STEP), AttributeModifier.Operation.ADD_VALUE));
        unit.heal(VETERAN_STEP);
    }

    /** An invasion's army or a vanilla raid's, by Legends' mark, so Command needs no Legends classes. */
    static boolean raider(LivingEntity e) {
        return e.getPersistentData().hasUUID(INVADER) || e instanceof Raider r && r.hasActiveRaid();
    }

    /** True, and marks now, when {@code key} on the entity was last marked at least {@code gap} ticks ago. */
    private static boolean ready(Entity holder, String key, long gap) {
        long now = holder.level().getGameTime();
        CompoundTag data = holder.getPersistentData();
        if (data.contains(key) && now - data.getLong(key) < gap) return false;
        data.putLong(key, now);
        return true;
    }
}
