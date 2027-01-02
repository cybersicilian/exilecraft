package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.SkillActs;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * Perks on what fights for you and what you fire (#2421). Minions are {@code #exile_core:minions} (the warband and
 * the constructs) owned by you; rounds are gun shots ({@link CombatEvents#shotSkill} Gunnery).
 * <ul>
 *   <li><b>Summoning's Baton Mark</b>: a whip's hit turns every minion of yours within 32 blocks on that foe.</li>
 *   <li><b>Summoning's Swap</b>: sneak-use an empty hand on a minion of yours and you trade places.</li>
 *   <li><b>Summoning's Salvage</b>: what a creature your minion killed drops comes to your feet.</li>
 *   <li><b>Gunnery's Suppress</b>: a foe your rounds hit three times within three seconds is pinned: it won't advance
 *       for a second (not a boss).</li>
 *   <li><b>Gunnery's Through and Through</b>: your rounds pass through wood, glass and leaves.</li>
 *   <li><b>Gunnery's Shell Shock</b>: a blast from your round leaves every foe it reaches deafened: it loses track of
 *       you and staggers two seconds.</li>
 *   <li><b>Siegecraft's Counter Battery</b>: a creature's shell or blast that goes off within 8 blocks of you marks
 *       whoever fired it: it glows for ten seconds.</li>
 * </ul>
 */
public final class ArmsPerks {
    public static final String BATON = "summoning.baton_mark", SWAP = "summoning.swap", SALVAGE = "summoning.salvage",
            SUPPRESS = "gunnery.suppress", THROUGH = "gunnery.through_and_through", SHELL_SHOCK = "gunnery.shell_shock",
            COUNTER = "siegecraft.counter_battery";
    static final double BATON_REACH = 32, COUNTER_REACH = 8;
    static final int SUPPRESS_HITS = 3, SUPPRESS_WINDOW = 60, PINNED = 20, SHOCKED = 40, MARKED = 200;

    /** Suppress: for each foe, the time of its first recent hit and how many since. */
    private static final Map<LivingEntity, long[]> UNDER_FIRE = new WeakHashMap<>();

    private record Shock(UUID shooter,long until) {}
    private static final Map<Mob,Shock> SHAKEN = new WeakHashMap<>();

    private static void regain(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || event.getNewAboutToBeSetTarget() == null) return;
        var shock = SHAKEN.get(mob);
        if (shock == null) return;
        if (mob.level().getGameTime() >= shock.until()) SHAKEN.remove(mob);
        else if (shock.shooter().equals(event.getNewAboutToBeSetTarget().getUUID())) event.setCanceled(true);
    }

    private ArmsPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ArmsPerks::onHit);
        NeoForge.EVENT_BUS.addListener(ArmsPerks::onUseEntity);
        NeoForge.EVENT_BUS.addListener(ArmsPerks::onDrops);
        NeoForge.EVENT_BUS.addListener(ArmsPerks::onImpact);
        NeoForge.EVENT_BUS.addListener(ArmsPerks::onBlast);
        NeoForge.EVENT_BUS.addListener(ArmsPerks::regain);
    }

    private static boolean has(ServerPlayer p, String perk) { return NicheActs.real(p) && ExileSkills.has(p, perk); }

    private static boolean room(Entity e, Vec3 to) {
        var box = e.getBoundingBox().move(to.subtract(e.position()));
        return !e.isPassenger() && !e.isVehicle() && e.level().getWorldBorder().isWithinBounds(box)
                && !e.level().getBlockCollisions(e,box).iterator().hasNext();
    }

    /** The gunner behind a round, or null. */
    private static ServerPlayer gunner(Entity direct) {
        if (!(direct instanceof Projectile shot) || !(shot.getOwner() instanceof ServerPlayer p)) return null;
        return CombatEvents.shotSkill(shot, p) == Skill.GUNNERY ? p : null;
    }

    /** Baton Mark and Suppress. */
    private static void onHit(LivingDamageEvent.Post e) {
        LivingEntity foe = e.getEntity();
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getSource().getDirectEntity() == p && foe != p
                && CombatEvents.classOf(p.getMainHandItem()) == Skill.SUMMONING && has(p, BATON)) {
            if (e.getNewDamage() > 0 && !(foe instanceof Mob pet && FieldOrders.mine(pet,p)) && !SentinelPerks.ally(p,foe)) {
                for (Mob m : FieldOrders.units(p)) if (m != foe && m.canAttack(foe)) m.setTarget(foe);
            }
        }
        // NTGL's custom explosion damages entities without posting ExplosionEvent.Detonate.
        if (e.getNewDamage()>0 && e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
            var owner = launcherOwner(e.getSource().getDirectEntity());
            if (owner != null && has(owner,SHELL_SHOCK)) shock(owner,foe);
        }
        ServerPlayer gunner = gunner(e.getSource().getDirectEntity());
        if (gunner == null && e.getSource().getEntity() instanceof ServerPlayer shooter && e.getSource().getDirectEntity() != null
                && CombatEvents.skillFor(e.getSource(), shooter) == Skill.GUNNERY) {
            gunner = shooter;   // NTGL rounds are plain entities, not projectiles
        }
        if (gunner == null || e.getNewDamage() <= 0 || foe == gunner || foe.isAlliedTo(gunner) || SentinelPerks.ally(gunner,foe)
                || foe.getType().is(Tags.EntityTypes.BOSSES) || !has(gunner, SUPPRESS)) return;
        long now = foe.level().getGameTime();
        long[] fire = UNDER_FIRE.get(foe);
        if (fire == null || now - fire[0] > SUPPRESS_WINDOW) fire = new long[] {now, 0};
        fire[1]++;
        UNDER_FIRE.put(foe, fire);
        if (fire[1] >= SUPPRESS_HITS) {
            if (foe instanceof Mob m) m.getNavigation().stop();
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PINNED, 9), gunner);
        }
    }

    /** Swap. */
    private static void onUseEntity(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !e.getItemStack().isEmpty() || !(e.getTarget() instanceof Mob unit) || !FieldOrders.mine(unit,p)
                || !unit.isAlive() || !has(p, SWAP) || !room(unit,p.position()) || !room(p,unit.position())) return;
        Entity minion = e.getTarget();
        Vec3 mine = p.position(), theirs = minion.position();
        p.teleportTo(theirs.x, theirs.y, theirs.z);
        minion.teleportTo(mine.x, mine.y, mine.z);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 1.4F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Salvage. */
    private static void onDrops(LivingDropsEvent e) {
        Entity killer = e.getSource().getEntity();
        if (!(killer instanceof Mob unit) || !(e.getEntity().level() instanceof ServerLevel level)) return;
        UUID owner = Servants.ownerOf(unit);
        if (owner == null && unit instanceof OwnableEntity o) owner = o.getOwnerUUID();
        if (owner == null || !(level.getPlayerByUUID(owner) instanceof ServerPlayer p)
                || !FieldOrders.mine(unit,p) || !has(p, SALVAGE)) return;
        for (var drop : e.getDrops()) drop.getPersistentData().putUUID("exile_salvage", unit.getUUID());
        PerkAction.start(unit,"salvage",600);
    }

    /** Through and Through: a round's hit on wood, glass or leaves doesn't stop it. */
    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getRayTraceResult() instanceof BlockHitResult hit)) return;
        ServerPlayer p = gunner(e.getProjectile());
        if (p == null) return;
        BlockState s = e.getProjectile().level().getBlockState(hit.getBlockPos());
        if (through(p,s)) e.setCanceled(true);
    }

    public static boolean through(ServerPlayer p, BlockState s) {
        boolean soft = s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(Tags.Blocks.GLASS_BLOCKS)
                || s.is(Tags.Blocks.GLASS_PANES) || s.is(BlockTags.WOODEN_DOORS) || s.is(BlockTags.WOODEN_TRAPDOORS) || s.is(BlockTags.WOODEN_FENCES);
        return soft && has(p, THROUGH);
    }

    /** Shell Shock and Counter Battery. */
    private static void onBlast(ExplosionEvent.Detonate e) {
        Entity source = e.getExplosion().getDirectSourceEntity();
        var gunner = launcherOwner(source);
        if (gunner != null && has(gunner,SHELL_SHOCK))
            for (Entity target : e.getAffectedEntities()) shock(gunner,target);
        if (source instanceof Projectile shot && e.getLevel() instanceof ServerLevel level) counter(level, shot, e.getExplosion().center());
    }

    private static ServerPlayer launcherOwner(Entity source) {
        if (source == null || !source.getPersistentData().hasUUID("exile_launcher_owner")) return null;
        var owner = source.getPersistentData().getUUID("exile_launcher_owner");
        return source.level().getPlayerByUUID(owner) instanceof ServerPlayer p ? p : null;
    }

    private static void shock(ServerPlayer gunner, Entity target) {
        if (!(target instanceof Mob m) || m.getType().is(Tags.EntityTypes.BOSSES) || m.isAlliedTo(gunner)
                || SentinelPerks.ally(gunner,m) || !(m instanceof net.minecraft.world.entity.monster.Enemy) && m.getTarget()!=gunner) return;
        if (m.getTarget()==gunner) {
            m.setTarget(null);
            m.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
            m.getNavigation().stop();
        }
        SHAKEN.put(m,new Shock(gunner.getUUID(),m.level().getGameTime()+SHOCKED));
        m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SHOCKED, 2), gunner);
        m.addEffect(new MobEffectInstance(MobEffects.CONFUSION, SHOCKED, 0), gunner);
    }

    static void counter(ServerLevel level, Projectile shot, Vec3 impact) {
        var info = shot.getPersistentData().getCompound("exile_actions");
        if (info.getBoolean("counter_called")) return;
        if (!info.contains("exile_muzzle") && !(shot.getOwner() instanceof net.minecraft.world.entity.monster.Enemy)) return;
        info.putBoolean("counter_called", true);
        Entity firer = info.hasUUID("exile_shooter") ? level.getEntity(info.getUUID("exile_shooter")) : shot.getOwner();
        var from = info.contains("exile_muzzle") ? net.minecraft.core.BlockPos.of(info.getLong("exile_muzzle"))
                : shot.getOwner().blockPosition();
        for (var p : level.players()) {
            if (p.distanceToSqr(impact) > COUNTER_REACH * COUNTER_REACH || p == firer
                    || firer != null && (p.isAlliedTo(firer) || SentinelPerks.ally(p, firer)) || !has(p, COUNTER)) continue;
            FeatKit.guide(p, from);
        }
    }
}
