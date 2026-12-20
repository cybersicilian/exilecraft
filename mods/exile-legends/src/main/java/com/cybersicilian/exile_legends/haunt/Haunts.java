package com.cybersicilian.exile_legends.haunt;

import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.HauntRules;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import com.cybersicilian.exile.rules.story.delve.Restless;
import com.cybersicilian.exile.rules.story.delve.Rising;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.wake.BossLadder;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.delve.DelveBuilder;
import com.cybersicilian.exile_legends.delve.DelveData;
import com.cybersicilian.exile_legends.delve.DelveLord;
import com.cybersicilian.exile_legends.delve.DelvePlanned;
import com.cybersicilian.exile_legends.delve.DelvePlots;
import com.cybersicilian.exile_legends.delve.DelveRisings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Runtime loop for Haunts (#3240, #3242, docs/progression/design-calls-endgame-1211.md § 1):
 * <ul>
 *   <li>A {@link HauntLanternBlock} set near a cleared delve's threshold re-lays the same delve plan through
 *       {@link DelveBuilder} in a fresh cell of {@code exile_legends:delves}, deterministically re-seeded by
 *       {@code (worldSeed, site, depth)}.</li>
 *   <li>Socketed omens transform the run (Lords, Unburied, Magpie, Former Selves, Den, Mist, Flood, Ash, Depth, Pact)
 *       and widen the hoard by one roll each; Pact doubles the total rolls.</li>
 *   <li>Standing in the Haunt's heart room clears it, advances the lantern's depth, and rolls the delve goods table at
 *       the Haunt's act band (unless an escaped Magpie stole the hoard; no extra coins or XP).</li>
 *   <li>Delve lords (flagged with {@link DelveLord#LORD_TAG}) drop carved stone omens when they fall.</li>
 * </ul>
 */
public final class Haunts {
    public static final String HAUNT_MOB_TAG = "exile_legends:haunt_mob";
    public static final String PACT_ACTIVE_TAG = "exile_legends:haunt_pact_active";
    private static final ResourceLocation SCALE_MOD = ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "haunt_scale");
    private static final int MOUTH_RADIUS = 6;
    private static final int EXIT_REACH = 3;
    private static final int TICK_EVERY = 10;

    /** Cached layouts for Haunt plots built this session (deterministic from run.layoutSeed). */
    private static final Map<Integer, DelveLayout> LAYOUTS = new HashMap<>();

    private Haunts() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Haunts::onEntityDeath);
        NeoForge.EVENT_BUS.addListener(Haunts::onEntityDrops);
        NeoForge.EVENT_BUS.addListener(Haunts::onInteriorTick);
        NeoForge.EVENT_BUS.addListener(Haunts::onInteract);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> LAYOUTS.clear());
    }

    /** Rekindles a nearby cleared delve at the lantern's next depth and teleports {@code player} in. */
    public static boolean rekindleAndEnter(ServerPlayer player, HauntLanternBlockEntity lantern) {
        MinecraftServer server = player.getServer();
        if (server == null || player.serverLevel() != server.overworld()) {
            Cue.no(player, lantern.getBlockPos(), Why.PLACE);
            return false;
        }
        DelveData delves = DelveData.get(server);
        if (!delves.planned()) {
            Cue.no(player, lantern.getBlockPos(), Why.PLACE);
            return false;
        }
        OptionalInt siteOpt = lantern.boundSite() >= 0 && delves.delve(lantern.boundSite()).isPresent()
                ? OptionalInt.of(lantern.boundSite())
                : delves.nearMouth(lantern.getBlockPos(), MOUTH_RADIUS);
        if (siteOpt.isEmpty()) {
            Cue.no(player, lantern.getBlockPos(), Why.PLACE);
            return false;
        }
        int site = siteOpt.getAsInt();
        Optional<DelvePlanned> plannedOpt = delves.delve(site);
        ServerLevel interior = server.getLevel(DelvePlots.DIMENSION);
        if (plannedOpt.isEmpty() || interior == null) {
            Cue.no(player, lantern.getBlockPos(), Why.PLACE);
            return false;
        }
        DelvePlanned planned = plannedOpt.get();
        if (!DelveRisings.get(server).isCleared(site, planned)) {
            Cue.no(player, lantern.getBlockPos(), Why.BUSY);
            return false;
        }

        HauntData haunts = HauntData.get(server);
        int activePlot = lantern.activePlot();
        Optional<HauntData.Run> existing = activePlot >= 0 ? haunts.runAtPlot(activePlot) : Optional.empty();
        HauntData.Run run;
        DelveLayout layout;
        if (existing.isPresent() && !existing.get().cleared()) {
            run = existing.get();
            layout = layoutFor(planned, run);
        } else {
            List<String> omens = lantern.omens();
            int nextDepth = HauntRules.effectiveDepth(lantern.depth() + 1, omens);
            int groupAct = groupAct(server);
            boolean postGame = groupAct >= HauntRules.MAX_ACT;
            int band = HauntRules.band(Rising.strongboxGrade(planned.delve()), nextDepth, groupAct, postGame);
            long seed = HauntRules.seed(server.overworld().getSeed(), site, nextDepth);
            layout = Layouts.lay(planned.delve(), seed,
                    com.cybersicilian.exile_legends.delve.SetPieceTable.all(), nextDepth, Set.copyOf(omens));
            int slot = haunts.allocateSlot();
            int plot = HauntRules.hauntPlot(delves.delves().size(), slot);
            BlockPos origin = DelvePlots.origin(plot);

            DelveBuilder.build(interior, origin, planned, layout);
            dressHaunt(interior, origin, plot, planned, layout, nextDepth, band, omens, player, server);

            int heart = heartRoom(planned);
            layout.box(heart).ifPresent(box -> BuiltInRegistries.BLOCK.getOptional(
                    ResourceLocation.fromNamespaceAndPath("exile_tinkers", "haunt_heart")).ifPresent(block -> {
                        BlockPos spot = openSpot(interior, origin, box, 0);
                        if (interior.isEmptyBlock(spot) && interior.isEmptyBlock(spot.above())
                                && !interior.isEmptyBlock(spot.below())) {
                            interior.setBlock(spot, block.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }));
            run = new HauntData.Run(plot, site, nextDepth, band, omens, lantern.getBlockPos(), false, heart, seed);
            haunts.putRun(run);
            LAYOUTS.put(plot, layout);
            lantern.setActiveRun(site, plot);
        }

        haunts.went(player.getUUID(), new HauntData.Back(
                player.serverLevel().dimension().location().toString(),
                player.getX(), player.getY(), player.getZ(), player.getYRot(), run.plot()));

        if (HauntRules.hasEffect(run.omens(), HauntRules.OMEN_PACT)) {
            player.getPersistentData().putBoolean(PACT_ACTIVE_TAG, true);
        }

        BlockPos origin = DelvePlots.origin(run.plot());
        DelveLayout.Cell in = layout.entrance();
        player.teleportTo(interior, origin.getX() + in.x() + 0.5, origin.getY() + in.y(), origin.getZ() + in.z() + 0.5,
                Set.<RelativeMovement>of(), 0F, 0F);
        interior.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.8F, 0.9F);
        interior.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1.0, player.getZ(),
                16, 0.4, 0.5, 0.4, 0.02);
        return true;
    }

    /** Returns {@code player} from a Haunt cell back to the lantern on the surface. */
    public static void leave(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        player.getPersistentData().remove(PACT_ACTIVE_TAG);
        Optional<HauntData.Back> backOpt = HauntData.get(server).back(player.getUUID());
        if (backOpt.isPresent()) {
            HauntData.Back b = backOpt.get();
            ResourceLocation dimId = ResourceLocation.tryParse(b.dimension());
            ServerLevel target = dimId == null ? null
                    : server.getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
            if (target != null) {
                player.teleportTo(target, b.x(), b.y(), b.z(), Set.<RelativeMovement>of(), b.yaw(), 0F);
                target.playSound(null, player.blockPosition(), SoundEvents.LADDER_STEP, SoundSource.PLAYERS, 1.0F, 0.8F);
                return;
            }
        }
        DelvePlots.leave(player);
    }

    /** Records player loadouts for Former Selves and drops carved stone omens from fallen delve lords. */
    private static void onEntityDeath(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level)) return;
        if (e.getEntity() instanceof ServerPlayer sp) {
            HauntData.get(level.getServer()).recordPlayerDeath(sp);
            return;
        }
        if (!e.getEntity().getPersistentData().getBoolean(DelveLord.LORD_TAG)) return;
        int depth = 0;
        if (DelvePlots.inside(level)) {
            OptionalInt plot = plotAt(e.getEntity().blockPosition());
            if (plot.isPresent()) {
                depth = HauntData.get(level.getServer()).runAtPlot(plot.getAsInt())
                        .map(HauntData.Run::depth).orElse(0);
            }
        }
        OmenTable.roll(level.getRandom(), depth).ifPresent(def -> {
            BlockPos at = e.getEntity().blockPosition();
            ItemEntity drop = new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, OmenItem.of(def));
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        });
    }

    /** Hard no-dupe guard (#3242): Former Selves never drop any items, even through global loot modifiers. */
    private static void onEntityDrops(LivingDropsEvent e) {
        if (e.getEntity() instanceof FormerSelfEntity) {
            e.getDrops().clear();
            e.setCanceled(true);
        }
    }

    /** Checks players standing in an active Haunt's heart room to clear the run and pay out the hoard. */
    private static void onInteriorTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !DelvePlots.inside(level)) return;
        if (level.getGameTime() % TICK_EVERY != 0) return;
        MinecraftServer server = level.getServer();
        HauntData haunts = HauntData.get(server);
        DelveData delves = DelveData.get(server);
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            OptionalInt plotOpt = plotAt(player.blockPosition());
            if (plotOpt.isEmpty()) continue;
            Optional<HauntData.Run> runOpt = haunts.runAtPlot(plotOpt.getAsInt());
            if (runOpt.isEmpty() || runOpt.get().cleared()) continue;
            HauntData.Run run = runOpt.get();
            Optional<DelvePlanned> planned = delves.delve(run.site());
            if (planned.isEmpty()) continue;
            DelveLayout layout = layoutFor(planned.get(), run);
            BlockPos origin = DelvePlots.origin(run.plot());
            DelveLayout.Cell local = new DelveLayout.Cell(
                    player.blockPosition().getX() - origin.getX(),
                    player.blockPosition().getY() - origin.getY(),
                    player.blockPosition().getZ() - origin.getZ());
            Optional<DelveLayout.Box> box = layout.roomAt(local);
            if (box.isPresent() && box.get().room() == run.heartRoom()) {
                completeRun(level, server, haunts, run, player);
            }
        }
    }

    /** Sneak-using near a Haunt plot's entrance returns the player to the lantern. */
    private static void onInteract(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer player)
                || !(e.getLevel() instanceof ServerLevel level) || !DelvePlots.inside(level)) {
            return;
        }
        if (!player.isSecondaryUseActive()) return;
        OptionalInt plotOpt = plotAt(e.getPos());
        if (plotOpt.isEmpty()) return;
        MinecraftServer server = level.getServer();
        Optional<HauntData.Run> runOpt = HauntData.get(server).runAtPlot(plotOpt.getAsInt());
        if (runOpt.isEmpty()) return;
        Optional<DelvePlanned> planned = DelveData.get(server).delve(runOpt.get().site());
        if (planned.isEmpty()) return;
        DelveLayout layout = layoutFor(planned.get(), runOpt.get());
        BlockPos origin = DelvePlots.origin(runOpt.get().plot());
        DelveLayout.Cell in = layout.entrance();
        BlockPos pos = e.getPos();
        if (Math.abs(pos.getX() - origin.getX() - in.x()) <= EXIT_REACH
                && Math.abs(pos.getZ() - origin.getZ() - in.z()) <= EXIT_REACH
                && Math.abs(pos.getY() - origin.getY() - in.y()) <= EXIT_REACH + 1) {
            e.setCanceled(true);
            leave(player);
        }
    }

    /** Marks the Haunt cleared, advances the lantern's depth, and rolls the act-band hoard. */
    private static void completeRun(ServerLevel interior, MinecraftServer server, HauntData haunts,
                                    HauntData.Run run, ServerPlayer clearer) {
        haunts.markCleared(run.plot());
        ServerLevel overworld = server.overworld();
        if (overworld.isLoaded(run.lanternPos())
                && overworld.getBlockEntity(run.lanternPos()) instanceof HauntLanternBlockEntity lantern) {
            lantern.recordClear(run.depth());
        }
        clearer.getPersistentData().remove(PACT_ACTIVE_TAG);

        if (run.hoardStolen()) {
            interior.playSound(null, clearer.blockPosition(), SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1.0F, 0.7F);
            interior.sendParticles(ParticleTypes.SMOKE, clearer.getX(), clearer.getY() + 1.0, clearer.getZ(),
                    18, 0.5, 0.5, 0.5, 0.02);
            return;
        }

        Optional<ResourceKey<LootTable>> tableKey = delveGoodsTable(server, run.band());
        if (tableKey.isPresent()) {
            LootTable table = server.reloadableRegistries().getLootTable(tableKey.get());
            int rolls = HauntRules.hoardRolls(1, run.omens());
            BlockPos at = clearer.blockPosition();
            LootParams params = new LootParams.Builder(interior)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(at))
                    .create(LootContextParamSets.CHEST);
            for (int i = 0; i < rolls; i++) {
                long rollSeed = HauntRules.seed(run.layoutSeed(), run.site() + i, run.depth());
                for (ItemStack stack : table.getRandomItems(params, rollSeed)) {
                    if (stack.isEmpty()) continue;
                    ItemEntity item = new ItemEntity(interior, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, stack);
                    item.setDefaultPickUpDelay();
                    interior.addFreshEntity(item);
                }
            }
        }
        interior.playSound(null, clearer.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.0F, 0.85F);
        interior.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, clearer.getX(), clearer.getY() + 1.0, clearer.getZ(),
                24, 0.7, 0.6, 0.7, 0.03);
    }

    /** Applies omens and raises Resonance-scaled Haunt dead, Magpies and Former Selves inside the Haunt plot. */
    private static void dressHaunt(ServerLevel level, BlockPos origin, int plot, DelvePlanned planned, DelveLayout layout,
                                   int depth, int band, List<String> omens, ServerPlayer entrant, MinecraftServer server) {
        boolean mist = HauntRules.hasEffect(omens, HauntRules.OMEN_MIST);
        boolean flood = HauntRules.hasEffect(omens, HauntRules.OMEN_FLOOD);
        boolean ash = HauntRules.hasEffect(omens, HauntRules.OMEN_ASH);
        boolean lords = HauntRules.hasEffect(omens, HauntRules.OMEN_LORDS);
        boolean unburied = HauntRules.hasEffect(omens, HauntRules.OMEN_UNBURIED);
        boolean den = HauntRules.hasEffect(omens, HauntRules.OMEN_DEN);
        boolean magpieOmen = HauntRules.hasEffect(omens, HauntRules.OMEN_MAGPIE);
        boolean formerOmen = HauntRules.hasEffect(omens, HauntRules.OMEN_FORMER_SELVES);

        SplittableRandom rng = new SplittableRandom(HauntRules.seed(server.overworld().getSeed(), planned.site(), depth));
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

        for (DelveLayout.Box box : layout.rooms()) {
            Delve.Room room = planned.delve().room(box.room()).orElse(null);
            int roomDepth = room == null ? 0 : room.depth();
            for (int x = box.min().x(); x <= box.max().x(); x++) {
                for (int z = box.min().z(); z <= box.max().z(); z++) {
                    for (int y = box.min().y(); y <= box.max().y(); y++) {
                        BlockPos p = origin.offset(x, y, z);
                        BlockState st = level.getBlockState(p);
                        if (mist && st.getLightEmission() > 0 && !st.is(Blocks.VAULT)) {
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), flags);
                        }
                    }
                    BlockPos floorAir = origin.offset(x, box.min().y(), z);
                    if (flood && roomDepth > 0 && level.isEmptyBlock(floorAir)) {
                        level.setBlock(floorAir, Blocks.WATER.defaultBlockState(), flags);
                    } else if (ash && roomDepth > 0 && level.isEmptyBlock(floorAir)
                            && !level.isEmptyBlock(floorAir.below()) && rng.nextInt(18) == 0) {
                        level.setBlock(floorAir.below(), Blocks.MAGMA_BLOCK.defaultBlockState(), flags);
                        level.setBlock(floorAir, Blocks.FIRE.defaultBlockState(), flags);
                    }
                }
            }
        }

        double scale = HauntRules.healthScale(depth, Resonance.mode(server).ordinal());
        raiseHauntDead(level, origin, planned, layout, scale, lords, unburied, den, band);
        spawnHauntFoes(level, origin, plot, planned, layout, depth, band, scale, magpieOmen, formerOmen, entrant, server);
    }

    /** Spawns Magpies (hoard thieves) and Former Selves (past Iterations) in a Haunt run (#3242). */
    private static void spawnHauntFoes(ServerLevel level, BlockPos origin, int plot, DelvePlanned planned,
                                       DelveLayout layout, int depth, int band, double healthScale,
                                       boolean magpieOmen, boolean formerOmen, ServerPlayer entrant, MinecraftServer server) {
        List<DelveLayout.Box> inner = layout.rooms().stream()
                .filter(b -> planned.delve().room(b.room()).map(r -> r.depth() > 0).orElse(false))
                .toList();
        if (inner.isEmpty()) inner = layout.rooms();
        if (inner.isEmpty()) return;

        DelveLayout.Cell ent = layout.entrance();
        BlockPos threshold = origin.offset(ent.x(), ent.y(), ent.z());

        int magpies = magpieOmen ? 2 : (depth >= 2 ? 1 : 0);
        for (int i = 0; i < magpies; i++) {
            DelveLayout.Box box = inner.get((inner.size() - 1 - i + inner.size()) % inner.size());
            BlockPos spot = openSpot(level, origin, box, 2 + i);
            MagpieEntity m = HauntInit.MAGPIE.get().create(level);
            if (m != null && spot != null) {
                m.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
                m.configure(plot, band, i == 0, threshold);
                applyScale(m, healthScale);
                m.getPersistentData().putBoolean(HAUNT_MOB_TAG, true);
                level.addFreshEntity(m);
            }
        }

        int selves = formerOmen ? 2 : (depth >= 3 ? 1 : 0);
        if (selves > 0 && entrant != null) {
            Optional<HauntData.DeathGear> saved = HauntData.get(server).deathGear(entrant.getUUID());
            String name = saved.map(HauntData.DeathGear::playerName).orElse(entrant.getGameProfile().getName());
            int iter = saved.map(HauntData.DeathGear::iteration).orElse(1);
            List<ItemStack> loadout = saved.map(dg -> dg.toStacks(level.registryAccess())).orElseGet(() -> {
                List<ItemStack> live = new ArrayList<>(FormerSelfEntity.LOADOUT_SLOTS.length);
                for (EquipmentSlot slot : FormerSelfEntity.LOADOUT_SLOTS) {
                    live.add(entrant.getItemBySlot(slot).copy());
                }
                return live;
            });
            for (int i = 0; i < selves; i++) {
                DelveLayout.Box box = inner.get(i % inner.size());
                BlockPos spot = openSpot(level, origin, box, 4 + i);
                FormerSelfEntity f = HauntInit.FORMER_SELF.get().create(level);
                if (f != null && spot != null) {
                    f.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
                    f.mirrorPlayer(entrant.getUUID(), name, Math.max(1, iter - i), loadout);
                    applyScale(f, healthScale);
                    f.getPersistentData().putBoolean(HAUNT_MOB_TAG, true);
                    level.addFreshEntity(f);
                }
            }
        }
    }

    private static void applyScale(Mob mob, double healthScale) {
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && healthScale > 1.0 && !hp.hasModifier(SCALE_MOD)) {
            hp.addPermanentModifier(new AttributeModifier(SCALE_MOD, healthScale - 1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            mob.setHealth(mob.getMaxHealth());
        }
    }

    /** Spawns scaled Haunt dead from the delve's plan according to active omens. */
    private static void raiseHauntDead(ServerLevel level, BlockPos origin, DelvePlanned planned, DelveLayout layout,
                                       double healthScale, boolean lords, boolean unburied, boolean den, int band) {
        Optional<Restless.Risen> lordOpt = Rising.lord(planned.delve(), planned.risen());
        List<DelveLayout.Box> halls = layout.rooms().stream()
                .filter(b -> planned.delve().room(b.room()).map(r -> r.depth() > 0).orElse(false))
                .toList();
        List<Rising.Wave> waves = Rising.waves(planned.risen());
        for (int wIdx = 0; wIdx < waves.size(); wIdx++) {
            Rising.Wave wave = waves.get(wIdx);
            if (!unburied && !lords && wIdx > 0 && wIdx < waves.size() - 1) continue;
            DelveLayout.Box targetBox = lords && !halls.isEmpty()
                    ? halls.get(wIdx % halls.size())
                    : layout.box(wave.room()).orElse(null);
            if (targetBox == null) continue;
            for (int i = 0; i < wave.named().size(); i++) {
                Restless.Risen r = wave.named().get(i);
                BlockPos spot = openSpot(level, origin, targetBox, i);
                if (spot == null) continue;
                Mob mob = body(Rising.body(r.death(), planned.delve().decay())).create(level);
                if (mob == null) continue;
                spawnHauntMob(level, mob, spot, healthScale, planned.names().get((long) r.dead().v()),
                        lordOpt.equals(Optional.of(r)));
            }
        }
        if (den) {
            int heart = heartRoom(planned);
            layout.box(heart).ifPresent(box -> {
                BlockPos spot = openSpot(level, origin, box, 0);
                if (spot == null) return;
                EntityType<? extends Mob> beastType = band >= 6 ? EntityType.RAVAGER : EntityType.VINDICATOR;
                Mob beast = beastType.create(level);
                if (beast != null) {
                    spawnHauntMob(level, beast, spot, healthScale * 1.25, null, true);
                }
            });
        }
    }

    private static void spawnHauntMob(ServerLevel level, Mob mob, BlockPos spot, double healthScale,
                                      String name, boolean crownLord) {
        mob.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(spot), MobSpawnType.TRIAL_SPAWNER, null);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) mob.setItemSlot(slot, ItemStack.EMPTY);
            mob.setDropChance(slot, 0F);
        }
        mob.setCanPickUpLoot(false);
        mob.setPersistenceRequired();
        if (name != null && !name.isBlank()) mob.setCustomName(Component.literal(name.strip()));
        if (crownLord) DelveLord.crown(mob);
        applyScale(mob, healthScale);
        mob.getPersistentData().putBoolean(HAUNT_MOB_TAG, true);
        level.addFreshEntity(mob);
    }

    private static BlockPos openSpot(ServerLevel level, BlockPos origin, DelveLayout.Box box, int skip) {
        int seen = 0;
        for (int x = box.min().x() + 1; x < box.max().x(); x++) {
            for (int z = box.min().z() + 1; z < box.max().z(); z++) {
                BlockPos p = origin.offset(x, box.min().y(), z);
                if (!level.isEmptyBlock(p) || !level.isEmptyBlock(p.above()) || level.isEmptyBlock(p.below())) continue;
                if (seen++ >= skip) return p;
            }
        }
        return origin.offset((box.min().x() + box.max().x()) / 2, box.min().y(), (box.min().z() + box.max().z()) / 2);
    }

    private static EntityType<? extends Mob> body(Rising.Body b) {
        return switch (b) {
            case FLESH -> EntityType.ZOMBIE;
            case BONES -> EntityType.SKELETON;
            case MOULDERED -> EntityType.BOGGED;
            case DROWNED -> EntityType.DROWNED;
        };
    }

    /** Highest act whose boss rung has fallen on the Wake Hall's Reckoning Board. */
    public static int groupAct(MinecraftServer server) {
        int highest = 0;
        for (BossLadder.Rung rung : BossLadder.rungs()) {
            if (BossLadder.fallen(server, rung) && rung.act() > highest) {
                highest = rung.act();
            }
        }
        return highest;
    }

    /** The heart room of a delve: its strongbox room, else its deepest room. */
    public static int heartRoom(DelvePlanned planned) {
        OptionalInt strongbox = Rising.strongbox(planned.delve(), planned.risen());
        if (strongbox.isPresent()) return strongbox.getAsInt();
        return planned.delve().rooms().stream()
                .max(Comparator.comparingInt(Delve.Room::depth))
                .map(Delve.Room::id)
                .orElse(0);
    }

    /** Deterministic layout for a Haunt run, cached per plot for this session. */
    public static DelveLayout layoutFor(DelvePlanned planned, HauntData.Run run) {
        return LAYOUTS.computeIfAbsent(run.plot(), k -> Layouts.lay(planned.delve(), run.layoutSeed(),
                com.cybersicilian.exile_legends.delve.SetPieceTable.all(), run.depth(), Set.copyOf(run.omens())));
    }

    private static OptionalInt plotAt(BlockPos pos) {
        int col = Math.floorDiv(pos.getX(), DelvePlots.CELL);
        int row = Math.floorDiv(pos.getZ(), DelvePlots.CELL);
        if (col < 0 || col >= DelvePlots.COLUMNS || row < 0) return OptionalInt.empty();
        return OptionalInt.of(row * DelvePlots.COLUMNS + col);
    }

    /** Nearest delve gear table at or below {@code band}. */
    static Optional<ResourceKey<LootTable>> delveGoodsTable(MinecraftServer server, int band) {
        for (int act = Math.max(0, band); act >= 0; act--) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "delve/goods/gear/act_" + act);
            ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, id);
            if (server.reloadableRegistries().getLootTable(key) != LootTable.EMPTY) return Optional.of(key);
        }
        return Optional.empty();
    }
}
