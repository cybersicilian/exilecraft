package com.cybersicilian.exile_tinkers.artefact.verb;

import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** The Act 0 Artefacts' verbs (Landfall, #2585): what the shore gives a castaway. */
final class Act0Verbs {
    /** Beachcomber's Maul: a foe hit standing in water is stunned this long. */
    static final int BREAKWATER_TICKS = 20;
    /** Tidebreaker Spear: how far behind the struck foe the thrust carries. */
    static final double PIERCE_REACH = 2.0;
    /** Conch Sling: how often a stone skips. */
    static final int SKIPS = 2;
    /** Cliffwind Bow: the downward aim (degrees below level) at which arrows stop dropping. */
    static final float DOWNHILL_PITCH = 10.0F;
    /** Driftglass Staff: how long it is held still in sunlight, and how long the target burns. */
    static final int SUN_TICKS = 60;
    static final int SUNFIRE_SECONDS = 5;
    /** Tallow Wand: how long a bolt's light burns, and how bright. */
    static final int CANDLE_TICKS = 1200, CANDLE_LIGHT = 12;
    /** Herder's Lash: how long a turned animal follows. */
    static final int HERD_TICKS = 1200;
    /** Conch Horn: how far its call reaches tamed animals. */
    static final double MUSTER_RANGE = 32.0;
    /** Driftwood Lyre: how far its song stirs wild beasts. */
    static final double CHORUS_RANGE = 12.0;
    static final String DRAWN = "exile_tinkers:drawn_poison";

    static final ModifierId BREAKWATER = ArtefactVerbs.verb("breakwater", Breakwater::new);
    static final ModifierId FLINTSPARK = ArtefactVerbs.verb("flintspark", Flintspark::new);
    static final ModifierId RUN_THROUGH = ArtefactVerbs.verb("run_through", RunThrough::new);
    static final ModifierId SKIPPING = ArtefactVerbs.marker("skipping");
    static final ModifierId HOMEWARD = ArtefactVerbs.marker("homeward");
    static final ModifierId DOWNDRAFT = ArtefactVerbs.marker("downdraft");
    static final ModifierId POISON_DRAW = ArtefactVerbs.marker("poison_draw");
    static final ModifierId SUNFIRE = ArtefactVerbs.marker("sunfire");
    static final ModifierId CANDLELIGHT = ArtefactVerbs.marker("candlelight");
    static final ModifierId HERDING = ArtefactVerbs.verb("herding", Herding::new);
    static final ModifierId MUSTER = ArtefactVerbs.marker("muster");
    static final ModifierId WILD_CHORUS = ArtefactVerbs.marker("wild_chorus");

    private static final Map<Projectile, int[]> SKIPPERS = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<BlockPos, Long>> CANDLES = new WeakHashMap<>();
    private static final Map<Animal, Herd> HERDS = new WeakHashMap<>();
    private static final Map<Player, Integer> STILL = new WeakHashMap<>();
    private static final Map<Player, Vec3> LAST_AT = new WeakHashMap<>();
    private static final Map<Player, Boolean> SUN_PRIMED = new WeakHashMap<>();

    private record Herd(Player herder, long until) {}

