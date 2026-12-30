package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks for going unseen and unheard-of (#2421), checked once a second:
 * <ul>
 *   <li><b>Sneaking's Vanish</b>: crouched, a foe after you that loses sight of you loses you at once.</li>
 *   <li><b>Sneaking's Tail</b>: a foe you follow unseen (behind it, within 16 blocks, it not after you) for ten
 *       seconds is marked: it glows for thirty.</li>
 *   <li><b>Improvised Armour's Just a Barrel</b>: crouched with a barrel on your head, no creature takes you as its
 *       mark (bosses aside).</li>
 *   <li><b>Spelunking's Cave Ears</b>: in the dark underground, you hear water and lava moving within 6 blocks behind
 *       the walls, from where it runs; only you hear it.</li>
 * </ul>
 */
public final class UnseenPerks {
    public static final String VANISH = "sneaking.vanish", TAIL = "sneaking.tail", BARREL = "improvised_armour.just_a_barrel",
            CAVE_EARS = "spelunking.cave_ears";
    static final double TAIL_RANGE = 16, BEHIND_DOT = 0.3;
    static final int TAIL_SECONDS = 10, MARKED = 600, EARS = 6, DARK = 4;

    /** Tail: for each player, how many seconds they've followed each foe. */
    private static final Map<ServerPlayer, Map<UUID, Integer>> FOLLOWED = new WeakHashMap<>();

    private UnseenPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(UnseenPerks::onTick);
        NeoForge.EVENT_BUS.addListener(UnseenPerks::onTarget);
    }

    private static final net.minecraft.resources.ResourceLocation COSTUME =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_core","barrel_costume");

    /** Tracking clients receive the equipment and transient attribute together, including late arrivals. */
    static boolean disguised(net.minecraft.world.entity.player.Player p) {
        return p.isCrouching() && p.getItemBySlot(EquipmentSlot.HEAD).is(Items.BARREL)
                && p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).hasModifier(COSTUME);
    }

    private static boolean barrel(ServerPlayer p) {
        return p.isCrouching() && p.getItemBySlot(EquipmentSlot.HEAD).is(Items.BARREL) && ExileSkills.has(p, BARREL);
    }

    /** Just a Barrel. */
    private static void onTarget(LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && !e.getEntity().getType().is(Tags.EntityTypes.BOSSES)
                && NicheActs.real(p) && barrel(p)) {
            e.setCanceled(true);
        }
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var speed=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        boolean hide=barrel(p) && NicheActs.real(p);
        boolean changed=hide!=speed.hasModifier(COSTUME);
        if (changed) {
            if (hide) speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    COSTUME,0,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
            else speed.removeModifier(COSTUME);
        }
        if (changed && hide) for (Mob m:MovePerks.chasers(p))
            if (!m.getType().is(Tags.EntityTypes.BOSSES)) MovePerks.lose(m);
        if (p.tickCount % 20 != 0 || !NicheActs.real(p)) return;
        if (p.isCrouching() && ExileSkills.has(p, VANISH)) vanish(p);
        if (barrel(p)) for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16),
                m -> m.getTarget() == p && !m.getType().is(Tags.EntityTypes.BOSSES))) m.setTarget(null);
        if (ExileSkills.has(p, TAIL)) tail(p);
        else FOLLOWED.remove(p);
        if (p.tickCount % 60 == 0 && ExileSkills.has(p, CAVE_EARS)) listen(p);
    }

    private static void vanish(ServerPlayer p) {
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32),
                m -> m.getTarget() == p && !m.getType().is(Tags.EntityTypes.BOSSES) && !m.hasLineOfSight(p))) {
            m.setTarget(null);
            m.getNavigation().stop();
        }
    }

    private static void tail(ServerPlayer p) {
        Map<UUID, Integer> seen = FOLLOWED.computeIfAbsent(p, k -> new HashMap<>());
        Map<UUID, Integer> now = new HashMap<>();
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(TAIL_RANGE), m -> m instanceof Enemy && m.isAlive())) {
            if (m.getTarget() == p || !p.hasLineOfSight(m)) continue;
            Vec3 toMe = p.position().subtract(m.position()).multiply(1, 0, 1);
            if (toMe.lengthSqr() < 1e-4 || toMe.normalize().dot(m.getLookAngle().multiply(1, 0, 1).normalize()) > -BEHIND_DOT) continue;
            int secs = seen.getOrDefault(m.getUUID(), 0) + 1;
            if (secs == TAIL_SECONDS) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARKED, 0, false, false));
            now.put(m.getUUID(), secs);
        }
        FOLLOWED.put(p, now);
    }

    /** Cave Ears: one running water and one running lava, the nearest of each hidden behind the rock. */
    private static void listen(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        if (p.level().canSeeSky(at) || p.level().getBrightness(LightLayer.BLOCK, at) > DARK) return;
        BlockPos water = null, lava = null;
        double wd = Double.MAX_VALUE, ld = Double.MAX_VALUE;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-EARS, -EARS, -EARS), at.offset(EARS, EARS, EARS))) {
            FluidState f = p.level().getFluidState(q);
            if (f.isEmpty() || f.isSource()) continue;
            double d = q.distSqr(at);
            if (f.is(FluidTags.WATER) && d < wd) { wd = d; water = q.immutable(); }
            else if (f.is(FluidTags.LAVA) && d < ld) { ld = d; lava = q.immutable(); }
        }
        if (water != null) hear(p, water, SoundEvents.WATER_AMBIENT);
        if (lava != null) hear(p, lava, SoundEvents.LAVA_AMBIENT);
    }

    private static void hear(ServerPlayer p, BlockPos from, SoundEvent sound) {
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.AMBIENT,
                from.getX() + 0.5, from.getY() + 0.5, from.getZ() + 0.5, 0.6F, 0.8F, p.getRandom().nextLong()));
    }
}
