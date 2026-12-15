package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile.rules.story.facts.SiteTexts;
import com.cybersicilian.exile_legends.memorial.MemorialBlock;
import com.cybersicilian.exile_legends.memorial.MemorialBlockEntity;
import com.cybersicilian.exile_legends.memorial.MemorialInit;
import com.cybersicilian.exile_legends.realm.RealmData;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The ways into the delves on the surface (#2344). When a delve site's chunk is loaded, a hatch is set into the ground
 * at the site's spot: its mouth. Using the mouth takes you down into the delve; sneaking and using any block within
 * {@link #REACH} of the spot does too, so a mouth that was broken never shuts the place. Inside, sneaking and using a
 * block by the entrance takes you back out. Nothing happens by walking near: going in is always the player's choice.
 * The hatch stands in for the shell's doorway and its Exile Portals window until those are built (#1677, #1572).
 * Battlefields and tombs also raise a carved memorial stone beside the mouth from their {@link SiteAccount} (#3278).
 */
final class DelveMouths {
    /** Ticks between looks for loaded sites without a mouth. */
    private static final int EVERY = 40;
    /** How near the site's spot a sneaking use finds the way in, and how near the entrance one finds the way out. */
    static final int REACH = 2, OUT = 3;

    private DelveMouths() {}

    /** Sets a mouth at every planned site whose chunk is loaded and has none yet. */
    static void look(ServerLevel overworld) {
        if (overworld.getGameTime() % EVERY != 0) return;
        DelveData data = DelveData.get(overworld.getServer());
        if (!data.planned()) return;
        for (DelvePlanned p : data.delves()) {
            if (data.mouth(p.site()).isPresent() || !overworld.hasChunk(p.x() >> 4, p.z() >> 4)) continue;
            if (data.ruining(p.site())) continue;   // a town fell here: its ruin sets the mouth at the gate (#2328)
            data.mouth(p.site(), hatch(overworld, p.x(), p.z(), p.site()));
        }
    }

    /**
     * A hatch flush with the ground at a column (the site's spot, or the gate of the town that fell there); on water
     * or loose ground, one lying on top. Where it was set.
     */
    static BlockPos hatch(ServerLevel level, int x, int z, int site) {
        BlockPos air = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        BlockPos ground = air.below();
        BlockState hatch = Blocks.SPRUCE_TRAPDOOR.defaultBlockState();
        BlockPos mouth;
        if (level.getBlockState(ground).isSolid() && level.getFluidState(ground).isEmpty()) {
            level.setBlockAndUpdate(ground, hatch.setValue(TrapDoorBlock.HALF, Half.TOP));
            mouth = ground;
        } else {
            if (level.getBlockState(air).canBeReplaced()) level.setBlockAndUpdate(air, hatch.setValue(TrapDoorBlock.HALF, Half.BOTTOM));
            mouth = air;
        }
        placeMemorial(level, mouth, site);
        return mouth;
    }

    /** Stands a carved memorial stone beside a battlefield or tomb mouth from its ledger {@link SiteAccount} (#3278). */
    private static void placeMemorial(ServerLevel level, BlockPos mouth, int site) {
        Optional<SiteAccount> account = RealmData.siteAccount(level.getServer(), site);
        Optional<String> text = account.flatMap(SiteTexts::memorialStone);
        if (text.isEmpty()) return;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos spot = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, mouth.relative(dir));
            BlockPos under = spot.below();
            if (!level.getBlockState(spot).canBeReplaced() || !level.getBlockState(under).isSolid()
                    || !level.getFluidState(under).isEmpty()) continue;
            BlockState stone = MemorialInit.MEMORIAL_STONE.get().defaultBlockState()
                    .setValue(MemorialBlock.FACING, dir.getOpposite())
                    .setValue(MemorialBlock.CARVED, true);
            if (!level.setBlockAndUpdate(spot, stone)) continue;
            if (level.getBlockEntity(spot) instanceof MemorialBlockEntity be) {
                be.carve(-(long) site - 1L, text.get(), account.get().house().orElse("the chroniclers"));
            }
            return;
        }
    }

    /** Using a mouth (or sneak-using by a site) goes in; sneak-using by a delve's entrance comes out. */
    static void use(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer player)
                || !(e.getLevel() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        DelveData data = DelveData.get(server);
        if (!data.planned()) return;
        BlockPos pos = e.getPos();
        if (DelvePlots.inside(level)) {
            if (player.isSecondaryUseActive() && DelvePlots.nearEntrance(level, pos, OUT)) {
                e.setCanceled(true);
                DelvePlots.leave(player);
            }
            return;
        }
        if (level != server.overworld()) return;
        OptionalInt mouth = data.mouthAt(pos);
        if (mouth.isPresent() && level.getBlockState(pos).getBlock() instanceof TrapDoorBlock) {
            e.setCanceled(true);
            DelvePlots.enter(player, mouth.getAsInt());
            return;
        }
        if (!player.isSecondaryUseActive()) return;
        nearSite(level, data, pos).ifPresent(site -> {
            e.setCanceled(true);
            DelvePlots.enter(player, site);
        });
    }

    /** The delve whose site spot lies within reach of {@code pos}, on the ground there. */
    private static Optional<Integer> nearSite(ServerLevel level, DelveData data, BlockPos pos) {
        for (DelvePlanned p : data.delves()) {
            if (Math.abs(p.x() - pos.getX()) > REACH || Math.abs(p.z() - pos.getZ()) > REACH) continue;
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.x(), p.z());
            if (Math.abs(pos.getY() - ground) <= REACH + 1) return Optional.of(p.site());
        }
        return Optional.empty();
    }
}
