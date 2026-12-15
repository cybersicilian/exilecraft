package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Farm limits of the finite world (design bible: Finite world; #16). Numbers come from {@link FiniteWorldTable}.
 * <ul>
 *   <li><b>Mob loot.</b> A mob that dies with no real player near, and not killed by one, drops only its basic loot:
 *   no gear (anything with durability or enchantments) and nothing in {@code #exile_core:player_kill_loot} (coins).
 *   Fake players (Create deployers, machines) count as no player, so a mob farm gives materials, not progress.</li>
 *   <li><b>Room to breed.</b> Two animals don't breed while their kind is already crowded around them. Feed stays
 *   vanilla's breeding food; feed upkeep and regional populations are #21's.</li>
 *   <li><b>Dry fields.</b> In a dry place, watering a field costs water ({@link FieldWater}, #475).</li>
 *   <li><b>Measured buckets.</b> A bucket holds what is in it, in mB: pouring into a vessel that takes less leaves
 *   the rest in the bucket, and a part-full one places no source ({@link com.cybersicilian.exile_core.measure.Measure}).</li>
 *   <li><b>Spawners run dry.</b> A monster spawner stops after a set number of mobs ({@link DrySpawners}, #778).</li>
 *   <li><b>Trials run out.</b> A trial spawner runs a set number of trials, then stays in cooldown
 *   ({@link DryTrialSpawners}, #2504; its mixins count and hold it).</li>
 *   <li><b>Cut mobs.</b> Types in {@code #exile_core:never_spawns} never spawn ({@link NeverSpawns}, #716).</li>
 * </ul>
 */
public final class FiniteWorld {
    public static final TagKey<Item> PLAYER_KILL_LOOT =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "player_kill_loot"));

    private FiniteWorld() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(FiniteWorldGameTest.class));
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(FieldWaterGameTest.class));
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(AnimalPopulationsGameTest.class));
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(ProvocationGameTest.class));
        FieldWater.init();
        com.cybersicilian.exile_core.world.capture.WaterCaptureBlocks.init(modBus);   // cistern, dew cairn, well (#475)
        com.cybersicilian.exile_core.world.irrigation.Irrigators.init(modBus);   // ditch, olla, drip line (#475)
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(IrrigatorsGameTest.class));
        com.cybersicilian.exile_core.world.bloom.Blooms.init();   // wildflowers drop by their stage (#1781)
        com.cybersicilian.exile_core.measure.Measures.init(modBus);
        DrySpawners.init();
        NeverSpawns.init();
        SpawnRules.init();       // spawn height and weather rules (#2184)
        SpawnPacks.init();       // who spawns together, and rare spawns (#3521)
        AnimalPopulations.init();   // regional wild animal populations (#3341)
        Provocations.init();        // regional felling/hunting/drilling provocations (#3375)
        StructureSpawns.init();  // spawns added inside structures (mineshaft cave spiders, #2875)
        Roosts.init();           // a disturbed roost's bats wake and bite (#2184)
        RetiredStations.init();
        Hearths.init();   // every furnace a multiblock: stoves and ovens work only in a hearth (#3438)
        NameTagWriting.init();   // a name tag takes a sign's writing (#2481)
        TableSides.init();
        DropFreeBuild.init();
        SaltLicks.init();
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(FiniteWorldTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(PaceTable.INSTANCE));
        // Low priority, so drops other mods add (affixed gear, coins) are filtered too.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, FiniteWorld::onDrops);
        NeoForge.EVENT_BUS.addListener(FiniteWorld::onBreed);
    }

    /** Whether a stack is progress (gear or player-kill loot) rather than a mob's basic loot. */
    public static boolean isProgressLoot(ItemStack stack) {
        return stack.isDamageableItem() || stack.isEnchanted() || stack.is(PLAYER_KILL_LOOT);
    }

    /** A real player killed the mob, or one is within {@code radius} blocks of it. */
    public static boolean playerInvolved(LivingEntity mob, DamageSource source, double radius) {
        if (isRealPlayer(source.getEntity())) return true;
        if (!(mob.level() instanceof ServerLevel level)) return true;
        double r2 = radius * radius;
        for (ServerPlayer p : level.players())
            if (isRealPlayer(p) && !p.isSpectator() && p.distanceToSqr(mob) <= r2) return true;
        return false;
    }

    private static boolean isRealPlayer(Object e) {
        return e instanceof Player && !(e instanceof FakePlayer);
    }

    private static void onDrops(LivingDropsEvent e) {
        FiniteWorldTable.Rules rules = FiniteWorldTable.INSTANCE.rules();
        if (!rules.mobLoot() || e.getEntity() instanceof Player) return;
        if (playerInvolved(e.getEntity(), e.getSource(), rules.playerRadius())) return;
        e.getDrops().removeIf(item -> isProgressLoot(item.getItem()));
    }

    private static void onBreed(BabyEntitySpawnEvent e) {
        FiniteWorldTable.Rules rules = FiniteWorldTable.INSTANCE.rules();
        if (!rules.breeding() || !(e.getParentA() instanceof Animal a) || !(a.level() instanceof ServerLevel level)) return;
        int cap = rules.capFor(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()));
        if (crowd(a, rules.breedRadius()) < cap) return;
        e.setCanceled(true);
        level.sendParticles(ParticleTypes.SMOKE, a.getX(), a.getY() + a.getBbHeight(), a.getZ(), 6, 0.3, 0.2, 0.3, 0.01);
    }

    /** Animals of {@code a}'s kind within {@code radius} blocks, {@code a} included. */
    public static int crowd(Animal a, double radius) {
        return a.level().getEntitiesOfClass(Animal.class, a.getBoundingBox().inflate(radius),
                o -> o.isAlive() && o.getType() == a.getType()).size();
    }
}
