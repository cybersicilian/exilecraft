package com.cybersicilian.exile_portals_spike.server;

import com.cybersicilian.exile_portals_spike.ExilePortalsSpike;
import com.cybersicilian.exile_portals_spike.net.SpikePayloads;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.blocks.BlockStateArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The server half: one hard-coded window. {@code /portalspike open} builds a stone platform at overworld (0, 199, 0)
 * with a 3x3 hole, picks a far end at the roof of an open Undergarden cave below (0, 0), force-loads a box of chunks
 * round it and sends them. Block changes in the box go out as deltas each tick ({@link #blockChanged}, from
 * {@code ServerLevel.sendBlockUpdated}). A player whose eyes drop through the hole is moved to the far side, keeping
 * speed and heading, after a {@link SpikePayloads.Cross} that tells the client to skip the loading screen.
 */
public final class SpikeServer {
    static final ResourceKey<Level> UNDERGARDEN = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath("undergarden", "undergarden"));
    static final int PLANE_Y = 200, HALF = 1, CHUNK_RADIUS = 2, BELOW = 48, ABOVE = 16;

    /** The open window, or null. */
    record Window(int id, ServerLevel near, ServerLevel far, Vec3 nearCenter, Vec3 farCenter, SpikePayloads.Open open,
                  LongOpenHashSet sections) {}

    private static Window window;
    private static final Long2IntLinkedOpenHashMap pending = new Long2IntLinkedOpenHashMap();
    private static final Map<UUID, Vec3> lastEye = new HashMap<>();
    private static int nextId = 1;

    @SubscribeEvent
    public void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("portalspike").requires(s -> s.hasPermission(2))
                .then(Commands.literal("open").executes(c -> open(c.getSource().getPlayerOrException())))
                .then(Commands.literal("farset")
                        .then(Commands.argument("dx", IntegerArgumentType.integer())
                                .then(Commands.argument("dy", IntegerArgumentType.integer())
                                        .then(Commands.argument("dz", IntegerArgumentType.integer())
                                                .then(Commands.argument("block", BlockStateArgument.block(e.getBuildContext()))
                                                        .executes(c -> farSet(IntegerArgumentType.getInteger(c, "dx"),
                                                                IntegerArgumentType.getInteger(c, "dy"), IntegerArgumentType.getInteger(c, "dz"),
                                                                BlockStateArgument.getBlock(c, "block").getState())))))))
                .then(Commands.literal("back").executes(c -> back(c.getSource().getPlayerOrException()))));
    }

    private static int open(ServerPlayer player) {
        long t0 = System.nanoTime();
        ServerLevel near = player.server.overworld();
        ServerLevel far = player.server.getLevel(UNDERGARDEN);
        if (far == null) far = player.server.getLevel(Level.NETHER);
        // The near side: a 21x21 stone platform whose top is PLANE_Y, with a 3x3 hole in the middle.
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                boolean hole = Math.abs(x) <= HALF && Math.abs(z) <= HALF;
                near.setBlock(new BlockPos(x, PLANE_Y - 1, z), hole ? Blocks.AIR.defaultBlockState() : Blocks.SMOOTH_STONE.defaultBlockState(), 3);
            }
        }
        BlockPos farEnd = FarEnd.find(far, 0, 0);
        Vec3 nearCenter = new Vec3(0.5, PLANE_Y, 0.5);
        Vec3 farCenter = new Vec3(farEnd.getX() + 0.5, farEnd.getY(), farEnd.getZ() + 0.5);
        int cx = SectionPos.blockToSectionCoord(farEnd.getX()), cz = SectionPos.blockToSectionCoord(farEnd.getZ());
        int minSy = Math.max(far.getMinSection(), SectionPos.blockToSectionCoord(farEnd.getY() - BELOW));
        int maxSy = Math.min(far.getMaxSection() - 1, SectionPos.blockToSectionCoord(farEnd.getY() + ABOVE));
        int n = 2 * CHUNK_RADIUS + 1;
        SpikePayloads.Open open = new SpikePayloads.Open(nextId++, far.dimension(), nearCenter, farCenter, 2 * HALF + 1, 2 * HALF + 1,
                cx - CHUNK_RADIUS, minSy, cz - CHUNK_RADIUS, n, maxSy - minSy + 1, n, far.dimensionType().hasSkyLight(), far.dimensionType().ambientLight());
        LongOpenHashSet sections = new LongOpenHashSet();
        PacketDistributor.sendToPlayer(player, open);
        long bytes = 0;
        for (int x = 0; x < n; x++) {
            for (int z = 0; z < n; z++) {
                far.setChunkForced(open.minSx() + x, open.minSz() + z, true);
                LevelChunk chunk = far.getChunk(open.minSx() + x, open.minSz() + z);
                for (int y = minSy; y <= maxSy; y++) {
                    SpikePayloads.Section s = section(far, chunk, open.id(), open.minSx() + x, y, open.minSz() + z);
                    bytes += s.states().length + s.sky().length + s.block().length;
                    sections.add(SectionPos.asLong(s.x(), s.y(), s.z()));
                    PacketDistributor.sendToPlayer(player, s);
                }
            }
        }
        window = new Window(open.id(), near, far, nearCenter, farCenter, open, sections);
        ExilePortalsSpike.LOG.info("portalspike: window {} to {} far end {}; {} sections, {} KB, built in {} ms",
                open.id(), far.dimension().location(), farEnd, open.sectionCount(), bytes / 1024, (System.nanoTime() - t0) / 1_000_000);
        return 1;
    }

    private static SpikePayloads.Section section(ServerLevel far, LevelChunk chunk, int id, int x, int y, int z) {
        LevelChunkSection sec = chunk.getSection(chunk.getSectionIndexFromSectionY(y));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer(sec.getSerializedSize()));
        sec.write(buf);
        byte[] states = new byte[buf.readableBytes()];
        buf.readBytes(states);
        SectionPos sp = SectionPos.of(x, y, z);
        return new SpikePayloads.Section(id, x, y, z, states, light(far, LightLayer.SKY, sp), light(far, LightLayer.BLOCK, sp));
    }

    private static byte[] light(ServerLevel level, LightLayer layer, SectionPos sp) {
        DataLayer d = level.getLightEngine().getLayerListener(layer).getDataLayerData(sp);
        return d == null ? new byte[0] : d.getData().clone();
    }

    private static int farSet(int dx, int dy, int dz, BlockState state) {
        if (window == null) return 0;
        window.far().setBlock(BlockPos.containing(window.farCenter().add(dx, dy, dz)), state, 3);
        return 1;
    }

    private static int back(ServerPlayer player) {
        player.changeDimension(new DimensionTransition(player.server.overworld(), new Vec3(2.5, PLANE_Y, 0.5), Vec3.ZERO, 90, 50,
                DimensionTransition.DO_NOTHING));
        return 1;
    }

    /** From ServerLevel.sendBlockUpdated: one hash lookup per changed block while a window is open. */
    public static void blockChanged(ServerLevel level, BlockPos pos, BlockState state) {
        Window w = window;
        if (w == null || level != w.far() || !w.sections().contains(SectionPos.asLong(pos))) return;
        pending.put(pos.asLong(), Block.getId(state));
    }

    @SubscribeEvent
    public void tick(ServerTickEvent.Post e) {
        if (window == null || pending.isEmpty()) return;
        SpikePayloads.Delta d = new SpikePayloads.Delta(window.id(), pending.keySet().toLongArray(), pending.values().toIntArray());
        pending.clear();
        for (ServerPlayer p : window.near().players()) PacketDistributor.sendToPlayer(p, d);
    }

    /** Moves a player whose eyes cross the window plane going down, inside the hole. */
    @SubscribeEvent
    public void playerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || window == null) return;
        Window w = window;
        if (p.level() != w.near()) {
            lastEye.remove(p.getUUID());
            return;
        }
        Vec3 eyePos = p.getEyePosition();
        double eye = eyePos.y;
        Vec3 lastPos = lastEye.put(p.getUUID(), eyePos);
        Double last = lastPos == null ? null : lastPos.y;
        Vec3 c = w.nearCenter();
        boolean inside = Math.abs(p.getX() - c.x) < w.open().width() / 2.0 && Math.abs(p.getZ() - c.z) < w.open().depth() / 2.0;
        if (last == null || !inside || last <= c.y || eye > c.y) return;
        Vec3 to = p.position().subtract(c).add(w.farCenter());
        // The server does not simulate a player's motion: take the last tick's eye movement as the speed to keep.
        Vec3 v = eyePos.subtract(lastPos);
        ExilePortalsSpike.LOG.info("portalspike: {} crosses at {} -> {} {} speed {}", p.getName().getString(), p.position(), w.far().dimension().location(), to, v);
        PacketDistributor.sendToPlayer(p, new SpikePayloads.Cross(w.id()));
        p.changeDimension(new DimensionTransition(w.far(), to, v, p.getYRot(), p.getXRot(), DimensionTransition.DO_NOTHING));
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        lastEye.remove(p.getUUID());
    }
}
