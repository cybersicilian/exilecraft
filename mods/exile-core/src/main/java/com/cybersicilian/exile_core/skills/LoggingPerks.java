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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Logging's hand perks: Bark Stripper (stripping a log keeps its bark), Timber! (the shout that clears the ground under
 * a falling tree) and Limbing (the felled tree sheds its branches as sticks). The last two hear of a felled tree from
 * {@code compat/DynamicTreesCompat}; the rest of the skill waits in perk_status/deferred.json.
 */
public final class LoggingPerks {
    public static final String BARK_STRIPPER = "logging.bark_stripper", TIMBER = "logging.timber", LIMBING = "logging.limbing";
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
