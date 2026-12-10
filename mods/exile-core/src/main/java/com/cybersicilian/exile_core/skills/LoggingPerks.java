package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.lumber.Sawing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Logging's hand perks: Bark Stripper (stripping a log keeps its bark), Timber! (the shout that clears the ground under
 * a falling tree), Limbing (the felled tree sheds its branches as sticks) and Thinning (the young trees round a felled one grow on). The last three hear of a felled tree from
 * {@code compat/DynamicTreesCompat}. Sawdust (a log sawn on the sawhorse gives sawdust too, {@code lumber/SawhorseBlock})
 * and Seed Pocket (leaves now and then drop a seed of some other climate's tree, from {@code #dynamictrees:seeds}) are
 * here as well; Domino, Stump Puller and Lumberlord are in {@link TreeFellPerks}. The rest of the skill waits in
 * perk_status/deferred.json.
 */
public final class LoggingPerks {
    public static final String BARK_STRIPPER = "logging.bark_stripper", TIMBER = "logging.timber", LIMBING = "logging.limbing",
            THINNING = "logging.thinning", SAWDUST = "logging.sawdust", SEED_POCKET = "logging.seed_pocket";
    /** Sawdust: how much a hand-sawn log gives. Seed Pocket: the chance a broken leaf block holds a foreign seed. */
    static final int SAWDUST_COUNT = 2;
    static final float SEED_CHANCE = 0.04F;
    private static final TagKey<Item> SEEDS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("dynamictrees", "seeds"));
    /** Thinning: how far round the stump the grove is quickened, and how many growth ticks each young tree gets. */
    static final int GROVE = 8, GROVE_HEIGHT = 4, QUICKEN = 3;
    /** Branch blocks above the cut that make a felling a tree coming down, not a twig. */
    static final int TREE = 3;
    static final int CLEAR_RADIUS = 8, BRANCHES_PER_STICK = 3, MAX_STICKS = 16;
    private static final TagKey<Item> BARK_STRIPS = 
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bark_strips"));

    private LoggingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(LoggingPerks::onStrip);
        NeoForge.EVENT_BUS.addListener(LoggingPerks::onLeafDrops);
        TreeFellPerks.init();
    }

    /** Sawdust: {@code p} finished sawing a log on the sawhorse at {@code pos}; the dust falls with the planks. */
    public static void sawn(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (ExileSkills.has(p, SAWDUST)) Block.popResource(level, pos, Sawing.sawdust(SAWDUST_COUNT));
    }

    /** Seed Pocket: a broken leaf block now and then gives up a seed of a tree from somewhere else. */
    private static void onLeafDrops(BlockDropsEvent e) {
        if (!e.getState().is(BlockTags.LEAVES) || !(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = e.getLevel();
        if (level.random.nextFloat() >= SEED_CHANCE || !ExileSkills.has(p, SEED_POCKET)) return;
        BlockPos at = e.getPos();
        BuiltInRegistries.ITEM.getTag(SEEDS).flatMap(set -> set.getRandomElement(level.random)).ifPresent(seed ->
                e.getDrops().add(new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, new ItemStack(seed.value()))));
    }

    /** Bark Stripper: the bark comes away whole, for tannin and cork work. */
    private static void onStrip(BlockEvent.BlockToolModificationEvent e) {
        if (e.isSimulated() || e.getItemAbility() != ItemAbilities.AXE_STRIP || !(e.getPlayer() instanceof ServerPlayer p)
                || !NicheActs.real(p) || e.getState().getToolModifiedState(e.getContext(), ItemAbilities.AXE_STRIP, true) == null
                || !ExileSkills.has(p, BARK_STRIPPER)) return;
        BuiltInRegistries.ITEM.getTag(BARK_STRIPS).flatMap(tag -> tag.stream().findFirst())
                .ifPresent(bark -> Block.popResourceFromFace(p.serverLevel(), e.getPos(), e.getContext().getClickedFace(),
                        new ItemStack(bark.value(), 2)));
    }

    /** A tree of {@code branches} blocks is coming down at {@code cut}, felled by {@code p}. */
    public static void felled(ServerPlayer p, BlockPos cut, int branches) {
        if (branches < TREE) return;
        ServerLevel level = p.serverLevel();
        if (ExileSkills.has(p, TIMBER)) timber(level, cut);
        if (ExileSkills.has(p, LIMBING)) {
            Block.popResource(level, cut, new ItemStack(Items.STICK, Math.min(MAX_STICKS, branches / BRANCHES_PER_STICK)));
        }
        if (ExileSkills.has(p, THINNING)) thin(level, cut);
        TreeFellPerks.domino(p, cut);
    }

    /**
     * Thinning: with one tree out of the grove, the young trees round it (vanilla saplings, and Dynamic Trees' rooty soil,
     * which is what grows a DT tree) take a few growth ticks at once.
     */
    private static void thin(ServerLevel level, BlockPos cut) {
        for (BlockPos at : BlockPos.betweenClosed(cut.offset(-GROVE, -GROVE_HEIGHT, -GROVE), cut.offset(GROVE, GROVE_HEIGHT, GROVE))) {
            BlockState state = level.getBlockState(at);
            if (!state.isRandomlyTicking() || !(state.is(BlockTags.SAPLINGS)
                    || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("rooty"))) continue;
            BlockPos pos = at.immutable();
            for (int i = 0; i < QUICKEN; i++) {
                BlockState now = level.getBlockState(pos);
                if (now.isRandomlyTicking()) now.randomTick(level, pos, level.random);
            }
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0);
        }
    }

    /** The shout: every walking creature near the foot of the tree steps away from it. */
    private static void timber(ServerLevel level, BlockPos cut) {
        level.playSound(null, cut, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.PLAYERS, 1.5F, 1.4F);
        Vec3 from = Vec3.atBottomCenterOf(cut);
        for (PathfinderMob mob : level.getEntitiesOfClass(PathfinderMob.class, new AABB(cut).inflate(CLEAR_RADIUS))) {
            Vec3 to = DefaultRandomPos.getPosAway(mob, CLEAR_RADIUS * 2, 4, from);
            if (to != null) mob.getNavigation().moveTo(to.x, to.y, to.z, 1.3);
        }
    }
}