    private Act0Verbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Act0Verbs::onJoin);
        NeoForge.EVENT_BUS.addListener(Act0Verbs::onImpact);
        NeoForge.EVENT_BUS.addListener(Act0Verbs::onDamaged);
        NeoForge.EVENT_BUS.addListener(Act0Verbs::onUse);
        NeoForge.EVENT_BUS.addListener(Act0Verbs::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Act0Verbs::onLevelTick);
    }

    /** Beachcomber's Maul: a foe hit standing in water is knocked flat. */
    static final class Breakwater extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!target.isInWater()) return;
            ArtefactVerbs.stun(target, attacker, BREAKWATER_TICKS);
            target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GENERIC_SPLASH,
                    SoundSource.PLAYERS, 1.0F, 0.8F);
        }
    }

    /** Flintspark Knife: each hit lights grass or leaves under the foe. */
    static final class Flintspark extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            spark(target.level(), target.blockPosition());
        }
    }

    /** Lights the grass at {@code at}, or the air over leaves there; whether it caught. */
    static boolean spark(Level level, BlockPos at) {
        BlockState here = level.getBlockState(at), below = level.getBlockState(at.below());
        boolean grass = here.is(BlockTags.REPLACEABLE_BY_TREES) && !here.liquid();
        if (!grass && !(here.isAir() && below.is(BlockTags.LEAVES))) return false;
        level.setBlock(at, BaseFireBlock.getState(level, at), 11);
        level.playSound(null, at, SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 0.8F, 1.2F);
        return true;
    }

    /** Tidebreaker Spear: the thrust carries on to the nearest foe just behind the one struck. */
    static final class RunThrough extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            LivingEntity behind = behind(attacker, target);
            if (behind != null) behind.hurt(context.makeDamageSource(), dealt);
        }
    }

    /** The foe nearest {@code target} within {@link #PIERCE_REACH} blocks behind it, as {@code from} sees it. */
    static LivingEntity behind(LivingEntity from, LivingEntity target) {
        Vec3 dir = target.position().subtract(from.position()).multiply(1, 0, 1);
        if (dir.lengthSqr() < 1.0E-4) dir = from.getLookAngle().multiply(1, 0, 1);
        Vec3 ahead = target.position().add(dir.normalize().scale(PIERCE_REACH / 2));
        AABB box = new AABB(ahead, ahead).inflate(PIERCE_REACH / 2 + 0.5, 1.0, PIERCE_REACH / 2 + 0.5);
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity l : target.level().getEntitiesOfClass(LivingEntity.class, box,
                l -> l != target && ArtefactVerbs.foe(l, from))) {
            double d = l.distanceToSqr(target);
            if (d < bestD) {
                bestD = d;
                best = l;
            }
        }
        return best;
    }

    /** Herder's Lash: a struck animal stops fleeing and follows its herder. */
    static final class Herding extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!(attacker instanceof Player herder) || !(target instanceof Animal animal) || !animal.isAlive()
                    || ArtefactVerbs.ownerOf(animal) != null) return;
            herd(animal, herder);
        }
    }

    /** Turns {@code animal} to follow {@code herder} for {@link #HERD_TICKS}. */
    static void herd(Animal animal, Player herder) {
        animal.setLastHurtByMob(null);
        animal.getNavigation().stop();
        HERDS.put(animal, new Herd(herder, animal.level().getGameTime() + HERD_TICKS));
    }

    /** Whether {@code animal} is following {@code herder} now. */
    static boolean herded(Animal animal, Player herder) {
        Herd h = HERDS.get(animal);
        return h != null && h.herder() == herder && h.until() > animal.level().getGameTime();
    }

    /** Cliffwind Bow's flat flight; the Conch Sling's stones are watched for water. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile pr)) return;
        ItemStack from = ArtefactVerbs.launcher(pr);
        if (pr instanceof AbstractArrow && ArtefactVerbs.has(from, DOWNDRAFT) && pr.getOwner() instanceof LivingEntity shooter
                && shooter.getXRot() >= DOWNHILL_PITCH) {
            pr.setNoGravity(true);
        }
        if (ArtefactVerbs.has(from, SKIPPING)) SKIPPERS.put(pr, new int[]{0});
    }

    /** Gullfeather Darts come home from a miss; the Tallow Wand's bolts leave a light. */
    private static void onImpact(ProjectileImpactEvent e) {
        Projectile pr = e.getProjectile();
        if (!(pr.level() instanceof ServerLevel level)) return;
        HitResult hit = e.getRayTraceResult();
        if (hit instanceof BlockHitResult block && pr instanceof ThrownTool thrown && ArtefactVerbs.has(thrown.getDisplayTool(), HOMEWARD)
                && thrown.pickup == AbstractArrow.Pickup.ALLOWED && thrown.getOwner() instanceof Player owner && owner.isAlive()) {
            ItemStack back = thrown.getPickupItemStackOrigin().isEmpty() ? thrown.getDisplayTool().copy()
                    : thrown.getPickupItemStackOrigin().copy();
            if (owner.getInventory().add(back)) {
                level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.8F, 1.4F);
                thrown.discard();
                e.setCanceled(true);
                return;
            }
        }
        if (ArtefactVerbs.stamped(pr, CANDLELIGHT)) {
            BlockPos at = hit instanceof BlockHitResult b ? b.getBlockPos().relative(b.getDirection())
                    : hit instanceof EntityHitResult en ? en.getEntity().blockPosition() : null;
            if (at != null) candle(level, at);
        }
    }

    /** Lights the air at {@code at} for {@link #CANDLE_TICKS}; whether it could. */
    static boolean candle(ServerLevel level, BlockPos at) {
        BlockState here = level.getBlockState(at);
        boolean ours = here.is(Blocks.LIGHT) && CANDLES.getOrDefault(level, Map.of()).containsKey(at);
        if (!here.isAir() && !ours) return false;
        level.setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, CANDLE_LIGHT), 3);
        CANDLES.computeIfAbsent(level, k -> new HashMap<>()).put(at.immutable(), level.getGameTime() + CANDLE_TICKS);
        level.sendParticles(ParticleTypes.SMALL_FLAME, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 4, 0.1, 0.1, 0.1, 0.0);
        return true;
    }

    /** Hedge-Witch's Rod draws and gives poison; the Driftglass Staff's sunlit bolt burns. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        DamageSource src = e.getSource();
        if (!(src.getEntity() instanceof ServerPlayer p) || e.getNewDamage() <= 0) return;
        LivingEntity target = e.getEntity();
        ItemStack rod = p.getMainHandItem();
        if (src.getDirectEntity() == p && src.is(DamageTypes.PLAYER_ATTACK) && ArtefactVerbs.has(rod, POISON_DRAW)) {
            drawOrGive(rod, target, p);
        }
        if (SUN_PRIMED.containsKey(p) && ArtefactVerbs.spellHit(src, p, SUNFIRE)) {
            SUN_PRIMED.remove(p);
            target.igniteForSeconds(SUNFIRE_SECONDS);
        }
    }

    /** Hedge-Witch's Rod: gives the poison it holds to {@code target}, or else draws {@code target}'s into the rod. */
    static void drawOrGive(ItemStack rod, LivingEntity target, LivingEntity by) {
        CompoundTag held = rod.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (held.contains(DRAWN)) {
            CompoundTag p = held.getCompound(DRAWN);
            target.addEffect(new MobEffectInstance(MobEffects.POISON, p.getInt("ticks"), p.getInt("level")), by);
            CustomData.update(DataComponents.CUSTOM_DATA, rod, tag -> tag.remove(DRAWN));
            return;
        }
        MobEffectInstance poison = target.getEffect(MobEffects.POISON);
        if (poison == null) return;
        CompoundTag drawn = new CompoundTag();
        drawn.putInt("ticks", poison.getDuration());
        drawn.putInt("level", poison.getAmplifier());
        target.removeEffect(MobEffects.POISON);
        CustomData.update(DataComponents.CUSTOM_DATA, rod, tag -> tag.put(DRAWN, drawn));
    }

    /** Conch Horn: before its call, every tamed animal in reach comes to your side. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        Player p = e.getEntity();
        ItemStack horn = e.getItemStack();
        if (p.level().isClientSide || !ArtefactVerbs.has(horn, MUSTER) || p.getCooldowns().isOnCooldown(horn.getItem())) return;
        for (Mob m : ArtefactVerbs.summons(p, MUSTER_RANGE)) {
            if (!(m instanceof Animal)) continue;
            double a = p.getRandom().nextDouble() * Math.PI * 2;
            m.teleportTo(p.getX() + Math.cos(a) * 1.5, p.getY(), p.getZ() + Math.sin(a) * 1.5);
            m.getNavigation().stop();
        }
    }

    /** Driftglass Staff gathers sunlight; Driftwood Lyre stirs wild beasts. */
    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        gatherSun(p);
        if (p.tickCount % 20 == 0 && ArtefactVerbs.using(p, WILD_CHORUS)) chorus(p);
    }

    private static void gatherSun(ServerPlayer p) {
        if (ArtefactVerbs.held(p, SUNFIRE).isEmpty() || SUN_PRIMED.containsKey(p)) {
            STILL.remove(p);
            return;
        }
        Vec3 was = LAST_AT.put(p, p.position());
        Level level = p.level();
        boolean sunlit = level.isDay() && !Sky.rainingNear(level, p.blockPosition()) && level.canSeeSky(BlockPos.containing(p.getEyePosition()));
        boolean still = was != null && was.distanceToSqr(p.position()) < 1.0E-4;
        int n = sunlit && still ? STILL.getOrDefault(p, 0) + 1 : 0;
        STILL.put(p, n);
        if (n >= SUN_TICKS) {
            SUN_PRIMED.put(p, Boolean.TRUE);
            STILL.remove(p);
            ((ServerLevel) level).sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY(1.2), p.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.5F);
        }
    }

    /** Driftwood Lyre: wild beasts near the player turn on whatever last hit them. */
    static int chorus(Player p) {
        LivingEntity foe = p.getLastHurtByMob();
        if (foe == null || !foe.isAlive()) return 0;
        int n = 0;
        for (Animal beast : p.level().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(CHORUS_RANGE),
                a -> a != foe && a.isAlive() && ArtefactVerbs.ownerOf(a) == null && a.getAttribute(Attributes.ATTACK_DAMAGE) != null)) {
            beast.setTarget(foe);
            n++;
        }
        return n;
    }

    /** Conch Sling stones skip; candles go out; herded animals follow. */
    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        skip(level);
        long now = level.getGameTime();
        Map<BlockPos, Long> lit = CANDLES.get(level);
        if (lit != null && !lit.isEmpty()) {
            Iterator<Map.Entry<BlockPos, Long>> it = lit.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<BlockPos, Long> c = it.next();
                if (c.getValue() > now) continue;
                it.remove();
                if (level.isLoaded(c.getKey()) && level.getBlockState(c.getKey()).is(Blocks.LIGHT)) level.removeBlock(c.getKey(), false);
            }
        }
        if (now % 10 != 0 || HERDS.isEmpty()) return;
        Iterator<Map.Entry<Animal, Herd>> it = HERDS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Animal, Herd> h = it.next();
            Animal a = h.getKey();
            Player herder = h.getValue().herder();
            if (a.level() != level) continue;
            if (!a.isAlive() || !herder.isAlive() || h.getValue().until() <= now || herder.level() != level) {
                it.remove();
                continue;
            }
            if (a.distanceToSqr(herder) > 9) a.getNavigation().moveTo(herder, 1.2);
        }
    }

    /** Conch Sling: a stone coming down onto water bounces off it, at most {@link #SKIPS} times. */
    private static void skip(ServerLevel level) {
        if (SKIPPERS.isEmpty()) return;
        Iterator<Map.Entry<Projectile, int[]>> it = SKIPPERS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Projectile, int[]> s = it.next();
            Projectile pr = s.getKey();
            if (pr.isRemoved() || s.getValue()[0] >= SKIPS) {
                it.remove();
                continue;
            }
            if (pr.level() != level) continue;
            Vec3 v = pr.getDeltaMovement();
            BlockPos at = pr.blockPosition();
            if (v.y >= 0 || !level.getFluidState(at).is(FluidTags.WATER) || level.getFluidState(at.above()).is(FluidTags.WATER)) continue;
            s.getValue()[0]++;
            pr.setPos(pr.getX(), at.getY() + 1.05, pr.getZ());
            pr.setDeltaMovement(v.x * 0.8, -v.y * 0.6 + 0.1, v.z * 0.8);
            pr.hasImpulse = true;
            level.sendParticles(ParticleTypes.SPLASH, pr.getX(), at.getY() + 1.0, pr.getZ(), 6, 0.2, 0.0, 0.2, 0.1);
        }
    }
}
