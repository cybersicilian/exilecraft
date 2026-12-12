package com.cybersicilian.exile_core.compat.vitae;

import com.breakinblocks.neovitae.common.block.BlockInversionPillarEnd;
import com.breakinblocks.neovitae.common.block.NVBlocks;
import com.breakinblocks.neovitae.common.block.type.PillarCapType;
import com.breakinblocks.neovitae.common.blockentity.DungeonControllerBlockEntity;
import com.breakinblocks.neovitae.common.blockentity.InversionPillarBlockEntity;
import com.breakinblocks.neovitae.common.dataattachment.DungeonExitData;
import com.breakinblocks.neovitae.common.dataattachment.NVDataAttachments;
import com.breakinblocks.neovitae.common.dimension.DungeonDimensionHelper;
import com.breakinblocks.neovitae.structures.DungeonSynthesizer;
import com.breakinblocks.neovitae.structures.ModRoomPools;
import com.breakinblocks.neovitae.util.helper.AnimaHelper;
import com.hollingsworth.arsnouveau.api.registry.RitualRegistry;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The Demon Realm opens from Ars' ritual brazier, the pack's one ritual system (#1528, #2505). Neo Vitae's two dungeon
 * rituals (Breaching the Edge, Highway to Hell) needed its master ritual stone, inscribed stones, scribe tools and
 * activation crystals; those are cut, and these two Ars tablets do the same job: the rite builds the Demon Realm's
 * entrance with Neo Vitae's own dungeon synthesizer, stands an inversion pillar beside the brazier that carries the
 * player there, and one in the Realm that brings them back (the jar's {@code DungeonRitualBase}, without the stone
 * layout). The tablet is the cost; Ars registers its item ({@code exile_core:ritual_edge_breach},
 * {@code exile_core:ritual_hell_highway}) from {@link RitualRegistry}, so {@link #init()} runs in the mod constructor,
 * before item registration. Loaded only with both Ars Nouveau and Neo Vitae.
 */
public final class DemonRealmRites {
    private DemonRealmRites() {}

    public static void init() {
        RitualRegistry.registerRitual(new EdgeBreach());
        RitualRegistry.registerRitual(new HellHighway());
    }

    /** Breaching the Edge: the Antechamber, Neo Vitae's mini dungeon. */
    public static final class EdgeBreach extends Rite {
        public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("exile_core", "ritual_edge_breach");

        @Override public ResourceLocation getRegistryName() { return ID; }
        @Override ResourceLocation entrances() { return ModRoomPools.MINI_DUNGEON_ENTRANCES; }
        @Override boolean endless() { return false; }
    }

    /** Highway to Hell: the endless dungeon (Mines, the Foreman); its controller remembers the way out. */
    public static final class HellHighway extends Rite {
        public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("exile_core", "ritual_hell_highway");

        @Override public ResourceLocation getRegistryName() { return ID; }
        @Override ResourceLocation entrances() { return ModRoomPools.STANDARD_DUNGEON_ENTRANCES; }
        @Override boolean endless() { return true; }
    }

    /** One rite: checks the ground by the brazier, then builds the entrance and both pillars in its first tick. */
    abstract static class Rite extends AbstractRitual {
        /** The pillar stands three blocks north of the brazier: bloodstone on the brazier's level, cap, pillar, cap. */
        private static final int REACH = 3;

        abstract ResourceLocation entrances();

        abstract boolean endless();

        @Override
        public boolean canStart(@Nullable Player player) {
            Level level = getWorld();
            BlockPos brazier = getPos();
            if (level == null || brazier == null || level.isClientSide()) return true;
            Component refusal = null;
            if (DungeonDimensionHelper.isDungeonDimension(level)) {
                refusal = Component.translatable("exile_core.ritual.demon_realm.inside");
            } else if (!clear(level, pillar(brazier))) {
                refusal = Component.translatable("exile_core.ritual.demon_realm.blocked");
            }
            if (refusal != null && player instanceof net.minecraft.server.level.ServerPlayer sp) com.cybersicilian.exile_core.cue.Cue.no(sp, brazier, com.cybersicilian.exile_core.cue.Why.PLACE);
            return refusal == null;
        }

        @Override
        protected void tick() {
            if (!(getWorld() instanceof ServerLevel here) || getPos() == null || isDone()) return;
            setFinished();
            Player player = playerUUID == null ? null : here.getPlayerByUUID(playerUUID);
            ServerLevel realm = DungeonDimensionHelper.getDungeonWorld(here);
            BlockPos controller = AnimaHelper.getSpawnPositionOfDungeon();
            if (player == null || realm == null || controller == null) return;

            BlockPos[] built = new DungeonSynthesizer().generateInitialRoom(entrances(), realm.random, realm, controller);
            BlockPos arrival = built[0];
            BlockPos exit = built[1];
            player.setData(NVDataAttachments.DUNGEON_EXIT.get(),
                    DungeonExitData.of(here, player.blockPosition()).withControllerPos(controller));

            BlockPos out = pillar(getPos());
            standPillar(here, out, realm, arrival);
            standPillar(realm, exit, here, getPos().north(REACH - 1));   // back on foot between brazier and pillar
            if (endless() && realm.getBlockEntity(controller) instanceof DungeonControllerBlockEntity c) c.setPortalPos(exit);
            AnimaHelper.incrementDungeonCounter();
            strike(here, out);
        }

        private static BlockPos pillar(BlockPos brazier) {
            return brazier.north(REACH).above(2);
        }

        /** The four blocks the pillar takes (bloodstone, bottom cap, pillar, top cap) can be replaced. */
        private static boolean clear(Level level, BlockPos pillar) {
            for (int dy = -2; dy <= 1; dy++) {
                BlockState state = level.getBlockState(pillar.above(dy));
                if (!state.isAir() && !state.canBeReplaced()) return false;
            }
            return true;
        }

        /** An inversion pillar on its caps over bloodstone, sending whoever uses it to {@code to} in {@code there}. */
        private static void standPillar(Level level, BlockPos at, Level there, BlockPos to) {
            level.setBlockAndUpdate(at.below(2), NVBlocks.BLOODSTONE.block().get().defaultBlockState());
            level.setBlockAndUpdate(at.below(), cap(PillarCapType.BOTTOM));
            level.setBlockAndUpdate(at, NVBlocks.INVERSION_PILLAR.block().get().defaultBlockState());
            level.setBlockAndUpdate(at.above(), cap(PillarCapType.TOP));
            if (level.getBlockEntity(at) instanceof InversionPillarBlockEntity pillar) pillar.setDestination(there, to);
        }

        private static BlockState cap(PillarCapType type) {
            return NVBlocks.INVERSION_PILLAR_CAP.block().get().defaultBlockState().setValue(BlockInversionPillarEnd.TYPE, type);
        }

        private static void strike(Level level, BlockPos at) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt == null) return;
            bolt.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
    }
}
