package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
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
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Logging's hand perks: Bark Stripper (stripping a log keeps its bark), Timber! (the shout that clears the ground under
 * a falling tree), Limbing (the felled tree sheds its branches as sticks) and Thinning (the young trees round a felled one grow on). The last three hear of a felled tree from
 * {@code compat/DynamicTreesCompat}; the rest of the skill waits in perk_status/deferred.json.
 */
public final class LoggingPerks {
    public static final String BARK_STRIPPER = "logging.bark_stripper", TIMBER = "logging.timber", LIMBING = "logging.limbing",
            THINNING = "logging.thinning";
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
