package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Farming's tree perks (#2421), on Dynamic Trees' fruit trees, reached by class name as {@code compat/TreeWork} does
 * (a branch is a {@code BranchBlock}, a fruit a {@code FruitBlock} whose {@code age} is at its top):
 * <ul>
 *   <li><b>Shake the Tree</b>: strike a trunk and every ripe fruit in its crown (5 blocks round, 12 up) drops.</li>
 *   <li><b>Tree Sense</b>: touch a trunk bare-handed and a dial over it shows how near its crown's furthest-on fruit is
 *       to ripe, with that fruit in its face; a tree not in fruit gives a shake of the head.</li>
 * </ul>
 * The breeder's perks live where crops carry genes, Exile Genomics' {@code CropPerks}: <b>Backcross</b> ({@link #BACKCROSS})
 * <b>Hand Pollination</b> ({@link #HAND_POLLINATION}) and <b>Seed Saving</b> ({@link #SEED_SAVING}).
 */
public final class FarmPerks {
    public static final String SHAKE = "farming.shake_the_tree", BACKCROSS = "farming.backcross",
            HAND_POLLINATION = "farming.hand_pollination", TREE_SENSE = "farming.tree_sense",
            SEED_SAVING = "farming.seed_saving", COVER_CROPS = "farming.cover_crops",
            MUTATION_SENSE = "farming.mutation_sense", HOT_COMPOST = "farming.hot_compost",
            SMUDGE_POTS = "farming.smudge_pots", SEED_VAULT = "farming.seed_vault",
            COMPANION_PLANTING = "farming.companion_planting", TERRACING = "farming.terracing",
            TOPWORKING = "farming.topworking", TWIN_GRAFT = "farming.twin_graft";
    static final String VAULTED_KEY = "exile_seed_vaulted";
    static final int CROWN = 5, CROWN_UP = 12, SHAKE_EVERY = 20, COVER_REACH = 32,
            COMPOST_RIM = 3, SMUDGE_REACH = 8, FIELD_EVERY = 100, FIELD_RADIUS = 10;
    /** Nitrogen restored per growth step for a cover crop tended by a holder of {@link #COVER_CROPS}. */
    static final double COVER_NITROGEN_FLOOR = 0.05;
    private static final java.util.Map<Long, java.util.List<net.minecraft.resources.ResourceLocation>> GRAFTS = new java.util.HashMap<>();

    private FarmPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FarmPerks::onStrike);
        NeoForge.EVENT_BUS.addListener(FarmPerks::onTouch);
        NeoForge.EVENT_BUS.addListener(FarmPerks::onVaultSeeds);
        NeoForge.EVENT_BUS.addListener(FarmPerks::onGraftTree);
        NeoForge.EVENT_BUS.addListener(FarmPerks::onFieldTick);
    }

    /** Returns the fruit scion ids grafted onto the tree trunk at {@code pos} (0, 1 for Topworking, or 2 for Twin Graft). */
    public static java.util.List<net.minecraft.resources.ResourceLocation> graftedFruits(BlockPos pos) {
        return GRAFTS.getOrDefault(pos.asLong(), java.util.List.of());
    }

    /** Topworking & Twin Graft: sneak-use a fruit scion with shears in off-hand onto a tree log/branch to graft it. */
    private static void onGraftTree(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        net.minecraft.world.item.ItemStack fruit = p.getMainHandItem();
        if (!isFruitScion(fruit) || !p.getOffhandItem().is(net.minecraft.world.item.Items.SHEARS)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(net.minecraft.tags.BlockTags.LOGS) && !is(state.getBlock(), "BranchBlock")) return;
        boolean canTopwork = ExileSkills.has(p, TOPWORKING);
        boolean canTwin = ExileSkills.has(p, TWIN_GRAFT);
        if (!canTopwork && !canTwin) return;
        net.minecraft.resources.ResourceLocation fruitId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(fruit.getItem());
        java.util.List<net.minecraft.resources.ResourceLocation> existing = GRAFTS.computeIfAbsent(pos.asLong(), k -> new java.util.ArrayList<>());
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        int limit = canTwin ? 2 : 1;
        if (existing.contains(fruitId) || existing.size() >= limit) {
            Cue.no(p, pos, Why.DONE);
            return;
        }
        existing.add(fruitId);
        if (!p.getAbilities().instabuild) fruit.shrink(1);
        level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8F, existing.size() == 2 ? 1.35F : 1.05F);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
        Cue.done(level, pos);
        com.cybersicilian.exile_core.data.ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.FARMING,
                existing.size() == 2 ? 6.0 : 4.0, "graft:" + existing.size() + ":" + fruitId);
    }

    static boolean isFruitScion(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(net.minecraft.world.item.Items.APPLE) || stack.is(net.minecraft.world.item.Items.SWEET_BERRIES)
                || stack.is(net.minecraft.world.item.Items.GLOW_BERRIES) || stack.is(net.minecraft.world.item.Items.CHORUS_FRUIT)) return true;
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("apple") || path.contains("peach") || path.contains("pear") || path.contains("plum")
                || path.contains("cherry") || path.contains("orange") || path.contains("lemon") || path.contains("berry");
    }

    /** Companion Planting (adjacent differing crops boost growth) and Terracing (hillside farmland stays wet). */
    private static void onFieldTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % FIELD_EVERY != 29 || !NicheActs.real(p)) return;
        boolean companion = ExileSkills.has(p, COMPANION_PLANTING);
        boolean terracing = ExileSkills.has(p, TERRACING);
        if (!companion && !terracing) return;
        ServerLevel level = p.serverLevel();
        BlockPos origin = p.blockPosition();
        if (terracing) {
            for (BlockPos probe : BlockPos.betweenClosed(
                    origin.offset(-FIELD_RADIUS, -3, -FIELD_RADIUS), origin.offset(FIELD_RADIUS, 3, FIELD_RADIUS))) {
                if (!level.isLoaded(probe)) continue;
                BlockState s = level.getBlockState(probe);
                if (s.getBlock() instanceof net.minecraft.world.level.block.FarmBlock
                        && s.getValue(net.minecraft.world.level.block.FarmBlock.MOISTURE) < net.minecraft.world.level.block.FarmBlock.MAX_MOISTURE
                        && isTerraced(level, probe)) {
                    level.setBlock(probe, s.setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE,
                            net.minecraft.world.level.block.FarmBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS);
                }
            }
        }
        if (companion) {
            int boosted = 0;
            for (int i = 0; i < 12 && boosted < 4; i++) {
                BlockPos at = origin.offset(level.random.nextInt(FIELD_RADIUS * 2 + 1) - FIELD_RADIUS,
                        level.random.nextInt(5) - 2, level.random.nextInt(FIELD_RADIUS * 2 + 1) - FIELD_RADIUS);
                if (!level.isLoaded(at)) continue;
                BlockState s = level.getBlockState(at);
                if (!(s.getBlock() instanceof net.minecraft.world.level.block.CropBlock c) || c.isMaxAge(s)) continue;
                if (!hasCompanion(level, at, s)) continue;
                s.randomTick(level, at, level.random);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.COMPOSTER,
                        at.getX() + 0.5, at.getY() + 0.4, at.getZ() + 0.5, 2, 0.2, 0.1, 0.2, 0);
                boosted++;
            }
        }
    }

    /** Companion Planting ({@link #COMPANION_PLANTING}): true when an adjacent block is a different crop or flower. */
    public static boolean hasCompanion(ServerLevel level, BlockPos pos, BlockState state) {
        Block self = state.getBlock();
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos n = pos.relative(d);
            if (!level.isLoaded(n)) continue;
            BlockState ns = level.getBlockState(n);
            if (ns.getBlock() == self) continue;
            if (ns.getBlock() instanceof net.minecraft.world.level.block.CropBlock
                    || ns.is(net.minecraft.tags.BlockTags.FLOWERS)) {
                return true;
            }
        }
        return false;
    }

    /** Terracing ({@link #TERRACING}): true when farmland is stepped into a hillside (a solid wall 1 block higher beside it). */
    public static boolean isTerraced(ServerLevel level, BlockPos farmlandPos) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos step = farmlandPos.relative(d).above();
            if (!level.isLoaded(step)) continue;
            BlockState s = level.getBlockState(step);
            if (s.is(net.minecraft.tags.BlockTags.DIRT) || s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                    || s.getBlock() instanceof net.minecraft.world.level.block.FarmBlock) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code seeds} were sealed in a Seed Vault ({@link #SEED_VAULT}) so they never spoil. */
    public static boolean vaulted(net.minecraft.world.item.ItemStack seeds) {
        return !seeds.isEmpty() && seeds.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.EMPTY).contains(VAULTED_KEY);
    }

    /**
     * Hot Compost ({@code farming.hot_compost}, #1818): an active filled composter (level >= 4) within
     * {@value #COMPOST_RIM} blocks of a formed greenhouse warms the house when tended by a Hot Compost farmer.
     */
    public static boolean hotCompostNear(ServerLevel level, net.minecraft.world.level.levelgen.structure.BoundingBox beds) {
        if (!hasOnlineFarmer(level, HOT_COMPOST)) return false;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = beds.minX() - COMPOST_RIM; x <= beds.maxX() + COMPOST_RIM; x++) {
            for (int y = beds.minY() - 1; y <= beds.maxY() + 1; y++) {
                for (int z = beds.minZ() - COMPOST_RIM; z <= beds.maxZ() + COMPOST_RIM; z++) {
                    m.set(x, y, z);
                    if (!level.isLoaded(m)) continue;
                    BlockState s = level.getBlockState(m);
                    if (s.is(net.minecraft.world.level.block.Blocks.COMPOSTER)
                            && s.getValue(net.minecraft.world.level.block.ComposterBlock.LEVEL) >= 4) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Smudge Pots ({@code farming.smudge_pots}, #1818): a lit campfire or heated cauldron within
     * {@value #SMUDGE_REACH} blocks shelters crops and fruit trees out of season when tended by a Smudge Pots farmer.
     */
    public static boolean smudgePotNear(ServerLevel level, BlockPos pos) {
        if (!hasOnlineFarmer(level, SMUDGE_POTS)) return false;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -SMUDGE_REACH; dx <= SMUDGE_REACH; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -SMUDGE_REACH; dz <= SMUDGE_REACH; dz++) {
                    m.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (!level.isLoaded(m)) continue;
                    BlockState s = level.getBlockState(m);
                    if (s.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock
                            && s.hasProperty(net.minecraft.world.level.block.CampfireBlock.LIT)
                            && s.getValue(net.minecraft.world.level.block.CampfireBlock.LIT)) {
                        return true;
                    }
                    if (s.getBlock() instanceof com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock
                            && com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock.heated(level, m)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean hasOnlineFarmer(ServerLevel level, String perk) {
        for (ServerPlayer p : level.players()) {
            if (NicheActs.real(p) && ExileSkills.has(p, perk)) return true;
        }
        return false;
    }

    /** Seed Vault: sneak-use seeds on a barrel or chest to seal them against spoilage and keep their line. */
    private static void onVaultSeeds(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p) || !ExileSkills.has(p, SEED_VAULT)) return;
        net.minecraft.world.item.ItemStack held = p.getMainHandItem();
        if (!isSeed(held)) return;
        Block b = e.getLevel().getBlockState(e.getPos()).getBlock();
        if (!b.defaultBlockState().is(net.neoforged.neoforge.common.Tags.Blocks.BARRELS_WOODEN) && !b.defaultBlockState().is(net.neoforged.neoforge.common.Tags.Blocks.CHESTS_WOODEN)) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if (vaulted(held)) {
            Cue.no(p, e.getPos(), Why.DONE);
            return;
        }
        long today = com.cybersicilian.exile_core.food.FoodStacks.today(p.level());
        held.set(com.cybersicilian.exile_core.food.ExileFood.STAMP.get(),
                new com.cybersicilian.exile_core.food.FoodStamp(today, 0, 0, 999f, 999f, false));
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                held, tag -> tag.putBoolean(VAULTED_KEY, true));
        com.cybersicilian.exile_core.data.ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.FARMING, 4.0,
                "seed_vault:" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()));
        Cue.done(p.serverLevel(), e.getPos());
        p.level().playSound(null, e.getPos(), SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.7F, 1.2F);
    }

    static boolean isSeed(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(net.neoforged.neoforge.common.Tags.Items.SEEDS)) return true;
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.endsWith("_seeds") || path.endsWith("_seed");
    }

    /**
     * Cover Crops (#1818): when a nitrogen-fixing legume or clover crop grows near a farmer holding
     * {@link #COVER_CROPS}, it puts back double its usual nitrogen (or at least {@value #COVER_NITROGEN_FLOOR}).
     */
    public static com.cybersicilian.exile.rules.SoilNutrients coverCropNitrogen(
            ServerLevel level, BlockPos pos, BlockState state, com.cybersicilian.exile.rules.SoilNutrients gives) {
        boolean legume = gives.nitrogen() > 0 || isCoverCrop(state);
        if (!legume) return gives;
        double r2 = (double) COVER_REACH * COVER_REACH;
        boolean tended = false;
        for (ServerPlayer p : level.players()) {
            if (NicheActs.real(p) && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= r2
                    && ExileSkills.has(p, COVER_CROPS)) {
                tended = true;
                break;
            }
        }
        if (!tended) return gives;
        double boosted = Math.min(1.0, Math.max(gives.nitrogen() * 2.0, COVER_NITROGEN_FLOOR));
        return new com.cybersicilian.exile.rules.SoilNutrients(boosted, gives.phosphorus(), gives.potassium());
    }

    /** Recognizes clover, bean, pea, soy, lentil, alfalfa and peanut cover crops by block registry path. */
    static boolean isCoverCrop(BlockState state) {
        String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains("clover") || path.contains("bean") || path.contains("pea")
                || path.contains("soy") || path.contains("lentil") || path.contains("alfalfa")
                || path.contains("peanut");
    }

    /** Tree Sense: a bare-handed touch on a trunk reads its crown's ripest fruit. */
    private static void onTouch(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !p.getMainHandItem().isEmpty()
                || p.isShiftKeyDown() || !(p.level() instanceof ServerLevel level)) return;
        if (!is(level.getBlockState(e.getPos()).getBlock(), "BranchBlock") || !NicheActs.real(p) || !ExileSkills.has(p, TREE_SENSE)) return;
        BlockPos at = e.getPos();
        double best = -1;
        BlockPos fruit = null;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-CROWN, 0, -CROWN), at.offset(CROWN, CROWN_UP, CROWN))) {
            double share = ripeness(level.getBlockState(q));
            if (share > best) {
                best = share;
                fruit = q.immutable();
            }
        }
        if (fruit == null) {
            Cue.no(p, at, Why.EMPTY);
            return;
        }
        BlockState f = level.getBlockState(fruit);
        Cue.glance(p, at, Cue.Gauge.TIME, best, f.getBlock().getCloneItemStack(level, fruit, f));
    }

    private static void onStrike(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(e.getEntity() instanceof ServerPlayer p)
                || !(p.level() instanceof ServerLevel level)) return;
        if (!is(level.getBlockState(e.getPos()).getBlock(), "BranchBlock") || !NicheActs.real(p) || !ExileSkills.has(p, SHAKE)
                || !NicheActs.rationed(p, "shake_tree", SHAKE_EVERY)) return;
        BlockPos at = e.getPos();
        int dropped = 0;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-CROWN, 0, -CROWN), at.offset(CROWN, CROWN_UP, CROWN))) {
            BlockState s = level.getBlockState(q);
            if (ripe(s)) {
                level.destroyBlock(q.immutable(), true, p);
                dropped++;
            }
        }
        if (dropped > 0) level.playSound(null, at, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
    }

    /** A Dynamic Trees fruit at its top age. */
    private static boolean ripe(BlockState s) {
        return ripeness(s) >= 1;
    }

    /** How far a Dynamic Trees fruit is toward ripe, its age over the top age (0 to 1); -1 for anything else. */
    private static double ripeness(BlockState s) {
        if (s.isAir() || !is(s.getBlock(), "FruitBlock")) return -1;
        for (Property<?> prop : s.getProperties()) {
            if (prop instanceof IntegerProperty age && "age".equals(prop.getName())) {
                int top = age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
                return top <= 0 ? 1 : (double) s.getValue(age) / top;
            }
        }
        return -1;
    }

    /** Whether a block is Dynamic Trees' {@code simple} kind, by its class or a superclass. */
    private static boolean is(Block block, String simple) {
        for (Class<?> c = block.getClass(); c != null && c != Block.class; c = c.getSuperclass()) {
            if (c.getName().startsWith("com.dtteam.dynamictrees.") && c.getSimpleName().equals(simple)) return true;
        }
        return false;
    }
}
