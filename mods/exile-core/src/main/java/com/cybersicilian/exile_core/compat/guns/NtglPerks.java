package com.cybersicilian.exile_core.compat.guns;

import com.cybersicilian.exile.rules.AimSpread;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.combat.RangedAim;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.StillnessPerks;
import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.data.holders.WeaponMode;
import com.nukateam.ntgl.common.event.GunFireEvent;
import com.nukateam.ntgl.common.foundation.entity.ProjectileEntity;
import com.nukateam.ntgl.common.foundation.item.interfaces.IWeapon;
import com.nukateam.ntgl.common.network.ServerPlayHandler;
import com.nukateam.ntgl.common.network.message.weapon.C2SMessageShoot;
import com.nukateam.ntgl.common.util.util.WeaponStateHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Gunnery's perks on Create: Gunsmithing's guns, which run on NTGL (#2421). NTGL is compile-only: call {@link #init}
 * only when {@code ntgl} is loaded. Guns by item tag: {@code exile_core:weapons/sidearms} (flintlock, revolver),
 * {@code weapons/revolvers}, {@code weapons/launchers}, {@code weapons/heavy_guns} (gatling, launchers, ballistazooka,
 * blazegun).
 * <ul>
 *   <li><b>Snap Shot</b>: sprinting and switching to a loaded sidearm on the hotbar fires it at once, where you look.</li>
 *   <li><b>Fan the Hammer</b>: a crouched revolver shot with a free hand empties the rest of its cylinder in the same breath, each round
 *       thrown up to {@link #FAN_SPREAD} degrees wide.</li>
 *   <li><b>Last Round</b>: a kill by a round from the sidearm in your hand loads one round back into it.</li>
 *   <li><b>Backblast</b>: a launcher's shot throws you back, and every hostile within {@link #BLAST_REACH} blocks
 *       behind you is knocked off its feet.</li>
 *   <li><b>Two Guns</b>: without it, a gun in the off hand won't fire while the main hand holds a gun too (the shot is
 *       refused on the server, with a "no" cue); with it, both hands fire as NTGL has them.</li>
 *   <li><b>Hip Brace</b>: for everyone, a heavy gun's round fired while walking or sprinting strays up to
 *       {@link AimSpread#ON_THE_MOVE} degrees a spread off the line (crouch-walking and standing are steady); the perk
 *       takes that away, so a heavy gun fires on the move at standing aim.</li>
 * </ul>
 * NTGL's rounds are plain entities, not vanilla projectiles, so a round is told by its own class here.
 */
public final class NtglPerks {
    public static final String SNAP_SHOT = "gunnery.snap_shot", FAN = "gunnery.fan_the_hammer", LAST_ROUND = "gunnery.last_round",
            BACKBLAST = "gunnery.backblast", TWO_GUNS = "gunnery.two_guns", HIP_BRACE = "gunnery.hip_brace";
    static final TagKey<Item> SIDEARMS = tag("sidearms"), REVOLVERS = tag("revolvers"), LAUNCHERS = tag("launchers"),
            HEAVY = tag("heavy_guns");
    /** Two Guns' "no" cue at most this often (ticks), so a held trigger doesn't flood it. */
    static final long NO_EVERY = 20;
    /** Snap Shot waits this long after joining the world, so a pistol in hand at login or respawn stays quiet. */
    static final int SETTLED = 40;
    static final double FAN_SPREAD = 9, BLAST_REACH = 5, BEHIND = -0.5;
    static final float RECOIL = 0.9F, BLAST_PUSH = 1.2F;
    static final int KNOCKED_DOWN = 40;

    /** Fan the Hammer's own rounds are joining: leave them be. */
    private static boolean fanning;

    private NtglPerks() {}

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weapons/" + name));
    }

    public static void init() {
        NtglChamber.init();
        NeoForge.EVENT_BUS.addListener(NtglPerks::onSwitch);
        NeoForge.EVENT_BUS.addListener(NtglPerks::onRound);
        NeoForge.EVENT_BUS.addListener(NtglPerks::onFired);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, NtglPerks::onKill);
        NeoForge.EVENT_BUS.addListener(NtglPerks::onOffHand);
        NeoForge.EVENT_BUS.addListener(NtglPerks::onHeavyRound);
        NeoForge.EVENT_BUS.addListener(NtglPerks::impact);
        // a coated gun's oil rides its rounds, which are plain entities, not vanilla projectiles
        com.cybersicilian.exile_core.alchemy.ProjectileCoatings.reader(e -> e instanceof ProjectileEntity shot
                && shot.getShooter() instanceof net.minecraft.world.entity.LivingEntity l
                ? new com.cybersicilian.exile_core.alchemy.ProjectileCoatings.Shot(l, shot.getWeapon()) : null);
    }

    private static boolean has(ServerPlayer p, String perk) { return NicheActs.real(p) && ExileSkills.has(p, perk); }

    private static WeaponData data(ItemStack gun, ServerPlayer p) {
        return new WeaponData(gun, p).setWeaponMode(WeaponMode.PRIMARY);
    }

    private static final java.util.Map<ServerPlayer,Integer> SELECTED = new java.util.WeakHashMap<>();

    /** A change of the selected slot while sprinting is an intentional draw. Picking up an item is not. */
    private static void onSwitch(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        int selected = p.getInventory().selected;
        Integer previous = SELECTED.put(p,selected);
        if (previous == null || previous == selected || p.tickCount < SETTLED || !p.isSprinting() || !p.isAlive()
                || p.isSpectator() || p.isUsingItem() || p.containerMenu != p.inventoryMenu) return;
        ItemStack held = p.getMainHandItem();
        if (!held.is(SIDEARMS) || !has(p,SNAP_SHOT) || !WeaponStateHelper.hasAmmo(data(held,p))) return;
        ServerPlayHandler.handleShoot(new C2SMessageShoot(p.getId(), p.getYRot(), p.getXRot(), 0F, 0F,
                InteractionHand.MAIN_HAND, WeaponMode.PRIMARY), p);
    }

    /** Fan the Hammer: a revolver's round joining the world brings the rest of the cylinder a tick behind it. */
    private static void onRound(EntityJoinLevelEvent e) {
        if (fanning || e.loadedFromDisk() || !(e.getEntity() instanceof ProjectileEntity shot) || !(e.getLevel() instanceof ServerLevel level)
                || !(shot.getShooter() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !p.getOffhandItem().isEmpty()
                || shot.getWeapon() != p.getMainHandItem() || !shot.getWeapon().is(REVOLVERS) || !has(p, FAN)) return;
        ItemStack original = shot.getWeapon();
        EntityType<? extends Entity> type = shot.getType();
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount() + 1, () -> fan(level, p, type, original)));
    }

    private static void fan(ServerLevel level, ServerPlayer p, EntityType<? extends Entity> type, ItemStack original) {
        ItemStack gun = p.getMainHandItem();
        if (!p.isAlive() || p.level() != level || gun != original || !p.getOffhandItem().isEmpty()
                || !gun.is(REVOLVERS) || !has(p,FAN)) return;
        WeaponData data = data(gun, p);
        int left = WeaponStateHelper.getAmmoCount(data);
        if (left <= 0) return;
        RandomSource r = p.getRandom();
        fanning = true;
        try {
            for (int i = 0; i < left; i++) {
                ProjectileEntity round = new ProjectileEntity(type, level, data);
                Vec3 v = round.getDeltaMovement();
                if (v.lengthSqr() > 1.0E-6) round.setDeltaMovement(RangedAim.turn(v, Math.toRadians(r.nextDouble() * FAN_SPREAD), r));
                if (!level.addFreshEntity(round)) break;
                WeaponStateHelper.setAmmoCount(data, left - i - 1);
            }
        } finally {
            fanning = false;
        }
        level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.4F, 1.8F);
    }

    /** Backblast. */
    private static void onFired(GunFireEvent.Post e) {
        if (e.isClient() || !(e.getEntity() instanceof ServerPlayer p) || !e.getStack().is(LAUNCHERS) || !has(p, BACKBLAST)) return;
        Vec3 look = p.getLookAngle();
        p.setDeltaMovement(p.getDeltaMovement().add(look.x * -RECOIL, 0.25, look.z * -RECOIL));
        p.hurtMarked = true;   // the client owns its player's motion: send the throw
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(BLAST_REACH), m -> m.isAlive() && m instanceof Enemy)) {
            Vec3 to = m.position().subtract(p.position());
            if (to.lengthSqr() > BLAST_REACH * BLAST_REACH || to.normalize().dot(look) > BEHIND) continue;
            m.knockback(BLAST_PUSH, -to.x, -to.z);
            m.hurtMarked = true;
            m.getNavigation().stop();
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, KNOCKED_DOWN, 4), p);
        }
        if (p.level() instanceof ServerLevel level) {
            Vec3 back = p.position().add(look.scale(-1.5)).add(0, 1, 0);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, back.x, back.y, back.z, 20, 0.6, 0.4, 0.6, 0.05);
        }
    }

    private static boolean carried(ServerPlayer p,ItemStack gun) {
        for (int i = 0; i < p.getInventory().getContainerSize(); ++i)
            if (p.getInventory().getItem(i) == gun) return true;
        return false;
    }

    /** A live NTGL shot retains its firing stack, including off-hand shots. Never pay a replacement gun. */
    private static void onKill(LivingDeathEvent e) {
        if (e.isCanceled() || !(e.getSource().getEntity() instanceof ServerPlayer p)
                || !(e.getSource().getDirectEntity() instanceof ProjectileEntity shot) || shot.getShooter() != p
                || e.getEntity() == p || !has(p, LAST_ROUND)) return;
        ItemStack gun = shot.getWeapon();
        if (gun == null || !gun.is(SIDEARMS) || !carried(p,gun)) return;
        WeaponData data = data(gun, p);
        if (WeaponStateHelper.isWeaponFull(data)) return;
        WeaponStateHelper.addAmmo(data, 1);
        p.level().playSound(null, p.blockPosition(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    /** Two Guns: an off-hand shot beside a gun in the main hand is refused without the perk. */
    private static void onOffHand(GunFireEvent.Pre e) {
        if (!e.isClient() && e.getEntity() instanceof ServerPlayer shooter &&
                com.cybersicilian.exile_core.skills.FieldShots.safety(shooter,e.getStack())) {
            e.setCanceled(true);
            return;
        }
        if (e.isClient() || e.getHand() != InteractionHand.OFF_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !(p.getMainHandItem().getItem() instanceof IWeapon) || ExileSkills.has(p, TWO_GUNS)) return;
        e.setCanceled(true);
        if (NicheActs.rationed(p, "two_guns", NO_EVERY)) Cue.no(p, Why.UNSKILLED);
    }

    /** Hip Brace: a heavy gun's round fired on the move strays wide, unless its shooter holds the perk. */
    public static boolean weapon(ItemStack s) { return s.getItem() instanceof IWeapon; }
    public static boolean loaded(ItemStack gun, ServerPlayer p) {
        return gun.getItem() instanceof IWeapon && WeaponStateHelper.hasAmmo(data(gun,p));
    }

    public static boolean unload(ItemStack gun, ServerPlayer p) {
        if (!loaded(gun,p)) return false;
        var d = data(gun,p);
        var ammo = WeaponStateHelper.getCurrentAmmo(d);
        if (WeaponStateHelper.isAmmoIgnored(d) || ammo == null || !ammo.canReturnAmmo()) return false;
        ItemStack round = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ammo.getId()));
        if (round.isEmpty() || !ammo.isAcceptable(round) || ammo.getValue(round) != 1) return false;
        WeaponStateHelper.setAmmoCount(d, WeaponStateHelper.getAmmoCount(d)-1);
        if (!p.addItem(round)) p.drop(round,false);
        return true;
    }

    public static boolean heavy(ItemStack gun) { return gun.is(HEAVY); }
    public static boolean sidearm(ItemStack gun) { return gun.is(SIDEARMS); }

    public static float shotSpeed(ServerPlayer p, ItemStack gun) {
        if (!weapon(gun) || !loaded(gun,p)) return 0;
        var config = WeaponStateHelper.getProjectileConfig(data(gun,p));
        return config == null ? 0 : config.getSpeed();
    }

    private static void impact(com.nukateam.ntgl.common.event.GunProjectileHitEvent event) {
        var shot = event.getProjectile();
        if (!event.isCanceled() && shot.getShooter() instanceof ServerPlayer owner
                && event.getRayTrace() instanceof net.minecraft.world.phys.EntityHitResult entity
                && com.cybersicilian.exile_core.skills.GunsmithShots.protectedAlly(owner,entity.getEntity(),shot)) {
            event.setCanceled(true);
            return;
        }
        if (!event.isCanceled() && shot.getShooter() instanceof ServerPlayer
                && event.getRayTrace() instanceof net.minecraft.world.phys.EntityHitResult)
            com.cybersicilian.exile_core.skills.WarningShots.impact(shot,event.getRayTrace());
        if (event.isCanceled() || !(shot.getShooter() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !(event.getRayTrace() instanceof net.minecraft.world.phys.BlockHitResult hit)
                || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        ItemStack gun = shot.getWeapon();
        if (gun == null || gun.isEmpty()) return;
        if (!gun.is(LAUNCHERS) && com.cybersicilian.exile_core.skills.ArmsPerks.through(p,p.level().getBlockState(hit.getBlockPos()))) {
            event.setCanceled(true);
            return;
        }
        com.cybersicilian.exile_core.skills.WarningShots.impact(shot,hit);
        if (carried(p,gun) && !gun.is(SIDEARMS))
            com.cybersicilian.exile_core.skills.GunPractice.strike(p,gun,shot,hit.getBlockPos());
    }

    private static void onHeavyRound(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof ProjectileEntity shot)
                || !(shot.getShooter() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack gun = shot.getWeapon();
        if (gun == null || gun.isEmpty()) return;
        com.cybersicilian.exile_core.skills.WarningShots.launch(p,shot);
        boolean braced = com.cybersicilian.exile_core.skills.GunsmithShots.fire(p,shot,gun);
        if (fanning) return;
        com.cybersicilian.exile_core.skills.FieldShots.round(p,shot,gun);
        com.cybersicilian.exile_core.skills.GunneryRest.mark(p,shot);
        com.cybersicilian.exile_core.skills.GunPractice.fire(p,gun,shot,gun.is(SIDEARMS),
                shot.getProjectile().isGravity() ? shot.getModifiedGravity() : 0);
        if (gun.is(LAUNCHERS)) shot.getPersistentData().putUUID("exile_launcher_owner",p.getUUID());
        if (braced || !gun.is(HEAVY) || !onTheMove(p) || ExileSkills.has(p, HIP_BRACE)) return;
        Vec3 v = shot.getDeltaMovement();
        if (v.lengthSqr() < 1.0E-6) return;
        double stray = Math.abs(AimSpread.onTheMove(p.getRandom().nextGaussian()));
        shot.setDeltaMovement(RangedAim.turn(v, Math.toRadians(stray), p.getRandom()));
    }

    /** Walking or sprinting this tick; standing, or creeping crouched, is not. */
    static boolean onTheMove(ServerPlayer p) {
        return p.isSprinting() || (!p.isShiftKeyDown() && StillnessPerks.stillTicks(p) == 0);
    }
}
