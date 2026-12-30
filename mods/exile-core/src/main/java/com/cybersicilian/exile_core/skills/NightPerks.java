package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.neoforged.neoforge.event.entity.player.PlayerSpawnPhantomsEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks of the dark and the cold (#2421):
 * <ul>
 *   <li><b>Insomnia's Phantom Bait</b>: at night, phantoms within 64 blocks come for you, and the ones you kill drop
 *       twice the membrane.</li>
 *   <li><b>Insomnia's Zombie Walk</b>: after two nights without sleep, zombies take you for one of their own.</li>
 *   <li><b>Shivering's Frostbite</b>: while you stand in the cold (where it snows), your blows slow what they hit.</li>
 *   <li><b>Shivering's Frosted Breath</b>: in a snowfall, foes more than 8 blocks off lose sight of you.</li>
 *   <li><b>Spelunking's Deep Dweller</b>: in total darkness, hostiles can't see you beyond 4 blocks.</li>
 * </ul>
 */
public final class NightPerks {
    public static final String PHANTOM_BAIT = "insomnia.phantom_bait", ZOMBIE_WALK = "insomnia.zombie_walk",
            FROSTBITE = "shivering.frostbite", FROSTED_BREATH = "shivering.frosted_breath",
            DEEP_DWELLER = "spelunking.deep_dweller";
    /** Zombie Walk: two days and nights without rest (ticks, as the rest statistic counts them). */
    static final int SLEEPLESS = 48000;
    static final double PHANTOM_CALL = 64, BLIZZARD_SIGHT = 8, DARK_SIGHT = 4;

    private NightPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW, NightPerks::onSpawn);
        NeoForge.EVENT_BUS.addListener(NightPerks::onTarget);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition event) -> {
            if (Boolean.TRUE.equals(QUIET.get())) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(NightPerks::forget);
        NeoForge.EVENT_BUS.addListener(NightPerks::onHit);
        NeoForge.EVENT_BUS.addListener(NightPerks::onDrops);
        ServerPerkTicks.add(NightPerks::onTick);
    }

    private static final ThreadLocal<Boolean> QUIET = new ThreadLocal<>();

    public static boolean larder(net.minecraft.world.entity.player.Player player, net.minecraft.world.level.Level level, BlockPos pos) {
        if (!(player instanceof ServerPlayer p) || !p.isShiftKeyDown() || !ExileSkills.has(p,"insomnia.midnight_snack")
                || !LocalSky.nightAt(p.serverLevel(),pos)
                || !(level.getBlockEntity(pos) instanceof net.minecraft.world.Container box)) return false;
        for (int i=0; i<box.getContainerSize(); i++)
            if (box.getItem(i).has(net.minecraft.core.component.DataComponents.FOOD)) return true;
        return false;
    }

    public static void silent(Runnable operation) {
        boolean outer = Boolean.TRUE.equals(QUIET.get());
        QUIET.set(true);
        try { operation.run(); }
        finally { if (!outer) QUIET.remove(); }
    }

    private static boolean disguised(ServerPlayer p) {
        return p.getStats().getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_REST)) >= SLEEPLESS && ExileSkills.has(p,ZOMBIE_WALK);
    }

    private static void forget(net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Zombie z) || z.tickCount%10 != 0 || !(z.getTarget() instanceof ServerPlayer p)
                || z.getType().is(Tags.EntityTypes.BOSSES) || !disguised(p)) return;
        z.setTarget(null);
        if (z.getLastHurtByMob() == p) z.setLastHurtByMob(null);
        z.getNavigation().stop();
    }

    private static void onSpawn(PlayerSpawnPhantomsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || p.isCreative() || p.isSpectator()
                || !ExileSkills.has(p,PHANTOM_BAIT) || e.getResult() != PlayerSpawnPhantomsEvent.Result.DEFAULT) return;
        if (LocalSky.nightAt(p.serverLevel(),p.blockPosition()) && e.shouldSpawnPhantoms(p.serverLevel(),p.blockPosition()))
            e.setResult(PlayerSpawnPhantomsEvent.Result.ALLOW);
    }

    public static boolean unalarmed(LivingEntity animal, ServerPlayer p) {
        if (!(animal instanceof net.minecraft.world.entity.ambient.Bat)) {
            String id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType()).getPath();
            if (!id.equals("owl") && !id.endsWith("_owl") && !id.endsWith("_bat")) return false;
        }
        return ExileSkills.has(p,"insomnia.night_owl") && LocalSky.nightAt(p.serverLevel(),p.blockPosition());
    }

    static boolean cold(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        return p.level().getBiome(at).value().getPrecipitationAt(at) == Biome.Precipitation.SNOW;
    }

    static boolean snowedOn(ServerPlayer p) {
        return Sky.rainingNear(p.level(), p.blockPosition()) && cold(p) && p.level().canSeeSky(p.blockPosition());
    }

    static boolean pitchDark(ServerPlayer p) {
        BlockPos eyes = BlockPos.containing(p.getEyePosition());
        return p.level().getBrightness(LightLayer.BLOCK, eyes) == 0 && p.level().getBrightness(LightLayer.SKY, eyes) == 0;
    }

    private static void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || e.getEntity().getType().is(Tags.EntityTypes.BOSSES)) return;
        LivingEntity seeker = e.getEntity();
        double dist = seeker.distanceTo(p);
        if (seeker instanceof Zombie && disguised(p)) {
            e.setCanceled(true);
        } else if (dist > BLIZZARD_SIGHT && snowedOn(p) && ExileSkills.has(p, FROSTED_BREATH)) {
            e.setCanceled(true);
        } else if (dist > DARK_SIGHT && pitchDark(p) && ExileSkills.has(p, DEEP_DWELLER)) {
            e.setCanceled(true);
        }
    }

    /** Frostbite: a cold player's blows slow. */
    private static void onHit(LivingDamageEvent.Post e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p || !cold(p) || !NicheActs.real(p)) return;
        if (ExileSkills.has(p, FROSTBITE)) e.getEntity().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
    }

    /** Phantom Bait: the membrane doubles. */
    private static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof Phantom ph) || !(e.getSource().getEntity() instanceof ServerPlayer p) || !ExileSkills.has(p, PHANTOM_BAIT)) return;
        int membrane = e.getDrops().stream().map(ItemEntity::getItem).filter(s -> s.is(Items.PHANTOM_MEMBRANE)).mapToInt(ItemStack::getCount).sum();
        if (membrane > 0) {
            e.getDrops().add(new ItemEntity(ph.level(), ph.getX(), ph.getY(), ph.getZ(), new ItemStack(Items.PHANTOM_MEMBRANE, membrane)));
        }
    }

    /** Phantom Bait: every few seconds at night, the phantoms near turn on you; the others' sight fades as you hide. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 60 != 0 || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        if (!p.isCreative() && !p.isSpectator() && ExileSkills.has(p, PHANTOM_BAIT) && LocalSky.nightAt(level,p.blockPosition())) {
            for (Phantom ph : level.getEntitiesOfClass(Phantom.class, p.getBoundingBox().inflate(PHANTOM_CALL), ph -> ph.getTarget() == null)) {
                ph.setTarget(p);
            }
        }
        boolean blizzard = ExileSkills.has(p, FROSTED_BREATH) && snowedOn(p);
        boolean dark = ExileSkills.has(p, DEEP_DWELLER) && pitchDark(p);
        if (!blizzard && !dark) return;
        double sight = dark ? DARK_SIGHT : BLIZZARD_SIGHT;
        for (var m : MovePerks.chasers(p)) {
            if (m.getType().is(Tags.EntityTypes.BOSSES)) continue;
            if (m.distanceTo(p) > sight) m.setTarget(null);
        }
    }
}
