package com.cybersicilian.exile.compat.minetorio;

import com.cybersicilian.exile_core.automata.WorkOrders.Channel;
import com.projectreddog.minetorio.biter.StructureDamage;
import com.projectreddog.minetorio.blueprint.DeconstructionData;
import com.projectreddog.minetorio.blueprint.GhostBlockEntity;
import com.projectreddog.minetorio.logistics.LogisticNetworks;
import com.projectreddog.minetorio.logistics.LogisticRobotEntity;
import com.projectreddog.minetorio.logistics.RoboportBlockEntity;
import com.projectreddog.minetorio.rail.RailData;
import com.projectreddog.minetorio.registry.ModItems;
import com.projectreddog.minetorio.train.TrainEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

/** A bounded window onto existing demand. No promises, request edits or new chunk loads. */
public final class FleetSurvey {
    private static final int REACH = 12, LIMIT = 64;
    private final List<Map<String, Object>> rows = new ArrayList<>();
    private final ServerLevel level;
    private final BlockPos center;
    private final Predicate<BlockPos> visible;
    private boolean more;

    private FleetSurvey(ServerLevel level, BlockPos center, Predicate<BlockPos> visible) {
        this.level = level;
        this.center = center;
        this.visible = visible;
    }

    public static Map<String, Object> scan(RoboportBlockEntity port, Channel channel,
                                           Predicate<BlockPos> allowed, BlockPos center) {
        var level = (ServerLevel) port.getLevel();
        boolean logistics = channel == Channel.LOGISTICS;
        var area = logistics ? LogisticNetworks.logistics(port) : LogisticNetworks.construction(port);
        var survey = new FleetSurvey(level, center, pos -> center.distSqr(pos) <= REACH * REACH
                && LogisticNetworks.within(area, pos) && allowed.test(pos));
        if (logistics) survey.depots(port);
        else survey.construction();
        int flying = level.getEntitiesOfClass(LogisticRobotEntity.class, new AABB(port.getBlockPos()).inflate(96),
                bot -> bot.isAlive() && !bot.personal() && port.getBlockPos().equals(bot.port())
                        && bot.isLogistic() == logistics).size();
        return Map.of("jobs", survey.rows, "truncated", survey.more, "flying", flying, "charging", port.charging());
    }

    private void add(String kind, BlockPos pos, Item item, int count, int incoming) {
        if (rows.size() >= LIMIT) { more = true; return; }
        var row = new HashMap<String, Object>();
        row.put("job", kind);
        row.put("x", pos.getX());
        row.put("y", pos.getY());
        row.put("z", pos.getZ());
        if (item != null) row.put("item", BuiltInRegistries.ITEM.getKey(item).toString());
        row.put("count", count);
        row.put("incoming", incoming);
        rows.add(row);
    }

    private void depots(RoboportBlockEntity port) {
        for (var chest : LogisticNetworks.chests(level, port)) {
            BlockPos at = chest.getBlockPos();
            if (more) return;
            if (chest.isRemoved() || !visible.test(at)) continue;
            if (chest.role().requests()) {
                for (int i = 0; i < chest.requestsUsed() && !more; i++) {
                    var stack = chest.request(i);
                    if (!stack.isEmpty()) add("deliver", at, stack.getItem(),
                            Math.max(0, chest.requestCount(i) - chest.count(stack) - chest.expected(i)), chest.expected(i));
                }
            }
            var stock = chest.menuItems();
            for (int i = 0; i < stock.getSlots() && !more; i++) {
                var stack = stock.getStackInSlot(i);
                if (!stack.isEmpty()) add(chest.role().name().toLowerCase(Locale.ROOT), at, stack.getItem(), stack.getCount(), 0);
            }
        }
    }

    private void construction() {
        long now = level.getGameTime();
        int x = center.getX(), z = center.getZ();
        var marks = DeconstructionData.get(level);
        for (long key : marks.marks().near(x - REACH, z - REACH, x + REACH, z + REACH)) {
            BlockPos at = BlockPos.of(key);
            if (more) return;
            if (!visible.test(at) || !marks.wantsRobot(at, now)) continue;
            Item better = marks.upgradeItem(level, at);
            add(better == null ? "dismantle" : "upgrade", at, better, better == null ? 1 : marks.upgradeCount(level, at), 0);
        }
        for (long key : marks.moduleMarks()) {
            BlockPos at = BlockPos.of(key);
            if (more) return;
            if (!visible.test(at) || marks.isMarked(at) || !marks.wantsRobot(at, now)) continue;
            var swap = marks.moduleSwap(level, at);
            if (swap != null) add("module", at, swap[1], 1, 0);
        }
        for (var pos : StructureDamage.wantingRepair(level))
            if (visible.test(pos)) add("repair", pos, ModItems.REPAIR_PACK.get(), 1, 0);
        for (var train : level.getEntitiesOfClass(TrainEntity.class, new AABB(center).inflate(REACH + 56))) {
            for (var car : train.cars()) {
                BlockPos pos = BlockPos.containing(car.pos);
                if (car.health < TrainEntity.maxHealth(car.type) && car.repairPromised <= now && visible.test(pos))
                    add("repair", pos, ModItems.REPAIR_PACK.get(), 1, 0);
            }
        }
        var rails = RailData.get(level);
        for (int cx = (x - REACH) >> 4; cx <= (x + REACH) >> 4; cx++) {
            for (int cz = (z - REACH) >> 4; cz <= (z + REACH) >> 4; cz++) {
                if (more) return;
                if (!level.hasChunk(cx, cz)) continue;
                for (var be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be instanceof GhostBlockEntity g && g.wantsRobot(now) && visible.test(g.getBlockPos()))
                        add("build", g.getBlockPos(), g.item(), 1, 0);
                }
                for (var piece : rails.ghostsInChunk(ChunkPos.asLong(cx, cz))) {
                    BlockPos pos = BlockPos.containing(piece.at(piece.length() / 2));
                    if ((pos.getX() >> 4) == cx && (pos.getZ() >> 4) == cz && visible.test(pos)
                            && rails.wantsRobot(piece, now) && rails.canPlace(level, piece))
                        add("build", pos, ModItems.RAIL.get(), piece.cost(), 0);
                }
            }
        }
    }
}
