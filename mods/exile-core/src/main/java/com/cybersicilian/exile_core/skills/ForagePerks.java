package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.BestiaryBook;
import com.cybersicilian.exile_core.critters.KeptCreatures;
import com.cybersicilian.exile_core.house.RoomUses;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.body.Treatments;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.workshop.DryingRacks;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Foraging's perks on food, fire, wild plants, bark, and fibres (#2421, #1818):
 * <ul>
 *   <li><b>Tinder</b>: a bow drill catches in the rain as in the dry ({@link #tinder}, asked by {@code BowDrillItem}).</li>
 *   <li><b>Poultice</b>: crouch and use a herb ({@link #HERBS}) to chew it into a poultice on your worst wound: it
 *       dresses it as a bandage does. Nothing to dress, nothing used.</li>
 *   <li><b>Off the Land</b>: a raw fruit, berry or vegetable you eat counts for meal variety as a cooked dish does.</li>
 *   <li><b>Wild Seed</b> ({@link #WILD_SEED}): in Exile Genomics' {@code CropPerks}, where seeds carry genes.</li>
 *   <li><b>Wild Cutting</b> ({@code foraging.wild_cutting}): use shears on a wild flower, fern, sapling, berry bush,
 *       or reed to take a cutting without destroying the plant (once per 6,000 ticks per spot).</li>
 *   <li><b>Bark Tan</b> ({@code foraging.bark_tan}): strip bark, then use a hide with bark in the off hand
 *       to hang it on a drying rack without alum.</li>
 *   <li><b>Wild Fibre</b> ({@code foraging.wild_fibre}): use 2 wild reeds, ferns, vines, or tall grass on a Loom to
 *       spin them into cordage (String).</li>
 *   <li><b>Rare Find</b> ({@code foraging.rare_find}): once per day per biome, highlights the rarest wild herb or
 *       flower within 16 blocks.</li>
 * </ul>
 */
public final class ForagePerks {
    public static final String TINDER = "foraging.tinder", POULTICE = "foraging.poultice", OFF_THE_LAND = "foraging.off_the_land",
            WILD_SEED = "foraging.wild_seed", WILD_CUTTING = "foraging.wild_cutting",
            BARK_TAN = "foraging.bark_tan", WILD_FIBRE = "foraging.wild_fibre", RARE_FIND = "foraging.rare_find",
            SEASON_SENSE = "foraging.season_sense", FORAGE_PATCH = "foraging.forage_patch",
            CRITTER_LURE = "foraging.critter_lure", TERRARIUM = "foraging.terrarium",
            GLOWKEEPER = "foraging.glowkeeper", COLLECTOR = "foraging.collector";
    /** Herbs a Poultice is chewed from: the tea herbs (oxeye daisy, lily of the valley, cornflower, fern). */
    public static final TagKey<Item> HERBS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tea_herbs"));
    static final String TAN_BARK_KEY = "exile_tan_bark", RARE_FIND_KEY = "exile_rare_find",
            FORAGE_PATCH_KEY = "exile_forage_patches", GLOW_JAR_KEY = "exile_glow_jar",
            EXHIBITS_KEY = "exile_museum_exhibits";
    static final long CUTTING_COOLDOWN = 6000L, LURE_DURATION = 1200L;
    private static final Map<Long, Long> CUT_TIMES = new HashMap<>();

    private ForagePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ForagePerks::onUse);
        NeoForge.EVENT_BUS.addListener(ForagePerks::onEat);
        NeoForge.EVENT_BUS.addListener(ForagePerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(ForagePerks::onStripBark);
        ServerPerkTicks.add(event -> {
            if (event.getEntity().tickCount % 40 == 0) HarvestMap.refresh((ServerPlayer) event.getEntity());
            onRareFindTick(event);
        });
    }

    /** Tinder: whether rain leaves this player's bow drill alone. */
    public static boolean tinder(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p, TINDER);
    }

    /** Season Sense: wild plants currently thriving for this season quarter and biome temperature. */
    public static java.util.List<String> inSeasonPlants(ServerLevel level, BlockPos at) {
        int quarter = (int) ((level.getDayTime() / 24000L / 7L) & 3L);
        return switch (quarter) {
            case 0 -> java.util.List.of("oxeye_daisy", "dandelion", "fern", "sweet_berries");
            case 1 -> java.util.List.of("cornflower", "lily_of_the_valley", "blue_orchid", "sweet_berries");
            case 2 -> java.util.List.of("red_mushroom", "brown_mushroom", "sweet_berries", "fern");
            default -> java.util.List.of("brown_mushroom", "spruce_sapling", "glow_lichen");
        };
    }

    /** Forage Patch: how many wild forage patches {@code p} has charted on their map. */
    public static int markedPatches(ServerPlayer p) {
        return p.getPersistentData().getCompound(FORAGE_PATCH_KEY).size();
    }

    /** Glowkeeper: builds a bottled Glow Jar that lights a room with captured firefly/glow critters. */
    public static ItemStack makeGlowJar() {
        ItemStack jar = new ItemStack(BuiltInRegistries.ITEM.getOptional(
                ResourceLocation.parse("twilightforest:firefly_jar")).orElse(Items.LANTERN));
        jar.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.glow_jar"));
        CustomData.update(DataComponents.CUSTOM_DATA, jar, tag -> tag.putBoolean(GLOW_JAR_KEY, true));
        return jar;
    }

    /** Whether {@code stack} is a bottled Glow Jar ({@link #GLOWKEEPER}). */
    public static boolean isGlowJar(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(GLOW_JAR_KEY);
    }

    /** Collector: how many full museum critter exhibits {@code p} has certified. */
    public static int museumExhibits(ServerPlayer p) {
        return p.getPersistentData().getCompound(EXHIBITS_KEY).size();
    }

    /** Builds a Tan Bark bundle stripped from a wild tree ({@link #BARK_TAN}). */
    public static ItemStack makeTanBark() {
        ItemStack bark = new ItemStack(Items.PAPER);
        bark.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.tan_bark"));
        CustomData.update(DataComponents.CUSTOM_DATA, bark, tag -> tag.putBoolean(TAN_BARK_KEY, true));
        return bark;
    }

    /** Whether {@code stack} is stripped tanning bark (either our Tan Bark bundle or a mod's tree bark item). */
    public static boolean isTanBark(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(TAN_BARK_KEY)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("tree_bark") || path.endsWith("_bark");
    }

    /** Wild Cutting, Wild Fibre, Forage Patch, Season Sense, Critter Lure, Terrarium, Glowkeeper, and Collector. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);

        if (state.is(DryingRacks.RACKS) && isRawHide(held) && isTanBark(p.getOffhandItem())
                && ExileSkills.has(p, BARK_TAN)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!PerkAction.allowed(p, pos) || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level, pos, p)) return;
            var rack = DryingRacks.read(level, pos);
            var prepared = new ItemStack(CampfireRegistry.BARKED_HIDE.get());
            if (rack == null || rack.wet() || !rack.empty() || DryingRacks.recipeFor(level, prepared).isEmpty()
                    || !rack.slot().insertItem(0, prepared, false).isEmpty()) {
                Cue.no(p);
                return;
            }
            var hide = BuiltInRegistries.ITEM.getKey(held.getItem());
            if (!p.getAbilities().instabuild) {
                held.shrink(1);
                p.getOffhandItem().shrink(1);
            }
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.FORAGING, 4.0, "bark_tan:" + hide);
            return;
        }

        if (p.isSecondaryUseActive() && held.isEmpty() && state.is(KeptCreatures.HOLDERS)
                && ExileSkills.has(p, GLOWKEEPER) && JarLight.link(p, pos)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.FORAGING, 4.0, "glowkeeper");
            return;
        }
        if (p.isSecondaryUseActive() && held.is(Items.GLASS_BOTTLE)
                && BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(ResourceLocation.parse("twilightforest:firefly"))
                && ExileSkills.has(p, GLOWKEEPER) && PerkAction.allowed(p, pos)) {
            Item jar = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("twilightforest:firefly_jar")).orElse(null);
            if (jar == null || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, p)).isCanceled()
                    || !level.removeBlock(pos, false)) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            PerkAction.give(p, makeGlowJar());
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.FORAGING, 4.0, "glowkeeper");
            return;
        }

        // Study a real display. Placing, retrieving and releasing creatures remain native interactions.
        if (held.isEmpty() && p.getOffhandItem().isEmpty() && p.isSecondaryUseActive() && ExileSkills.has(p, TERRARIUM)) {
            var occupant = KeptCreatures.kept(level, pos).map(BuiltInRegistries.ENTITY_TYPE::getKey)
                    .flatMap(BestiaryBook::of).filter(entry -> entry.kind() == BestiaryEntry.Kind.CRITTER);
            if (occupant.isPresent() && "terrarium".equals(RoomUses.typeAt(level, pos))) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                var page = BestiaryBook.studyKey(ResourceLocation.parse(occupant.get().entity()));
                String key = "terrarium:" + page;
                if (!ExileXp.of(p).progress().seen(key) && Bestiary.study(p, page, 1)) {
                    ExileXp.awardFirst(p, Skill.FORAGING, 4.0, key);
                    Cue.burst(level, pos.getCenter().add(0, 0.35, 0), SoundEvents.EXPERIENCE_ORB_PICKUP, 0.5F, 1.2F,
                            ParticleTypes.HAPPY_VILLAGER, 6);
                } else Cue.done(level, pos);
                return;
            }
        }

        // 0a. Collector: inspect a full Specimen Case (4+ pinned species) bare-handed to certify it as a museum exhibit
        if (held.isEmpty() && level.getBlockEntity(pos) instanceof com.cybersicilian.exile_core.critters.SpecimenCaseBlockEntity sc
                && ExileSkills.has(p, COLLECTOR)) {
            long distinct = sc.pinned().stream().map(BestiaryBook::studyKey).distinct().count();
            if (distinct >= 4) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                String exhibitKey = sc.pinned().stream().map(BestiaryBook::studyKey).distinct().sorted()
                        .map(ResourceLocation::toString).collect(java.util.stream.Collectors.joining(","));
                CompoundTag exhibits = p.getPersistentData().getCompound(EXHIBITS_KEY);
                if (!exhibits.getBoolean(exhibitKey)) {
                    exhibits.putBoolean(exhibitKey, true);
                    p.getPersistentData().put(EXHIBITS_KEY, exhibits);
                    ExileXp.awardFirst(p, Skill.FORAGING, 8.0, "exhibit:" + exhibitKey);
                }
                Cue.done(level, pos);
                Cue.burst(level, pos.getCenter().add(0, 0.4, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.35F,
                        ParticleTypes.END_ROD, 8);
                return;
            }
        }

        // 0b. Season Sense: crouch with empty hand on a wild plant to sense seasonal abundance and quicken in-season growth
        if (held.isEmpty() && p.isSecondaryUseActive() && isCuttablePlant(state) && ExileSkills.has(p, SEASON_SENSE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            String blockPath = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            boolean thriving = inSeasonPlants(level, pos).stream().anyMatch(blockPath::contains);
            if (thriving && state.isRandomlyTicking()) state.randomTick(level, pos, level.random);
            Cue.burst(level, pos.getCenter().add(0, 0.25, 0), SoundEvents.AMETHYST_BLOCK_CHIME,
                    0.5F, thriving ? 1.4F : 0.85F, thriving ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.COMPOSTER, 5);
            return;
        }

        if (held.isEmpty()) return;

        // 0c. Forage Patch: right-click a wild plant with a map to mark its patch and regrowth status
        if ((held.is(Items.MAP) || held.is(Items.FILLED_MAP)) && isCuttablePlant(state) && ExileSkills.has(p, FORAGE_PATCH)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!HarvestMap.mark(p, pos, held, state)) {
                Cue.no(p);
                return;
            }
            String patchKey = level.dimension().location() + "/" + pos.asLong();
            CompoundTag patches = p.getPersistentData().getCompound(FORAGE_PATCH_KEY);
            patches.putLong(patchKey, level.getGameTime());
            p.getPersistentData().put(FORAGE_PATCH_KEY, patches);
            Cue.mark(p, pos);
            ExileXp.awardFirst(p, Skill.FORAGING, 3.0, "forage_patch:" + patchKey);
            return;
        }

        // 0d. Critter Lure: sneak-use a honey bottle or bait jar on a wild plant or log at night to draw critters
        if (p.isSecondaryUseActive() && isBaitJar(held) && (isCuttablePlant(state) || state.is(BlockTags.LOGS))
                && ExileSkills.has(p, CRITTER_LURE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!LocalSky.nightAt(level, pos)) {
                Cue.no(p, pos, Why.TIME);
                return;
            }
            long now = level.getGameTime();
            if (!FieldSites.mark(p, pos, "baitJar")) return;
            var site = FieldMarks.get(level).sites.get(pos.asLong());
            site.putLong("end", now + LURE_DURATION);
            Cue.show(p, pos, held.copyWithCount(1));
            if (!p.getAbilities().instabuild) held.shrink(1);
            drawCritters(p, level, pos);
            Cue.burst(level, pos.getCenter().add(0, 0.3, 0), SoundEvents.HONEY_DRINK, 0.7F, 1.2F, ParticleTypes.GLOW, 8);
            ExileXp.awardFirst(p, Skill.FORAGING, 4.0, "critter_lure:" + (now / 24000L));
            return;
        }

        // 1. Wild Cutting: shears on a wild plant -> take a cutting without breaking the plant
        if ((held.is(Items.SHEARS) || held.canPerformAction(ItemAbilities.SHEARS_HARVEST))
                && isCuttablePlant(state) && ExileSkills.has(p, WILD_CUTTING)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            long key = pos.asLong();
            long now = level.getGameTime();
            Long last = CUT_TIMES.get(key);
            if (last != null && now - last < CUTTING_COOLDOWN) {
                Cue.no(p, pos, Why.TIME);
                return;
            }
            ItemStack cutting = state.getBlock().getCloneItemStack(level, pos, state);
            if (cutting.isEmpty()) return;
            CUT_TIMES.put(key, now);
            if (CUT_TIMES.size() > 512) CUT_TIMES.values().removeIf(t -> now - t >= CUTTING_COOLDOWN);
            if (!p.getAbilities().instabuild) held.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            if (!p.getInventory().add(cutting)) p.drop(cutting, false);
            ExileXp.awardFirst(p, Skill.FORAGING, 4.0, "cutting:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            Cue.burst(level, pos.getCenter(), SoundEvents.SHEEP_SHEAR, 0.7F, 1.15F, ParticleTypes.COMPOSTER, 5);
            return;
        }

        // 2. Wild Fibre: use 2 wild reeds/nettles/ferns/vines on a Loom -> spin into 1 String
        if (state.is(Blocks.LOOM) && isWildFibre(held) && ExileSkills.has(p, WILD_FIBRE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (held.getCount() < 2) {
                Cue.no(p, pos, Why.MISSING);
                return;
            }
            if (!p.getAbilities().instabuild) held.shrink(2);
            ItemStack cord = new ItemStack(Items.STRING);
            if (!p.getInventory().add(cord)) p.drop(cord, false);
            ExileXp.awardFirst(p, Skill.FORAGING, 3.0, "fibre:" + BuiltInRegistries.ITEM.getKey(held.getItem()));
            level.playSound(null, pos, SoundEvents.UI_LOOM_TAKE_RESULT, SoundSource.BLOCKS, 0.7F, 1.1F);
        }
    }

    static boolean bait(ServerLevel level, BlockPos pos, CompoundTag site) {
        if (level.getGameTime() >= site.getLong("end") || !LocalSky.nightAt(level, pos)
                || !PerkAction.name(level.getBlockState(pos)).equals(site.getString("block"))) return false;
        if (level.getGameTime() % 40 == 0) {
            var owner = com.cybersicilian.exile_core.character.Characters.awake(level.getServer(), site.getUUID("owner"));
            if (owner != null && owner.level() == level) drawCritters(owner, level, pos);
        }
        return true;
    }

    private static void drawCritters(ServerPlayer p, ServerLevel level, BlockPos lurePos) {
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(lurePos).inflate(16.0);
        for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box,
                m -> com.cybersicilian.exile_core.critters.CritterNet.catchable(p, m)
                        && level.getBiome(m.blockPosition()).equals(level.getBiome(lurePos)))) {
            mob.getNavigation().moveTo(lurePos.getX() + 0.5, lurePos.getY() + 0.5, lurePos.getZ() + 0.5, 1.1);
        }
    }

    static boolean isBaitJar(ItemStack stack) {
        if (stack.is(Items.HONEY_BOTTLE)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("bait") && (path.contains("bottle") || path.contains("jar"));
    }

    /** Bark Tan: stripping any log yields a bundle of Tan Bark for alum-free hide tanning. */
    private static void onStripBark(BlockEvent.BlockToolModificationEvent e) {
        if (e.isSimulated() || e.isCanceled() || !e.getState().is(BlockTags.LOGS) || e.getItemAbility() != ItemAbilities.AXE_STRIP
                || !(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !ExileSkills.has(p, BARK_TAN)) return;
        Block.popResource(p.serverLevel(), e.getPos(), makeTanBark());
        ExileXp.awardFirst(p, Skill.FORAGING, 3.0, "bark_strip:" + BuiltInRegistries.BLOCK.getKey(e.getState().getBlock()));
    }

    /** Rare Find: once per day per biome, highlights the rarest wild herb or flower within 16 blocks. */
    private static void onRareFindTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 100 != 37
                || !p.isAlive() || !NicheActs.real(p) || !ExileSkills.has(p, RARE_FIND)) return;
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        String biome = level.getBiome(at).unwrapKey().map(k -> k.location().toString()).orElse("unknown");
        long today = LocalSky.localDayAt(level, at);
        CompoundTag seen = PerkAction.state(p).getCompound(RARE_FIND_KEY);
        if (seen.contains(biome) && seen.getLong(biome) == today) return;
        BlockPos best = findRarestHerb(level, at);
        if (best == null) return;
        seen.putLong(biome, today);
        PerkAction.state(p).put(RARE_FIND_KEY, seen);
        Cue.mark(p, best);
        Cue.burst(level, best.getCenter().add(0, 0.3, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1.4F,
                ParticleTypes.END_ROD, 6);
    }

    static BlockPos findRarestHerb(ServerLevel level, BlockPos center) {
        var biome = level.getBiome(center);
        Map<Block, Integer> counts = new HashMap<>();
        Map<Block, BlockPos> nearest = new java.util.LinkedHashMap<>();
        for (var pos : BlockSense.near(level, center, 16, state -> herbRarity(state) > 0, Integer.MAX_VALUE)) {
            if (!level.getBiome(pos).equals(biome)) continue;
            Block block = level.getBlockState(pos).getBlock();
            counts.merge(block, 1, Integer::sum);
            nearest.putIfAbsent(block, pos);
        }
        BlockPos best = null;
        int fewest = Integer.MAX_VALUE, score = 0;
        for (var entry : nearest.entrySet()) {
            int count = counts.get(entry.getKey());
            int rank = herbRarity(level.getBlockState(entry.getValue()));
            if (count < fewest || count == fewest && rank > score) {
                fewest = count;
                score = rank;
                best = entry.getValue();
            }
        }
        return best;
    }

    static int herbRarity(BlockState s) {
        if (s.isAir()) return 0;
        if (s.getBlock().asItem().builtInRegistryHolder().is(HERBS)) return 3;
        if (s.is(Blocks.LILY_OF_THE_VALLEY) || s.is(Blocks.BLUE_ORCHID) || s.is(Blocks.ALLIUM)
                || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.SWEET_BERRY_BUSH)) return 2;
        if (s.is(BlockTags.FLOWERS)) return 1;
        return 0;
    }

    static boolean isCuttablePlant(BlockState s) {
        return s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.FERN) || s.is(Blocks.LARGE_FERN) || s.is(Blocks.SUGAR_CANE)
                || s.is(Blocks.BAMBOO) || s.is(Blocks.CACTUS)
                || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM);
    }

    static boolean isWildFibre(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.SUGAR_CANE) || stack.is(Items.FERN) || stack.is(Items.LARGE_FERN)
                || stack.is(Items.SHORT_GRASS) || stack.is(Items.TALL_GRASS)
                || stack.is(Items.VINE) || stack.is(Items.KELP) || stack.is(Items.HANGING_ROOTS)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("nettle") || path.contains("reed") || path.contains("hemp") || path.contains("flax");
    }

    static boolean isRawHide(ItemStack stack) {
        if (stack.isEmpty() || stack.is(Items.LEATHER)) return false;
        if (stack.is(Items.RABBIT_HIDE)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("hide") || path.contains("pelt") || path.contains("rawhide");
    }

    /** Poultice: a crouched use of a herb in the hand. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !NicheActs.real(p)) return;
        ItemStack herb = e.getItemStack();
        if (herb.is(CampfireRegistry.BOW_DRILL.get()) && tinder(p)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!PerkAction.ready(p, "findTinder", 200)) return;
            if (!p.getAbilities().instabuild)
                herb.hurtAndBreak(1, p, net.minecraft.world.entity.LivingEntity.getSlotForHand(e.getHand()));
            PerkAction.give(p, new ItemStack(Items.DEAD_BUSH));
            Cue.done(p.serverLevel(), p.blockPosition());
            return;
        }
        if (!herb.is(HERBS) || !ExileSkills.has(p, POULTICE)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (ExileBody.treatNeediest(p, Treatments.Treatment.BANDAGE).isEmpty()) {
            Cue.no(p, Why.DONE);
            return;
        }
        if (!p.getAbilities().instabuild) herb.shrink(1);
        Cue.burst(p.serverLevel(), Cue.hands(p), SoundEvents.GENERIC_EAT, 0.5F, 1.2F, ParticleTypes.COMPOSTER, 6);
    }

    /** Off the Land: raw produce eaten counts as a cooked dish toward variety (the raw tier itself counts for none). */
    private static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack eaten = e.getItem();
        Food food = FoodStacks.food(eaten);
        if (food == null || food.tier() != FoodTier.RAW || !foraged(eaten) || !ExileSkills.has(p, OFF_THE_LAND)) return;
        FoodState state = p.getData(ExileFood.STATE);
        double before = state.varietyHearts();
        if (state.recordEaten(food.id(), FoodTier.COOKED) && state.varietyHearts() > before) {
            Cue.burst(p.serverLevel(), p.position().add(0, 1.6, 0), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6F, 1.4F,
                    ParticleTypes.HEART, 3);
        }
    }

    /** Produce a forager picks: fruit, berries, vegetables. */
    static boolean foraged(ItemStack stack) {
        return stack.is(Tags.Items.FOODS_FRUIT) || stack.is(Tags.Items.FOODS_BERRY) || stack.is(Tags.Items.FOODS_VEGETABLE);
    }
}
