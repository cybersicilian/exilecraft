package com.cybersicilian.exile_core.skills.client;

import com.cybersicilian.exile_core.combat.RangedGear;
import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_core.defense.TurretBlock;
import com.cybersicilian.exile_core.skills.FightSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The fight perks the client draws or steers itself (#2421; which the local player holds comes from {@link FightSync}):
 * <ul>
 *   <li><b>Archery's Arc Shot</b>: while you draw a bow, the arrow's path is traced in motes from your eye to where it
 *       would land, by vanilla's own flight (speed three times the draw's power, drag 0.99, gravity 0.05 a tick). It
 *       shows the true line; a novice's stray ({@code combat.RangedAim}) still turns the real arrow off it.</li>
 *   <li><b>Archery's Quick Draw</b>: drawing a bow or crossbow while you sprint no longer cuts you to a walk; vanilla
 *       slows a player using an item to a fifth, after this event, so the input is raised fivefold first.</li>
 *   <li><b>Siegecraft's Field of Fire</b>: holding a turret or fire control and looking at a block, a ring of motes
 *       at that block shows how far the turret would reach placed there.</li>
 * </ul>
 */
public final class FightClient {
    /** Vanilla's slow while using an item ({@code LocalPlayer.aiStep}). */
    static final float USE_SLOW = 0.2F;
    /** Arc Shot: ticks of flight traced, a mote every this many ticks, and how often the trace is redrawn. */
    static final int ARC_TICKS = 80, ARC_EVERY = 2, REDRAW = 4;
    static final double DRAG = 0.99, GRAVITY = 0.05;
    /** Field of Fire: how far you may look to set the ring, how often it is redrawn, and motes on the ring. */
    static final double LOOK_REACH = 8;
    static final int RING_EVERY = 10, RING_MOTES = 72;

    private FightClient() {}

    public static void init() {
        PuppetRenderer.init();
        NeoForge.EVENT_BUS.addListener(FightClient::onInput);
        NeoForge.EVENT_BUS.addListener(FightClient::onTick);
    }

    /** Quick Draw. */
    private static void onInput(MovementInputUpdateEvent e) {
        if (!(e.getEntity() instanceof LocalPlayer p) || !p.isUsingItem() || !p.isSprinting() || p.isPassenger()
                || !FightSync.clientHas(FightSync.QUICK_DRAW)) return;
        ItemStack using = p.getUseItem();
        if (!RangedGear.launcher(using)) return;
        e.getInput().forwardImpulse /= USE_SLOW;
        e.getInput().leftImpulse /= USE_SLOW;
    }

    private static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.isPaused()) return;
        if (p.tickCount % REDRAW == 0 && p.isUsingItem() && RangedGear.bow(p.getUseItem())
                && FightSync.clientHas(FightSync.ARC_SHOT)) arc(mc.level, p);
        if (p.tickCount % RING_EVERY == 0 && FightSync.clientHas(FightSync.FIELD_OF_FIRE)) ring(mc, p);
    }

    /** Arc Shot: the flight of the arrow a release now would loose. */
    private static void arc(ClientLevel level, LocalPlayer p) {
        var draw = RangedGear.draw(p.getUseItem(), p, p.getTicksUsingItem());
        if (!draw.ready()) return;
        Vec3 at = p.getEyePosition().add(0, -0.1, 0);
        Vec3 motion = p.getKnownMovement();
        Vec3 v = p.getLookAngle().scale(draw.power() * 3.0)
                .add(motion.x, p.onGround() ? 0 : motion.y, motion.z);
        for (int t = 1; t <= ARC_TICKS; t++) {
            Vec3 next = at.add(v);
            HitResult hit = level.clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            var segment = new net.minecraft.world.phys.AABB(at, hit.getLocation()).inflate(1);
            var entity = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level, p, at,
                    hit.getLocation(), segment, other -> other != p && other.canBeHitByProjectile()
                            && !other.isPassengerOfSameVehicle(p));
            if (entity != null) hit = entity;
            if (hit.getType() != HitResult.Type.MISS) {
                Vec3 end = hit.getLocation();
                level.addParticle(ParticleTypes.CRIT, end.x, end.y, end.z, 0, 0.05, 0);
                return;
            }
            boolean wet = level.getFluidState(BlockPos.containing(at)).is(net.minecraft.tags.FluidTags.WATER);
            at = next;
            v = v.scale(wet ? .6 : DRAG).add(0, -GRAVITY, 0);
            if (t % ARC_EVERY == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 0, 0, 0);
        }
    }

    /** Field of Fire: the reach of the turret in hand, round the block it would stand on. */
    private static void ring(Minecraft mc, LocalPlayer p) {
        Turrets.Profile profile = profile(p.getMainHandItem());
        if (profile == null) return;
        HitResult look = p.pick(LOOK_REACH, 0, false);
        if (!(look instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos stand = hit.getBlockPos().relative(hit.getDirection());
        Vec3 c = Vec3.atBottomCenterOf(stand);
        double r = profile.range();
        int motes = (int) Math.max(RING_MOTES, r * 4);
        for (int i = 0; i < motes; i++) {
            double a = Math.PI * 2 * i / motes;
            mc.level.addAlwaysVisibleParticle(ParticleTypes.HAPPY_VILLAGER, c.x + Math.cos(a) * r, c.y + 0.6, c.z + Math.sin(a) * r, 0, 0, 0);
        }
    }

    /** The ballistics of the turret a stack would place, or null when it places none. */
    static Turrets.Profile profile(ItemStack held) {
        if (!(held.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof TurretBlock turret)) return null;
        return switch (turret.kind()) {
            case ARROW -> Turrets.ARROW;
            case COIN -> Turrets.COIN;
            case GUN -> Turrets.GUN;
            case CANNON -> Turrets.CANNON;
        };
    }
}
