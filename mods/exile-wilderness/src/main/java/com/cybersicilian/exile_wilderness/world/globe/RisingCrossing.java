package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.world.cannon.RisingPlan;
import com.cybersicilian.exile_wilderness.world.cannon.RisingWay;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Rising below the overworld (#1576; docs/stellar-cannon.md): the Cannon's bore in the Core, the Nether and the
 * Undergarden ({@link RisingPlan}), and the crossings between them.
 * <ul>
 *   <li><b>Built on approach.</b> The pregen circle never reaches the rim, so a section is laid the first time a
 *   player comes within {@link #NEAR} of its axis, or arrives by the bore: a walled shaft from just over the layer's
 *   floor to just under its roof, copper-banded, a ladder up its south side, soul lanterns up its north.</li>
 *   <li><b>Up.</b> Climb to the top of a section and you come out at the foot of the next; from the Undergarden's,
 *   on the tompion's dais in the overworld's bore.</li>
 *   <li><b>Down.</b> The dais refuses from above until someone has come up through it (a locked knock, no words).
 *   After that, sneaking on the dais goes down to the Undergarden's landing, and sneaking on a section's chiselled
 *   floor plate goes down to the next, and guides may sell the way ({@link RisingWay#openedFromAbove}).</li>
 * </ul>
 * Only on a world with the Boundary Seas, as the Cannon is. Moves wait for the end of the tick ({@link LayerCrossing}).
 */
public final class RisingCrossing {
    /** How near a section's axis a player must come for it to be laid. */
    static final int NEAR = 48;
    /** Ticks between looks, per player. */
    static final int LOOK = 10;

    private static final BlockState WALL = Blocks.DEEPSLATE_TILES.defaultBlockState();
    private static final BlockState BAND = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
    private static final BlockState FLOOR = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState PLATE = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState LANDING = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private RisingCrossing() {
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % LOOK != 0 || player.isSpectator()) {
            return;
        }
        BoundarySea sea = RingInstaller.sea();
        if (!sea.on()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (level.dimension() == Level.OVERWORLD) {
            atDais(player, level);
            return;
        }
        int i = RisingPlan.indexOf(level.dimension().location().toString());
        if (i < 0) {
            return;
        }
        BlockPos axis = axis(level, i, sea);
        double dx = player.getX() - (axis.getX() + 0.5), dz = player.getZ() - (axis.getZ() + 0.5);
        if (dx * dx + dz * dz > NEAR * NEAR) {
            return;
        }
        lay(level, i, sea);
        if (dx * dx + dz * dz > (RisingPlan.BORE + 0.5) * (RisingPlan.BORE + 0.5)) {
            return;
        }
        if (player.getY() >= top(level) - 3) { // the last rungs under the cap: feet can't stand higher
            LayerCrossing.later(player, () -> up(player, level, i));
        } else if (player.isShiftKeyDown() && player.getY() <= foot(level) + 1.5 && dx * dx + dz * dz <= 1.5 * 1.5
                && RisingPlan.hatchOpensFromAbove(Opened.get(level.getServer()).opened)) {
            LayerCrossing.later(player, () -> down(player, level, i - 1));
        }
    }

    /** Sneaking on the tompion's dais: down, once the hatch has opened from below; before that it knocks, locked. */
    private static void atDais(ServerPlayer player, ServerLevel level) {
        BlockPos dais = RisingWay.dais();
        if (!player.isShiftKeyDown() || Math.abs(player.getX() - (dais.getX() + 0.5)) > 1.5
                || Math.abs(player.getZ() - (dais.getZ() + 0.5)) > 1.5 || Math.abs(player.getY() - dais.getY()) > 1.5) {
            return;
        }
        if (RisingPlan.hatchOpensFromAbove(Opened.get(level.getServer()).opened)) {
            LayerCrossing.later(player, () -> down(player, level, RisingPlan.SECTIONS.size() - 1));
        } else if (player.tickCount % 40 == 0) {
            level.playSound(null, dais, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1.0F, 0.6F);
        }
    }

    /** Up from section {@code i}: to the foot of the next section that exists, or out onto the dais. */
    private static void up(ServerPlayer player, ServerLevel from, int i) {
        if (player.isRemoved() || player.level() != from) {
            return;
        }
        MinecraftServer server = from.getServer();
        BoundarySea sea = RingInstaller.sea();
        for (int next = i + 1; next < RisingPlan.SECTIONS.size(); next++) {
            ServerLevel to = level(server, next);
            if (to == null) {
                continue; // a layer whose mod is out: the bore runs on past it
            }
            lay(to, next, sea);
            BlockPos axis = axis(to, next, sea);
            arrive(player, to, new Vec3(axis.getX() + 0.5, foot(to) + 1, axis.getZ() + 0.5));
            return;
        }
        BlockPos dais = RisingWay.dais();
        arrive(player, server.overworld(), new Vec3(dais.getX() + 0.5, dais.getY(), dais.getZ() + 0.5));
        Opened opened = Opened.get(server);
        if (!opened.opened) {
            opened.opened = true;
            opened.setDirty();
            RisingWay.openedFromAbove();
        }
    }

    /** Down to the landing of section {@code i}, or of the next one below that exists; nothing under the breech. */
    private static void down(ServerPlayer player, ServerLevel from, int i) {
        if (player.isRemoved() || player.level() != from) {
            return;
        }
        BoundarySea sea = RingInstaller.sea();
        for (int next = i; next >= 0; next--) {
            ServerLevel to = level(from.getServer(), next);
            if (to == null) {
                continue;
            }
            lay(to, next, sea);
            BlockPos axis = axis(to, next, sea);
            arrive(player, to, new Vec3(axis.getX() + 0.5, top(to) - RisingPlan.LANDING_UNDER + 0.5, axis.getZ() - 1.5));
            return;
        }
    }

    private static void arrive(ServerPlayer player, ServerLevel to, Vec3 at) {
        player.stopRiding();
        LayerCrossing.send(player, new LayerCrossing.Arrival(to, at, player.getYRot()));
    }

    @Nullable
    private static ServerLevel level(MinecraftServer server, int i) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.parse(RisingPlan.SECTIONS.get(i).dimension())));
    }

    /** The block on the axis of section {@code i} at its floor. */
    static BlockPos axis(ServerLevel level, int i, BoundarySea sea) {
        return new BlockPos(0, foot(level), RisingPlan.mouthZ(sea.pole(), RisingPlan.SECTIONS.get(i)));
    }

    /** The bore's floor: just over the layer's floor band. */
    static int foot(ServerLevel level) {
        return level.getMinBuildHeight() + GlobeLayers.BAND + 1;
    }

    /** The bore's cap: just under the layer's roof band. */
    static int top(ServerLevel level) {
        return GlobeLayers.roofTop(level) - GlobeLayers.BAND - 2;
    }

    /** Lays section {@code i} once: the plate on its axis marks it, so nothing a player built in it is laid over. */
    static void lay(ServerLevel level, int i, BoundarySea sea) {
        Opened data = Opened.get(level.getServer());
        String id = RisingPlan.SECTIONS.get(i).dimension();
        BlockPos axis = axis(level, i, sea);
        if (data.laid.contains(id) || level.getBlockState(axis).is(PLATE.getBlock())) {
            return;
        }
        int foot = foot(level), top = top(level), reach = RisingPlan.BORE + RisingPlan.WALL;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                boolean bore = RisingPlan.inBore(dx, dz);
                if (!bore && !RisingPlan.inWall(dx, dz)) {
                    continue;
                }
                for (int y = foot; y <= top; y++) {
                    p.set(axis.getX() + dx, y, axis.getZ() + dz);
                    BlockState s;
                    if (!bore) {
                        s = (y - foot) % RisingPlan.BAND_EVERY == RisingPlan.BAND_EVERY - 1 ? BAND : WALL;
                    } else if (y == foot) {
                        s = dx == 0 && dz == 0 ? PLATE : FLOOR;
                    } else if (y == top) {
                        s = WALL;
                    } else if (y == top - RisingPlan.LANDING_UNDER && dz < 0) {
                        s = LANDING; // the landing for someone coming down, on the north half, clear of the ladder
                    } else {
                        s = AIR;
                    }
                    level.setBlock(p, s, Block.UPDATE_CLIENTS);
                }
            }
        }
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
        BlockState lantern = Blocks.SOUL_LANTERN.defaultBlockState();
        for (int y = foot + 1; y < top; y++) {
            level.setBlock(p.set(axis.getX(), y, axis.getZ() + RisingPlan.BORE), ladder, Block.UPDATE_CLIENTS);
            if ((y - foot) % RisingPlan.LANTERN_EVERY == 2 && y < top - RisingPlan.LANDING_UNDER - 1) {
                // A lantern on a tile bracket set into the north wall.
                level.setBlock(p.set(axis.getX(), y - 1, axis.getZ() - RisingPlan.BORE), WALL, Block.UPDATE_CLIENTS);
                level.setBlock(p.set(axis.getX(), y, axis.getZ() - RisingPlan.BORE), lantern, Block.UPDATE_CLIENTS);
            }
        }
        data.laid.add(id);
        data.setDirty();
    }

    /** Whether the hatch has opened from below, and which sections are laid; saved with the overworld. */
    static final class Opened extends SavedData {
        static final String NAME = "exile_wilderness_rising";
        boolean opened;
        final Set<String> laid = new HashSet<>();

        static Opened get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(
                    new SavedData.Factory<>(Opened::new, Opened::load, null), NAME);
        }

        static Opened load(CompoundTag tag, HolderLookup.Provider registries) {
            Opened o = new Opened();
            o.opened = tag.getBoolean("opened");
            for (Tag t : tag.getList("laid", Tag.TAG_STRING)) {
                o.laid.add(t.getAsString());
            }
            return o;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putBoolean("opened", opened);
            ListTag list = new ListTag();
            laid.forEach(id -> list.add(StringTag.valueOf(id)));
            tag.put("laid", list);
            return tag;
        }
    }
}
