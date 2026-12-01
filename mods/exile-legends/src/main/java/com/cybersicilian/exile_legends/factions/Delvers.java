package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.FactionStanding;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownStock;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The kobold delver (#1283, docs/mob-uses-and-factions.md § 4): an envoy whose faction file gives it the work
 * {@link Faction.Envoy#DELVE} digs instead of keeping a shop. Once a day, while its body is loaded and the town isn't
 * hostile with its faction, it digs up to {@link #HARVESTS} blocks of real ore ({@code #c:ores}) from the town's ground,
 * nearest the centre first, and puts what they drop into the town's storage ({@link TownStock}). Each dug block becomes
 * its host rock, so a delver wears the town's ground down as a player would. Resource Nodes was cut (Ian, 2026-11-30:
 * no ore-node system); the delver read its nodes until then. Using the delver tells what it digs and how far off.
 */
public final class Delvers {
    /** Ore blocks a delver digs a day: a day's digging by hand, as a townsperson's job (iron: 4-8 raw ore). */
    public static final int HARVESTS = 4;
    /** The town's ground: ore within this many blocks of its centre. */
    public static final int REACH = TownGround.RADIUS;
    /** Columns are read every {@code STEP} blocks, nearest the centre first. */
    static final int STEP = 4;
    /** Persistent-data key on a delver's body: the last day it dug. */
    static final String DUG = "exile_legends.delver_dug";
    private static final int CHECK_TICKS = 200;
    private static final TagKey<Block> ORES = BlockTags.create(ResourceLocation.parse("c:ores"));
    private static final TagKey<Block> IN_DEEPSLATE = BlockTags.create(ResourceLocation.parse("c:ores_in_ground/deepslate"));
    private static final TagKey<Block> IN_NETHERRACK = BlockTags.create(ResourceLocation.parse("c:ores_in_ground/netherrack"));

    private Delvers() {
    }

    static void register(IEventBus game) {
        game.addListener(Delvers::onTick);
        game.addListener(Delvers::onInteract);   // after a faction's gift (FactionHooks, also NORMAL, registered first)
    }

    /** An ore block the delver can dig: where, and the ore's own item (for what it says). */
    public record Vein(BlockPos pos, ResourceLocation item) {
    }

    /** Up to {@code max} ore blocks in loaded ground within {@link #REACH} of the town's centre, nearest columns first. */
    public static List<Vein> veins(ServerLevel level, SettlementData.Town town, int max) {
        BlockPos c = town.center;
        List<int[]> columns = new ArrayList<>();
        for (int dx = -REACH; dx <= REACH; dx += STEP) {
            for (int dz = -REACH; dz <= REACH; dz += STEP) {
                if (dx * dx + dz * dz <= REACH * REACH) columns.add(new int[] {dx, dz});
            }
        }
        columns.sort(Comparator.comparingInt(d -> d[0] * d[0] + d[1] * d[1]));
        List<Vein> out = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int[] d : columns) {
            int x = c.getX() + d[0], z = c.getZ() + d[1];
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            LevelChunk chunk = level.getChunk(x >> 4, z >> 4);
            int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
            for (int y = level.getMinBuildHeight(); y <= top && out.size() < max; y++) {
                LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(ORES))) {
                    y = ((y >> 4) << 4) + 15;   // skip the section: no ore in its palette
                    continue;
                }
                BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
                if (state.is(ORES)) out.add(new Vein(at.set(x, y, z).immutable(), BuiltInRegistries.ITEM.getKey(state.getBlock().asItem())));
            }
            if (out.size() >= max) break;
        }
        return out;
    }

    /** The rock an ore block leaves behind when dug. */
    static BlockState hostRock(BlockState ore) {
        if (ore.is(IN_DEEPSLATE)) return Blocks.DEEPSLATE.defaultBlockState();
        if (ore.is(IN_NETHERRACK)) return Blocks.NETHERRACK.defaultBlockState();
        return Blocks.STONE.defaultBlockState();
    }

    /**
     * One day's digging: digs the town's nearest ore into its storage, leaving host rock. Returns the items stored
     * (0 when it already dug today, the ground has no ore, or the stores are full). Stops at the first block whose
     * drops don't fit, which stays in the ground.
     */
    public static int dig(ServerLevel level, SettlementData.Town town, Mob delver, long day) {
        if (delver.getPersistentData().getLong(DUG) >= day) return 0;
        delver.getPersistentData().putLong(DUG, day);
        List<Vein> veins = veins(level, town, HARVESTS);
        int stored = 0;
        for (Vein v : veins) {
            BlockState ore = level.getBlockState(v.pos());
            List<ItemStack> drops = Block.getDrops(ore, level, v.pos(), level.getBlockEntity(v.pos()));
            boolean fits = drops.stream().allMatch(st -> TownStock.put(level, town, st.copy(), true).isEmpty());
            if (!fits) {
                if (stored == 0) Cue.say(delver, Component.translatable("exile_legends.delver.stores_full"));
                break;
            }
            for (ItemStack st : drops) {
                stored += st.getCount();
                TownStock.put(level, town, st, false);
            }
            level.setBlock(v.pos(), hostRock(ore), Block.UPDATE_ALL);
        }
        if (stored > 0) {
            BlockPos first = veins.get(0).pos();
            delver.getNavigation().moveTo(first.getX() + 0.5, first.getY() + 1, first.getZ() + 0.5, 1.0);
            Cue.done(level, first);
        }
        return stored;
    }

    /** Every ten seconds, each town's loaded delvers dig if they haven't today. */
    static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) return;
        long day = ChronicleData.day(server);
        for (SettlementData.Town town : SettlementData.get(server).towns()) {
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION,
                    ResourceLocation.parse(town.dimension == null ? "minecraft:overworld" : town.dimension)));
            if (level == null) continue;
            for (Townsperson p : town.settlement.people) {
                Optional<Faction> f = delversFaction(p.specialist);
                if (f.isPresent() && level.getEntity(p.id) instanceof Mob body && body.isAlive()
                        && FactionStandings.get(server).tier(town.settlement.id, f.get()) != FactionStanding.Tier.HOSTILE) {
                    dig(level, town, body, day);
                }
            }
        }
    }

    /** Using a delver: it says which ore it digs and how far off, or that the town has none near. */
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Mob body) || event.getHand() != InteractionHand.MAIN_HAND
                || !(body.level() instanceof ServerLevel level)
                || !"resident".equals(body.getPersistentData().getString(FactionHooks.ROLE))) return;
        Optional<Townsperson> person = Optional.empty();
        SettlementData.Town home = null;
        for (SettlementData.Town t : SettlementData.get(level.getServer()).towns()) {
            person = t.settlement.person(body.getUUID());
            if (person.isPresent()) {
                home = t;
                break;
            }
        }
        if (home == null || delversFaction(person.get().specialist).isEmpty()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Optional<Vein> vein = veins(level, home, 1).stream().findFirst();
        Cue.say(body, vein.map(v -> Component.translatable("exile_legends.delver.digs",
                        new ItemStack(BuiltInRegistries.ITEM.get(v.item())).getHoverName(),
                        (int) Math.sqrt(v.pos().distSqr(body.blockPosition()))))
                .orElse(Component.translatable("exile_legends.delver.no_node", home.settlement.name)));
    }

    /** The faction of a specialist who is a delving envoy. */
    private static Optional<Faction> delversFaction(String specialist) {
        return Factions.INSTANCE.ofResident(specialist)
                .filter(f -> f.envoy().map(Faction.Envoy::delves).orElse(false)
                        && f.envoy().get().resident().equals(specialist));
    }
}
