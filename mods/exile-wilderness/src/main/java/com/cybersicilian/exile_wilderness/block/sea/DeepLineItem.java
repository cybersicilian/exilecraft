package com.cybersicilian.exile_wilderness.block.sea;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;
import com.cybersicilian.exile_core.fishing.NightLines;
import com.cybersicilian.exile_core.skills.Fishing;
import com.cybersicilian.exile_wilderness.world.sea.Fathom;
import com.cybersicilian.exile_wilderness.world.sea.SeaDeeps;
import com.cybersicilian.exile_wilderness.world.sea.Seam;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Hand-operated sounding line. It holds no catch: the one Tide roll is made only on retrieval. */
public final class DeepLineItem extends Item {
    private static final String STATE = "exile_deep_line";
    private static final int STEP = 64, MAX_LENGTH = 1200, WAIT = 100;
    private static final TicketType<ChunkPos> READY = TicketType.create("exile_wilderness:deep_line",
            Comparator.comparingLong(ChunkPos::toLong), 100);

    public DeepLineItem(Properties properties) { super(properties.stacksTo(1).durability(32)); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_wilderness.deep_line.desc"));
        CompoundTag state = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(STATE);
        if (state.contains("biome")) {
            lines.add(Component.translatable("item.exile_wilderness.deep_line.sounding",
                    state.getInt("start") - state.getInt("y"), state.getInt("y"), Component.translatable(state.getString("biome"))));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack line = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer angler) || !(level instanceof ServerLevel server))
            return InteractionResultHolder.sidedSuccess(line, level.isClientSide);
        CompoundTag root = line.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag state = root.getCompound(STATE);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (state.isEmpty()) {
            if (hit.getType() != HitResult.Type.BLOCK || !level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
                say(angler, "water");
                return InteractionResultHolder.fail(line);
            }
            if (server.dimension() != Level.OVERWORLD && server.dimension() != Fathom.LEVEL) {
                say(angler, "water");
                return InteractionResultHolder.fail(line);
            }
            ItemStack rod = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (!NightLines.isRod(rod)) { say(angler, "rod"); return InteractionResultHolder.fail(line); }
            BlockPos pos = hit.getBlockPos();
            state.putUUID("owner", player.getUUID());
            state.putString("dimension", server.dimension().location().toString());
            state.putInt("x", pos.getX()); state.putInt("z", pos.getZ());
            state.putInt("start", pos.getY()); state.putInt("y", pos.getY());
            state.putLong("since", server.getGameTime());
            save(line, state);
            prepare(server, pos);
            say(angler, "deployed");
            return InteractionResultHolder.consume(line);
        }
        if (player.isShiftKeyDown() && hit.getType() != HitResult.Type.BLOCK) {
            clear(line); say(angler, "cancelled"); return InteractionResultHolder.consume(line);
        }
        BlockPos anchor = new BlockPos(state.getInt("x"), state.getInt("start"), state.getInt("z"));
        if (!state.hasUUID("owner") || !state.getUUID("owner").equals(player.getUUID())
                || !state.getString("dimension").equals(server.dimension().location().toString())
                || player.distanceToSqr(Vec3.atCenterOf(anchor)) > 100) {
            clear(line);
            line.hurtAndBreak(1, server, player, item -> {});
            say(angler, "lost"); return InteractionResultHolder.consume(line);
        }
        prepare(server, anchor);
        if (player.isShiftKeyDown()) {
            lower(server, angler, line, state);
        } else {
            collect(server, angler, hand, line, state);
        }
        return InteractionResultHolder.consume(line);
    }

    private static void prepare(ServerLevel here, BlockPos pos) {
        if (here.dimension() != Level.OVERWORLD || !SeaDeeps.fathomOpen()
                || SeaDeeps.share(pos.getX(), pos.getZ()) <= Seam.OPEN_ENOUGH) return;
        ServerLevel deep = here.getServer().getLevel(Fathom.LEVEL);
        if (deep != null) {
            ChunkPos chunk = new ChunkPos(pos);
            deep.getChunkSource().addRegionTicket(READY, chunk, 2, chunk);
        }
    }

    private static ServerLevel sampleLevel(ServerLevel here, int y) {
        return here.dimension() == Level.OVERWORLD && y < Fathom.CROSS_DOWN
                ? here.getServer().getLevel(Fathom.LEVEL) : here;
    }

    private enum PathStatus { CLEAR, UNLOADED, OBSTRUCTED }

    /** Re-read the whole deployed column: terrain or water may have changed since the last sounding. */
    private static DeepLineTrace.Cell cell(ServerLevel here, int x, int z, int y) {
        if (here.dimension() == Level.OVERWORLD && y < Fathom.CROSS_DOWN
                && (!SeaDeeps.fathomOpen() || SeaDeeps.share(x, z) <= Seam.OPEN_ENOUGH)) return DeepLineTrace.Cell.SOLID;
        ServerLevel level = sampleLevel(here, y);
        if (level == null || level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) return DeepLineTrace.Cell.UNLOADED;
        BlockPos pos = new BlockPos(x, y, z);
        if (!level.getFluidState(pos).is(FluidTags.WATER)) return DeepLineTrace.Cell.SOLID;
        if (y == Fathom.CROSS_DOWN - 1 && here.dimension() == Level.OVERWORLD
                && !here.getFluidState(pos).is(FluidTags.WATER)) return DeepLineTrace.Cell.SOLID;
        return DeepLineTrace.Cell.WATER;
    }

    private static PathStatus path(ServerLevel here, CompoundTag state) {
        int x = state.getInt("x"), z = state.getInt("z"), start = state.getInt("start"), end = state.getInt("y");
        if (end > start || start - end > MAX_LENGTH || end < Fathom.FLOOR + 1) return PathStatus.OBSTRUCTED;
        return switch (DeepLineTrace.scan(start, end, y -> cell(here, x, z, y)).stop()) {
            case WATER -> PathStatus.CLEAR;
            case UNLOADED -> PathStatus.UNLOADED;
            case SOLID -> PathStatus.OBSTRUCTED;
        };
    }

    private static boolean usablePath(ServerLevel here, ServerPlayer player, ItemStack line, CompoundTag state) {
        PathStatus status = path(here, state);
        if (status == PathStatus.CLEAR) return true;
        if (status == PathStatus.UNLOADED) { say(player, "unloaded"); return false; }
        clear(line);
        line.hurtAndBreak(1, here, player, item -> {});
        say(player, "lost");
        return false;
    }

    private static void lower(ServerLevel here, ServerPlayer player, ItemStack line, CompoundTag state) {
        if (!usablePath(here, player, line, state)) return;
        int x = state.getInt("x"), z = state.getInt("z"), start = state.getInt("start"), y = state.getInt("y");
        int limit = Math.max(start - MAX_LENGTH, Fathom.FLOOR + 1);
        int end = Math.max(limit, y - STEP);
        if (end < y) {
            DeepLineTrace.Result result = DeepLineTrace.scan(y - 1, end, next -> cell(here, x, z, next));
            if (result.stop() == DeepLineTrace.Cell.UNLOADED) { say(player, "unloaded"); return; }
            y = result.lastWater();
        }
        state.putInt("y", y);
        state.putLong("since", here.getGameTime());
        ServerLevel sample = sampleLevel(here, y);
        String biome = sample.getBiome(new BlockPos(x, y, z)).unwrapKey()
                .map(key -> "biome." + key.location().getNamespace() + "." + key.location().getPath())
                .orElse("item.exile_wilderness.deep_line.unknown");
        state.putString("biome", biome);
        save(line, state);
        Cue.glance(player, new BlockPos(x, start, z), Cue.Gauge.WATER, (start - y) / (double) MAX_LENGTH);
    }

    private static void collect(ServerLevel here, ServerPlayer player, InteractionHand hand, ItemStack line, CompoundTag state) {
        if (here.getGameTime() - state.getLong("since") < WAIT) { say(player, "wait"); return; }
        if (!usablePath(here, player, line, state)) return;
        int x = state.getInt("x"), y = state.getInt("y"), z = state.getInt("z");
        ServerLevel sample = sampleLevel(here, y);
        if (sample == null || sample.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) { say(player, "unloaded"); return; }
        BlockPos pos = new BlockPos(x, y, z);
        if (!sample.getFluidState(pos).is(FluidTags.WATER)) { clear(line); say(player, "lost"); return; }
        ItemStack rod = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!NightLines.isRod(rod)) { say(player, "rod"); return; }
        // Consume the deployment before rolling, so a second click cannot collect the same line twice.
        clear(line);
        LootParams params = new LootParams.Builder(sample).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.TOOL, rod).withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.FISHING);
        List<ItemStack> catches = NightLines.roll(params);
        if (catches.isEmpty()) { say(player, "empty"); return; }
        rod.hurtAndBreak(1, here, player, item -> {});
        Fishing.recordCatch(player, catches);
        for (ItemStack caught : catches) if (!player.getInventory().add(caught)) player.drop(caught, false);
        say(player, "caught");
    }

    private static void save(ItemStack line, CompoundTag state) {
        CustomData.update(DataComponents.CUSTOM_DATA, line, root -> root.put(STATE, state));
    }
    private static void clear(ItemStack line) {
        CustomData.update(DataComponents.CUSTOM_DATA, line, root -> root.remove(STATE));
    }
    private static void say(ServerPlayer player, String key) {
        switch (key) {
            case "deployed" -> player.playNotifySound(SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.7F, 1F);
            case "caught", "cancelled" -> player.playNotifySound(SoundEvents.FISHING_BOBBER_RETRIEVE,
                    SoundSource.PLAYERS, 0.7F, key.equals("caught") ? 1.3F : 0.7F);
            case "rod" -> Cue.want(player, Cue.hands(player), new ItemStack(Items.FISHING_ROD));
            case "water" -> Cue.want(player, Cue.hands(player), new ItemStack(Items.WATER_BUCKET));
            case "wait", "unloaded" -> Cue.no(player, Why.TIME);
            case "empty" -> Cue.no(player, Why.EMPTY);
            default -> Cue.no(player, Why.PLACE);
        }
    }
}
