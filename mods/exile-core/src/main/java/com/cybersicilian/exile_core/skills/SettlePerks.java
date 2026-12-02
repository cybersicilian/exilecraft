package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.SicknessSources;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * Settle-area perk verbs that hook straight into vanilla play (#98). Each is one node of a skill's table:
 * <ul>
 *   <li>Mining, Delver: Dust Mask ({@code mining.dust_mask}) counts as a dust mask against mining dust only
 *       ({@code #exile_core:dust_masks}, the tag the dust source in {@code exile/exposure/core.json} names); Stoneheart
 *       ({@code mining.stoneheart}) sees in the dark underground, out of the sky's reach and below sea level or in a
 *       world with no sky.</li>
 *   <li>Mining, Hewer: Tunneler ({@code mining.tunneler}): breaking soft stone ({@code #exile_core:soft_stone}) at foot or
 *       head height with the right tool takes the block above or below it too, a 1x2 passage in one swing.</li>
 *   <li>Hunting, Tracker: Blood Trail ({@code hunting.blood_trail}): a wounded animal leaves drops of blood only the
 *       tracker sees, its last {@value #TRAIL_POINTS} steps.</li>
 *   <li>Hunting, Stalker: Still Hunt ({@code hunting.still_hunt}): after {@value #STILL_TICKS} ticks standing still,
 *       animals no longer see the hunter beyond arm's reach; Clean Kill ({@code hunting.clean_kill}): a blow on an
 *       animal that has not been hurt and is not after the hunter kills it outright; Apex ({@code hunting.apex}):
 *       predators ({@code #exile_core:hunt/predators}) never take the hunter as a target until the hunter strikes.</li>
 *   <li>Husbandry, Apiarist: Smoker ({@code husbandry.smoker}): bees never turn on the keeper unless the keeper hits
 *       one, so a hive gives up its honey without stings.</li>
 * </ul>
 * Agility's Vault and Kick Off open ParCool actions ({@code AgilityRules.PARCOOL_PERKS}); Pace Setter is in
 * {@code Stamina}.
 */
public final class SettlePerks {
    public static final String DUST_MASK = "mining.dust_mask", STONEHEART = "mining.stoneheart", TUNNELER = "mining.tunneler";
    public static final String BLOOD_TRAIL = "hunting.blood_trail", STILL_HUNT = "hunting.still_hunt";
    public static final String CLEAN_KILL = "hunting.clean_kill", APEX = "hunting.apex", SMOKER = "husbandry.smoker";

    public static final TagKey<Item> DUST_MASKS = TagKey.create(Registries.ITEM, id("dust_masks"));
    public static final TagKey<Block> SOFT_STONE = TagKey.create(Registries.BLOCK, id("soft_stone"));
    public static final TagKey<EntityType<?>> PREDATORS = TagKey.create(Registries.ENTITY_TYPE, id("hunt/predators"));

    /** Ticks between the per-player checks (Stoneheart, Blood Trail, Still Hunt). */
    static final int CHECK_TICKS = 10;
    /** Stoneheart's night vision: renewed while underground, never short enough to flicker. */
    static final int SIGHT_TICKS = 400;
    static final int STILL_TICKS = 40;
    static final int TRAIL_POINTS = 16;
    static final double TRAIL_RADIUS = 32;
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.55f, 0.03f, 0.03f), 0.8f);

    /** Where each wounded animal has been lately, newest last. */
    private static final Map<LivingEntity, Deque<Vec3>> TRAILS = new WeakHashMap<>();
    /** Each hunter's last position and the tick they stopped moving there. */
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
    private static final Map<UUID, Long> STILL_SINCE = new HashMap<>();
    /** Set while Tunneler breaks its second block, so that break doesn't cut a third. */
    private static boolean tunnelling;

    public SettlePerks() {
        SicknessSources.shielding(DUST_MASKS, p -> ExileSkills.has(p, DUST_MASK));
    }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || p.tickCount % CHECK_TICKS != 0) return;
        stoneheart(p);
        if (ExileSkills.has(p, BLOOD_TRAIL)) bloodTrail(p);
        Vec3 now = p.position(), before = LAST_POS.put(p.getUUID(), now);
        if (before == null || before.distanceToSqr(now) > 0.0025) STILL_SINCE.put(p.getUUID(), p.serverLevel().getGameTime());
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        LAST_POS.remove(e.getEntity().getUUID());
        STILL_SINCE.remove(e.getEntity().getUUID());
    }

    /** Whether the player is somewhere Stoneheart sees: no open sky, and below sea level or in a skyless world. */
    static boolean underground(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos eyes = BlockPos.containing(p.getEyePosition());
        return !level.canSeeSky(eyes) && (eyes.getY() < level.getSeaLevel() || !level.dimensionType().hasSkyLight());
    }

    private static void stoneheart(ServerPlayer p) {
        MobEffectInstance had = p.getEffect(MobEffects.NIGHT_VISION);
        boolean ours = had != null && had.isAmbient() && !had.isVisible() && had.getDuration() <= SIGHT_TICKS;
        if (ExileSkills.has(p, STONEHEART) && underground(p)) {
            if (had == null || ours) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SIGHT_TICKS, 0, true, false, false));
        } else if (ours) {
            p.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    private static void bloodTrail(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (Animal a : level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(TRAIL_RADIUS),
                a -> a.isAlive() && a.getHealth() < a.getMaxHealth())) {
            Deque<Vec3> trail = TRAILS.computeIfAbsent(a, k -> new ArrayDeque<>());
            if (trail.isEmpty() || trail.peekLast().distanceToSqr(a.position()) > 0.5) {
                trail.addLast(a.position());
                if (trail.size() > TRAIL_POINTS) trail.removeFirst();
            }
            for (Vec3 at : trail) level.sendParticles(p, BLOOD, false, at.x, at.y + 0.05, at.z, 1, 0.15, 0, 0.15, 0);
        }
    }

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent e) {
        if (tunnelling || !(e.getPlayer() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        BlockState state = e.getState();
        if (!state.is(SOFT_STONE) || !p.hasCorrectToolForDrops(state) || !ExileSkills.has(p, TUNNELER)) return;
        int feet = p.getBlockY();
        BlockPos pos = e.getPos();
        BlockPos other = pos.getY() == feet ? pos.above() : pos.getY() == feet + 1 ? pos.below() : null;
        if (other == null || !p.serverLevel().getBlockState(other).is(SOFT_STONE)) return;
        tunnelling = true;
        try {
            p.gameMode.destroyBlock(other);
        } finally {
            tunnelling = false;
        }
    }

    @SubscribeEvent
    public void onVisibility(LivingEvent.LivingVisibilityEvent e) {
        if (!(e.getLookingEntity() instanceof Animal) || !(e.getEntity() instanceof ServerPlayer p)) return;
        Long since = STILL_SINCE.get(p.getUUID());
        if (since != null && p.serverLevel().getGameTime() - since >= STILL_TICKS && ExileSkills.has(p, STILL_HUNT)) {
            e.modifyVisibility(0);
        }
    }

    @SubscribeEvent
    public void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof Animal a) || !(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        if (a instanceof TamableAnimal t && t.isTame()) return;
        if (a.getLastHurtByMob() != null || a.getTarget() == p || !ExileSkills.has(p, CLEAN_KILL)) return;
        e.setAmount(a.getHealth() + a.getAbsorptionAmount() + 1);
    }

    @SubscribeEvent
    public void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob mob)) return;
        if (mob.getLastHurtByMob() == p) return;
        String perk = mob instanceof Bee ? SMOKER : mob.getType().is(PREDATORS) ? APEX : null;
        if (perk != null && ExileSkills.has(p, perk)) e.setCanceled(true);
    }
}
