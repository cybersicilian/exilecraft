package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.event.EntityTicks;
import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.spellcraft.Stain;
import com.cybersicilian.exile_core.body.BodyBackend;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.compat.TreeTonics;
import com.cybersicilian.exile_core.spellcraft.Stains;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The instant draughts that need no other system (alchemy_more.py, #718). Drunk, each acts around the drinker; thrown,
 * a player caught in the splash runs {@link #run} and every other creature runs {@link #creature} on itself, so the
 * animal tonics (broody, molt, bellwether, turnabout) work splashed on a pen. Coax opens the keystone herbs around
 * the drinker ({@link KeystoneHerbBlock#coax}, #1310); thrown, it opens those where it splashes (BrewItem.throwBrew).
 */
final class AlchemyInstants {
    private static final int RAINMAKER_TICKS = 20 * 180;
    /** Broody hens lay every one to two minutes for a day. */
    private static final int BROODY_TICKS = 24000, BROODY_EGG_MIN = 1200, BROODY_EGG_MAX = 2400;
    /** A bellwether leads its herd for a day; the herd closes in when farther than this. */
    private static final int BELLWETHER_TICKS = 24000;
    private static final double HERD_RANGE = 24, HERD_SLACK = 4;
    private static final int MIRAGE_TICKS = 200, CHUM_TICKS = 20 * 180;
    private static final double MIRAGE_RANGE = 16;
    /** Ruddle: three random draughts and three banes, each for this long. */
    private static final int RUDDLE_PICKS = 3, BANE_TICKS = 20 * 30;
    /** Blink: how far the step reaches, in blocks. */
    static final double BLINK_RANGE = 8;
    /** Holy water (#3060): its burn, in health, plus so much a grade, and the seconds the burnt smoulder. */
    private static final float HOLY_DAMAGE = 3, HOLY_PER_GRADE = 2, HOLY_BURN_SECONDS = 3;

    /** Animals under a tonic that lasts (broody, bellwether): the game tick it ends. */
    private static final Map<Animal, Long> BROODY = new WeakHashMap<>(), BELLWETHERS = new WeakHashMap<>();
    /** Mirage doubles: the game tick each fades. */
    private static final Map<ArmorStand, Long> MIRAGES = new WeakHashMap<>();
    /** Marks a mirage, so one left behind by an unload fades on its next tick. */
    private static final String MIRAGE_TAG = "exile_core.mirage";

    private AlchemyInstants() {}

    static void init() {
        EntityTicks.server(LivingEntity.class, AlchemyInstants::tick);
    }

    /** Runs {@code action} for a drinker (or a player caught in a splash); false when this build doesn't know it. */
    static boolean run(ServerPlayer player, String action, int grade) {
        ServerLevel level = player.serverLevel();
        double r = 4 + 2 * grade;
        switch (action) {
            case "purge" -> {
                player.removeEffect(MobEffects.POISON);
                player.removeEffect(MobEffects.WITHER);
                // the purging draught is the restorative cure for food poisoning (#80)
                ExileBody.cure(player, Sickness.Cure.RESTORATIVE_FLASK);
            }
            case "cure_infection" -> ExileBody.cure(player, Sickness.Cure.MEDICINAL_DISH);
            case "purge_radiation" -> ExileBody.cure(player, Sickness.Cure.IODINE_DRAUGHT);
            // First Aid's medicines as Core brews (#1796): a grade III painkilling draught numbs like morphine
            case "dull_pain" -> {
                return ExileBody.medicate(player, grade >= 3 ? BodyBackend.Medicine.MORPHINE : BodyBackend.Medicine.PAINKILLER);
            }
            case "stimulant" -> {
                return ExileBody.medicate(player, BodyBackend.Medicine.ADRENALINE);
            }
            case "quench" -> {
                player.clearFire();
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(r))) e.clearFire();
                int n = (int) Math.ceil(r);
                BlockPos at = player.blockPosition();
                for (BlockPos p : BlockPos.betweenClosed(at.offset(-n, -n, -n), at.offset(n, n, n))) {
                    if (level.getBlockState(p).getBlock() instanceof BaseFireBlock) level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                }
            }
            case "rainmaker" -> Sky.summonRain(level, player.blockPosition(), RAINMAKER_TICKS);
            case "grow_up" -> {
                for (Animal a : level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(r))) if (a.isBaby()) a.setAge(0);
            }
            case "placid" -> {
                for (Mob m : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(r))) {
                    if (!(m instanceof Animal) && !(m instanceof NeutralMob)) continue;
                    if (m instanceof NeutralMob n) n.stopBeingAngry();
                    if (m.getTarget() == player) m.setTarget(null);
                }
            }
            case "chum" -> AlchemyEffects.data(player).activate(new AlchemyData.Active(DraughtVerbs.CHUM, "draught", grade, 1,
                    level.getGameTime() + CHUM_TICKS, false, false));   // the line bites fast (skills/Fishing reads it)
            case "stain_wash" -> { for (Stain s : Stain.values()) Stains.remove(player, s); }
            case "coral_bloom" -> bloomCoral(level, player.blockPosition(), (int) Math.ceil(r));
            case "tree_deplete", "tree_mega", "tree_burgeon", "tree_harvest", "tree_shrink", "tree_species", "tree_stop",
                 "tree_strip" -> {   // tree tonics (#809, #1128), drunk beside the roots
                return TreeTonics.around(level, player.blockPosition(), (int) Math.ceil(r), action, player) > 0;
            }
            case KeystoneHerbBlock.COAX -> {
                return KeystoneHerbBlock.coax(level, player.blockPosition(), (int) Math.ceil(r)) > 0;
            }
            case "mirage" -> mirage(player);
            case "blink" -> {
                return blink(player);
            }
            case "ruddle" -> ruddle(player);
            case HOLY_WATER -> holyWater(player, grade);   // burns only a vampire or a lich; anyone else it just wets
            case FieldVerbs.TETHER -> {   // to the nearest awake party member (#86)
                return FieldVerbs.tether(player);
            }
            case FieldVerbs.ROUND_TRIP -> {   // home, and a rift back (#86)
                return FieldVerbs.roundTrip(player);
            }
            case "turnabout" -> {   // the pack has no animal sexes (#316's genome has none): a resting breeder is ready again
                boolean any = false;
                for (Animal a : level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(r))) any |= creature(a, action, grade);
                return any;
            }
            case "broody", "molt" -> {
                for (Animal a : level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(r))) creature(a, action, grade);
            }
            case "bellwether" -> {
                List<Animal> near = level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(r), a -> !a.isBaby());
                near.stream().min(Comparator.comparingDouble(a -> a.distanceToSqr(player))).ifPresent(a -> creature(a, action, grade));
                return !near.isEmpty();
            }
            default -> {
                if (ReagentBrews.pours(action)) return ReagentBrews.drunk(player, action, grade);   // the reagent wave (#2190)
                Boolean done = ReagentDraughts.run(player, action, grade);
                if (done != null) return done;
                return com.cybersicilian.exile_core.forms.Forms.instant(player, action);   // a form's brew or cure
            }
        }
        return true;
    }

    /** A thrown instant on a creature other than a player; false when the action has nothing to do to it. */
    static boolean creature(LivingEntity target, String action, int grade) {
        if (HOLY_WATER.equals(action)) return holyWater(target, grade);
        if (!(target.level() instanceof ServerLevel level) || !(target instanceof Animal a)) return false;
        long now = level.getGameTime();
        switch (action) {
            case "broody" -> {
                if (!(a instanceof Chicken hen) || hen.isBaby()) return false;
                hen.eggTime = 1;   // lays now, then every minute or two
                BROODY.put(hen, now + BROODY_TICKS);
            }
            case "molt" -> {
                return molt(a);
            }
            case "bellwether" -> BELLWETHERS.put(a, now + BELLWETHER_TICKS);
            case "turnabout" -> {
                if (a.getAge() <= 0) return false;   // a baby (below 0) or already ready to breed (0)
                a.setAge(0);
            }
            case "grow_up" -> {
                if (a.isBaby()) a.setAge(0);
            }
            default -> {
                return ReagentDraughts.creature(a, action);   // the crocus tonic (#2190)
            }
        }
        return true;
    }

    /** The holy water brew's instant (alchemy_more.afflictions; Vampirism's holy water merged into it, #3060). */
    static final String HOLY_WATER = "holy_water";

    /**
     * Holy water on one creature: a vampire (Vampirism's or ours), a lich or one of the undead
     * ({@link com.cybersicilian.exile_core.forms.Forms#holyBane}) is burnt and smoulders; false for anyone else.
     */
    static boolean holyWater(LivingEntity target, int grade) {
        if (!(target.level() instanceof ServerLevel level) || !com.cybersicilian.exile_core.forms.Forms.holyBane(target)) return false;
        target.hurt(level.damageSources().magic(), HOLY_DAMAGE + HOLY_PER_GRADE * Math.max(1, grade));
        target.igniteForSeconds(HOLY_BURN_SECONDS);
        level.playSound(null, target.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.8f, 1.2f);
        return true;
    }

    /** Sheds one drop, unharmed: wool, a feather, a scute or a horn. */
    private static boolean molt(Animal a) {
        if (a.isBaby()) return false;
        if (a instanceof Sheep sheep && sheep.readyForShearing()) sheep.shear(SoundSource.PLAYERS);
        else if (a instanceof Chicken) a.spawnAtLocation(Items.FEATHER);
        else if (a instanceof Armadillo armadillo) return armadillo.brushOffScute();
        else if (a instanceof Goat goat) return goat.dropHorn();
        else if (a.getType() == EntityType.TURTLE) a.spawnAtLocation(Items.TURTLE_SCUTE);
        else return false;
        return true;
    }

    /** Dead coral within {@code n} comes back: each {@code ns:dead_x} block whose {@code ns:x} exists, keeping its state. */
    private static void bloomCoral(ServerLevel level, BlockPos at, int n) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-n, -n, -n), at.offset(n, n, n))) {
            BlockState state = level.getBlockState(p);
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (!id.getPath().startsWith("dead_") || !id.getPath().contains("coral")) continue;
            ResourceLocation live = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), id.getPath().substring("dead_".length()));
            BuiltInRegistries.BLOCK.getOptional(live).map(Block::defaultBlockState)
                    .ifPresent(b -> level.setBlockAndUpdate(p, b.getBlock().withPropertiesOf(state)));
        }
    }

    /** A double of light where the drinker stands: hostile creatures near turn on it until it fades. */
    private static void mirage(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        ArmorStand d = new ArmorStand(level, player.getX(), player.getY(), player.getZ());
        d.setInvisible(true);
        d.setGlowingTag(true);
        d.setNoGravity(true);
        d.addTag(MIRAGE_TAG);
        level.addFreshEntity(d);
        MIRAGES.put(d, level.getGameTime() + MIRAGE_TICKS);
        for (Mob m : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(MIRAGE_RANGE), m -> m instanceof Enemy)) {
            if (m.getTarget() == player || m.getTarget() == null) m.setTarget(d);
        }
    }

    /**
     * Blink (#1133, the Enderman tooth): the drinker steps up to {@link #BLINK_RANGE} blocks the way they look, stopping
     * short of anything solid, onto the first spot (or one of the two above it) their body fits. False when nothing fits.
     */
    private static boolean blink(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(BLINK_RANGE)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        Vec3 end = hit.getLocation().subtract(look.scale(0.5));
        for (int up = 0; up <= 2; up++) {
            Vec3 feet = new Vec3(end.x, end.y - player.getEyeHeight() + up, end.z);
            if (!level.noCollision(player, player.getBoundingBox().move(feet.subtract(player.position())))) continue;
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 1f);
            player.stopRiding();
            // moved on the server, then synced to the client (a fake player's connection drops the sync, not the move)
            player.moveTo(feet.x, feet.y, feet.z, player.getYRot(), player.getXRot());
            player.connection.teleport(feet.x, feet.y, feet.z, player.getYRot(), player.getXRot());
            player.resetFallDistance();
            return true;
        }
        return false;
    }

    /** Three random draughts at once, outside tolerance, and three banes (sickness, blindness, a weak arm). */
    private static void ruddle(ServerPlayer player) {
        List<AlchemyTables.EffectSpec> pool = new ArrayList<>();
        for (AlchemyTables.EffectSpec s : AlchemyTables.effects()) {
            if (s.kind() == BrewKind.DRAUGHT && s.seconds() > 0 && s.instant() == null && !s.sludge()) pool.add(s);
        }
        AlchemyFinish.Stats plain = AlchemyFinish.stats(List.of(), false);
        for (int i = 0; i < RUDDLE_PICKS && !pool.isEmpty(); i++) {
            AlchemyEffects.applyOne(player, pool.remove(player.getRandom().nextInt(pool.size())), 1, plain, false, true);
        }
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, BANE_TICKS));
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BANE_TICKS));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, BANE_TICKS));
    }

    /** Once a second: broody hens keep laying, herds close on their bellwether, mirages fade. */
    private static void tick(LivingEntity l, ServerLevel level) {
        if (l.tickCount % 20 != 0) return;
        long now = level.getGameTime();
        if (l instanceof Chicken hen && BROODY.containsKey(hen)) {
            if (BROODY.get(hen) <= now) BROODY.remove(hen);
            else if (hen.eggTime > BROODY_EGG_MAX) hen.eggTime = BROODY_EGG_MIN + hen.getRandom().nextInt(BROODY_EGG_MAX - BROODY_EGG_MIN);
        } else if (l instanceof Animal lead && BELLWETHERS.containsKey(lead)) {
            if (BELLWETHERS.get(lead) <= now || !lead.isAlive()) BELLWETHERS.remove(lead);
            else for (Animal a : level.getEntitiesOfClass(Animal.class, lead.getBoundingBox().inflate(HERD_RANGE),
                    a -> a != lead && a.getType() == lead.getType() && !a.isLeashed())) {
                if (a.distanceTo(lead) > HERD_SLACK) a.getNavigation().moveTo(lead, 1.0);
            }
        } else if (l instanceof ArmorStand d && d.getTags().contains(MIRAGE_TAG) && MIRAGES.getOrDefault(d, 0L) <= now) {
            MIRAGES.remove(d);
            d.discard();
        }
    }
}
