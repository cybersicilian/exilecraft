package com.cybersicilian.exile_core.power.beam;

import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.laser.DirectBeams;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Beam processing (design-calls-power-tiers call 3, #1345): an item a laser beam crosses is cut, engraved or blasted
 * ({@link BeamRecipes#result}). It may lie in the world, or sit on a block the beam passes through (Create's depot and
 * belt, {@code compat/BeamDepots}, in {@code #oritech:laser_passthrough}). The beam spends its FE on the first item in
 * its path that it can work, one item at a time, {@link LaserPower#BEAM_WORK_FE} each, so one stock laser does one about
 * every 2 s; the beam goes on to its target meanwhile, and the target gets the FE again once nothing in the path is
 * worked. No washing and no haunting: those stay the fan's.
 *
 * <p>The Oritech fork's {@code rearth.oritech.api.laser.BeamWork} calls {@link #work} every tick a laser fires at
 * blocks. Core has no compile dependency on the fork, so it registers through a {@link Proxy} of the fork's worker.
 * Work in progress is kept against the item (its entity, or Create's transported stack) and is not saved: a reload
 * loses at most one item's 2 s.
 */
public final class BeamWork {
    private static final String API = "rearth.oritech.api.laser.BeamWork", WORKER = API + "$Worker";
    /** The most cells one beam is searched through: eight mirror hops of a long laser and some to spare. */
    private static final int MAX_CELLS = 4096;

    /** A block that holds items a beam can reach: works one of them with {@code fe}, and says the FE it took (0: none). */
    @FunctionalInterface
    public interface Holder {
        long work(Level level, BlockPos at, long fe);
    }

    private static final List<Holder> HOLDERS = new CopyOnWriteArrayList<>();
    /** FE spent so far on the one item each key holds; weak, so items that leave or die drop out. */
    private static final Map<Object, Long> SPENT = new WeakHashMap<>();

    private BeamWork() {}

    public static void init(IEventBus modBus) {
        BeamRecipes.init(modBus);
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(BeamWork::hookOritech));
    }

    /** Adds a kind of block whose items a beam works (Create's depot and belt). */
    public static void holder(Holder holder) {
        HOLDERS.add(holder);
    }

    /**
     * Works the first item in the beam's {@code path} (its points in order) that a beam can work, with {@code fe};
     * returns the FE taken: {@code fe} when something was worked, 0 when nothing in the path was.
     */
    public static long work(Level level, List<Vec3> path, long fe) {
        if (level.isClientSide() || fe <= 0 || path.size() < 2) return 0;
        Map<BlockPos, List<ItemEntity>> lying = lying(level, path);
        for (BlockPos cell : cells(path)) {
            if (!level.isLoaded(cell)) continue;
            for (ItemEntity item : lying.getOrDefault(cell, List.of())) if (work(level, item, fe)) return fe;
            if (level.getBlockEntity(cell) == null) continue;
            for (Holder holder : HOLDERS) {
                long took = holder.work(level, cell, fe);
                if (took > 0) return Math.min(took, fe);
            }
        }
        return 0;
    }

    /**
     * Spends {@code fe} on the item {@code key} holds; true when that finishes one item's work, which starts its count
     * again. Holders call it once they know the item has a result.
     */
    public static boolean spend(Object key, long fe) {
        long spent = SPENT.merge(key, fe, Long::sum);
        if (spent < LaserPower.BEAM_WORK_FE) return false;
        SPENT.remove(key);
        return true;
    }

    /** One item of a stack lying in the world: worked in place; the result drops where it lay. */
    private static boolean work(Level level, ItemEntity entity, long fe) {
        ItemStack stack = entity.getItem();
        ItemStack out = BeamRecipes.result(level, stack);
        if (out.isEmpty()) return false;
        long prior = SPENT.getOrDefault(entity, 0L);
        if (!spend(entity, fe)) return true;
        if (stack.getCount() <= 1) {
            entity.setItem(out);
            return true;
        }
        ItemEntity made = new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(), out, 0, 0, 0);
        made.setDefaultPickUpDelay();
        // NeoForge discards the vanilla drop when it schedules a custom replacement.
        // A plain refusal commits neither the item nor the finishing pulse.
        if (!level.addFreshEntity(made) && !(made.isRemoved() && out.getItem().hasCustomEntity(out))) {
            if (prior > 0) SPENT.put(entity, prior);
            return false;
        }
        entity.setItem(stack.copyWithCount(stack.getCount() - 1));
        return true;
    }

    /** The cells the beam passes through, in order along it (half-block steps, so a diagonal misses no cell). */
    static List<BlockPos> cells(List<Vec3> path) {
        LinkedHashSet<BlockPos> cells = new LinkedHashSet<>();
        for (int i = 1; i < path.size() && cells.size() < MAX_CELLS; i++) {
            Vec3 a = path.get(i - 1), b = path.get(i);
            int steps = Math.max(1, (int) Math.ceil(a.distanceTo(b) * 2));
            for (int s = 0; s <= steps && cells.size() < MAX_CELLS; s++) cells.add(BlockPos.containing(a.lerp(b, s / (double) steps)));
        }
        return new ArrayList<>(cells);
    }

    /** Items lying in the world near the beam, by the cell each lies in. */
    private static Map<BlockPos, List<ItemEntity>> lying(Level level, List<Vec3> path) {
        Map<BlockPos, List<ItemEntity>> by = new HashMap<>();
        for (int i = 1; i < path.size(); i++) {
            AABB box = new AABB(path.get(i - 1), path.get(i)).inflate(0.5);
            for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, box, Entity::isAlive)) {
                List<ItemEntity> at = by.computeIfAbsent(e.blockPosition(), p -> new ArrayList<>());
                if (!at.contains(e)) at.add(e);
            }
        }
        return by;
    }

    private static void hookOritech() {
        if (!ModList.get().isLoaded("oritech")) return;
        // Upstream 1.2.14 has no Worker API. Its verified arm invokes work before block intake.
        if (DirectBeams.stockProcessing()) return;
        try {
            Class<?> worker = Class.forName(WORKER);
            Object proxy = Proxy.newProxyInstance(worker.getClassLoader(), new Class<?>[] {worker}, BeamWork::invoke);
            Class.forName(API).getMethod("register", worker).invoke(null, proxy);
        } catch (ReflectiveOperationException | LinkageError e) {
            ExileCore.LOGGER.warn("Beam processing: Oritech has no beam work hook ({})", e.toString());
        }
    }

    @SuppressWarnings("unchecked")
    private static Object invoke(Object proxy, Method method, Object[] args) {
        return switch (method.getName()) {
            case "work" -> work((Level) args[0], (List<Vec3>) args[1], (Long) args[2]);
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            case "toString" -> "Exile Core beam processing";
            default -> throw new UnsupportedOperationException(method.getName());
        };
    }
}
