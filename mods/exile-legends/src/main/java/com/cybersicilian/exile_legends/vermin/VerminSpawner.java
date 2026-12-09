package com.cybersicilian.exile_legends.vermin;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.StockpileAccess;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The slow check (every 30 seconds per player, a 21-block box around them): open food stores, food in stockpiles,
 * garbage and food on the ground draw rats; thinned herds draw wolves to farms. Nothing here runs per tick or per
 * block outside that box.
 */
public final class VerminSpawner {
    public static final TagKey<Block> GARBAGE = TagKey.create(Registries.BLOCK, id("garbage"));
    public static final TagKey<Block> VERMIN_PROOF = TagKey.create(Registries.BLOCK, id("vermin_proof"));
    public static final TagKey<EntityType<?>> HERD_ANIMALS = TagKey.create(Registries.ENTITY_TYPE, id("herd_animals"));

    private VerminSpawner() {}

    /** What the box around a player holds. */
    private static final class Scan {
        int storeFood, garbage, groundFood, traps, farmland;
        /** Food in every container of the box, sealed ones too: what the stockpile count already holds of them. */
        long inContainers;
        BlockPos target;
        int targetWeight;
    }

    static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        if ((player.tickCount + (player.getUUID().hashCode() & 0x1FF)) % VerminRules.CHECK_TICKS != 0) return;
        ServerLevel level = player.serverLevel();
        BlockPos at = player.blockPosition();
        Scan scan = scan(level, at);
        boolean night = level.isNight();
        AABB near = new AABB(at).inflate(24);
        int rats = level.getEntitiesOfClass(RatEntity.class, near).size();
        int cats = level.getEntitiesOfClass(Cat.class, near).size();
        double chance = VerminRules.spawnChance(VerminRules.attraction(scan.storeFood, scan.garbage, scan.groundFood),
                rats, scan.traps, cats, night);
        RandomSource random = player.getRandom();
        if (scan.target != null && chance > 0 && random.nextDouble() < chance) spawnRat(level, scan.target, at, random);
        wolves(level, player, scan, night);
    }

    private static Scan scan(ServerLevel level, BlockPos at) {
        Scan s = new Scan();
        int r = VerminRules.RADIUS, rv = r / 2;
        AABB box = new AABB(at).inflate(r, rv, r);
        // Stores: block entities of the loaded chunks in the box, no block walk needed.
        for (int cx = (at.getX() - r) >> 4; cx <= (at.getX() + r) >> 4; cx++) {
            for (int cz = (at.getZ() - r) >> 4; cz <= (at.getZ() + r) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    if (!box.contains(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5) || !(be instanceof Container c)) continue;
                    int food = 0;
                    for (int i = 0; i < c.getContainerSize(); i++) {
                        ItemStack st = c.getItem(i);
                        if (VerminFood.isFood(st)) food += st.getCount();
                    }
                    s.inContainers += food;
                    if (be.getBlockState().is(VERMIN_PROOF) || food < VerminRules.STORE_MIN) continue;
                    s.storeFood += food;
                    if (food > s.targetWeight) {
                        s.targetWeight = food;
                        s.target = p;
                    }
                }
            }
        }
        piles(level, at, r, rv, s);
        // Garbage heaps, traps and farmland: a walk of the small box (about 5,000 block reads every 30 s).
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockPos firstGarbage = null;
        for (int y = at.getY() - rv; y <= at.getY() + rv; y++) {
            for (int x = at.getX() - r; x <= at.getX() + r; x++) {
                for (int z = at.getZ() - r; z <= at.getZ() + r; z++) {
                    BlockState st = level.getBlockState(m.set(x, y, z));
                    if (st.isAir()) continue;
                    if (st.is(GARBAGE)) {
                        s.garbage++;
                        if (firstGarbage == null) firstGarbage = m.immutable();
                    } else if (st.is(VerminInit.RAT_TRAP.get())) {
                        if (!st.getValue(RatTrapBlock.SPRUNG)) s.traps++;
                    } else if (st.is(Blocks.FARMLAND)) {
                        s.farmland++;
                    }
                }
            }
        }
        List<ItemEntity> ground = level.getEntitiesOfClass(ItemEntity.class, box, e -> VerminFood.isFood(e.getItem()));
        for (ItemEntity e : ground) s.groundFood += e.getItem().getCount();
        if (s.target == null && firstGarbage != null) s.target = firstGarbage;
        if (s.target == null && !ground.isEmpty()) s.target = ground.get(0).blockPosition();
        return s;
    }

    /**
     * Food standing in stockpiles (Core's {@link StockpileAccess}: a pile of turnips, a stack of hay) draws rats as an
     * open crate does. The stockpile count takes in the box's item containers too, which the walk above already counted,
     * so only what lies beyond them adds; its spot is the rat's store when it outweighs the fullest crate.
     */
    private static void piles(ServerLevel level, BlockPos at, int r, int rv, Scan s) {
        StockpileAccess piles = ExileServices.stockpiles();
        BlockPos min = at.offset(-r, -rv, -r), max = at.offset(r, rv, r);
        long food = 0;
        for (Map.Entry<ResourceLocation, Long> e : piles.contents(level, min, max).entrySet()) {
            if (VerminFood.isFood(new ItemStack(BuiltInRegistries.ITEM.get(e.getKey())))) food += e.getValue();
        }
        int piled = (int) Math.min(Integer.MAX_VALUE, Math.max(0, food - s.inContainers));
        if (piled < VerminRules.STORE_MIN) return;
        s.storeFood += piled;
        if (piled <= s.targetWeight) return;
        piles.locate(level, min, max, VerminFood::isFood)
                .filter(p -> !(level.getBlockEntity(p) instanceof Container))   // a pile, not a crate the walk weighed
                .ifPresent(p -> {
                    s.target = p;
                    s.targetWeight = piled;
                });
    }

    private static void spawnRat(ServerLevel level, BlockPos store, BlockPos player, RandomSource random) {
        BlockPos spot = standable(level, store, 6, random);
        if (spot == null || spot.distSqr(player) < 9) return;
        // a room smoked with the brimstone fumigant keeps rats out for a day (Core alchemy, #2190)
        if (com.cybersicilian.exile_core.alchemy.SplashMarks.in(level, com.cybersicilian.exile_core.alchemy.SplashMarks.Kind.FUMIGATED, store)) return;
        RatEntity rat = VerminInit.RAT.get().spawn(level, spot, MobSpawnType.EVENT);
        if (rat != null) rat.setStore(store);
    }

    /** A floor spot near {@code around}: air with a sturdy block under it. */
    static BlockPos standable(ServerLevel level, BlockPos around, int spread, RandomSource random) {
        for (int tries = 0; tries < 10; tries++) {
            int x = around.getX() + random.nextInt(spread * 2 + 1) - spread;
            int z = around.getZ() + random.nextInt(spread * 2 + 1) - spread;
            for (int dy = 3; dy >= -3; dy--) {
                BlockPos p = new BlockPos(x, around.getY() + dy, z);
                BlockPos below = p.below();
                if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()
                        && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                    return p;
                }
            }
        }
        return null;
    }

    // --- wolves follow the herds --------------------------------------------------------------------------------

    static void livingDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !dead.getType().is(HERD_ANIMALS)) return;
        if (!(event.getSource().getEntity() instanceof Player killer)) return;
        long day = ChronicleData.day(level.getServer());
        VerminData data = VerminData.get(level.getServer());
        if (data.herd(level.dimension().location().toString(), dead.getBlockX(), dead.getBlockZ()).addKill(day)) {
            ChronicleData.record(level, "herds_thinned", dead.blockPosition(),
                    Map.of("who", Characters.name(killer)), List.of(killer.getUUID()), false);
        }
    }

    private static long prunedDay = Long.MIN_VALUE;

    private static void wolves(ServerLevel level, ServerPlayer player, Scan scan, boolean night) {
        VerminData data = VerminData.get(level.getServer());
        long today = ChronicleData.day(level.getServer());
        if (today != prunedDay) {
            prunedDay = today;
            data.prune(today);
        }
        VerminRules.Herd herd = data.peek(level.dimension().location().toString(), player.getBlockX(), player.getBlockZ());
        if (herd == null) return;
        if (!herd.hungry(today)) return;
        AABB wide = new AABB(player.blockPosition()).inflate(32);
        boolean nearFarm = scan.farmland >= 6
                || level.getEntitiesOfClass(Animal.class, wide, a -> a.getType().is(HERD_ANIMALS)).size() >= 3;
        int wolves = level.getEntitiesOfClass(Wolf.class, wide).size();
        double chance = VerminRules.wolfChance(true, nearFarm, wolves, night);
        RandomSource random = player.getRandom();
        if (chance <= 0 || random.nextDouble() >= chance) return;
        double angle = random.nextDouble() * Math.PI * 2;
        int dist = 20 + random.nextInt(9);
        BlockPos edge = player.blockPosition().offset((int) (Math.cos(angle) * dist), 0, (int) (Math.sin(angle) * dist));
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, edge);
        if (!level.isLoaded(ground)) return;
        for (int i = 0; i < 2; i++) EntityType.WOLF.spawn(level, ground.offset(i, 0, 0), MobSpawnType.EVENT);
        ExileLegends.LOG.debug("Wolves came down to the farms near {}", player.getGameProfile().getName());
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, path);
    }
}
