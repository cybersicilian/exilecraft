package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.town.Needs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks;
import com.cybersicilian.exile_core.skills.PropertyPerks;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Watch genuine breaks and ordinary replacements. Never write blocks or consume an extra repair item. */
final class TenantRepairs extends SavedData {
    record Loss(UUID town, UUID tenant, UUID builder, BlockPos bed, String kind, long expires) {}
    private record Replacement(ServerPlayer player, UUID by, Loss loss) {}
    private final Map<BlockPos, Loss> lost = new HashMap<>();
    private final Map<BlockPos, Replacement> placed = new HashMap<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, false, BlockEvent.BreakEvent.class, event -> {
            if (event.getLevel() instanceof ServerLevel level) breaking(level, event.getPos(), event.getPlayer());
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ExplosionEvent.Detonate.class, event -> {
            if (event.getLevel() instanceof ServerLevel level) for (BlockPos p : event.getAffectedBlocks())
                breaking(level, p, event.getExplosion().getIndirectSourceEntity());
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.EntityPlaceEvent.class, event -> {
            if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof ServerPlayer p)
                replacing(level, event.getPos(), p);
        });
        NeoForge.EVENT_BUS.addListener(TenantRepairs::after);
    }

    static TenantRepairs get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(TenantRepairs::new, TenantRepairs::load, null),
                "exile_tenant_repairs");
    }

    private static String kind(BlockState s) {
        if (s.is(BlockTags.BEDS)) return "bed";
        if (s.is(BlockTags.DOORS)) return "door";
        return s.getLightEmission() > 0 && s.getFluidState().isEmpty() ? "light" : "";
    }

    /** Both halves of a door or a bed describe the same repair. */
    private static BlockPos anchor(BlockPos at, BlockState s) {
        if (s.hasProperty(BedBlock.PART) && s.getValue(BedBlock.PART) == BedPart.FOOT)
            return at.relative(s.getValue(BedBlock.FACING));
        if (s.hasProperty(DoorBlock.HALF) && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) return at.below();
        return at.immutable();
    }

    static void breaking(ServerLevel level, BlockPos at, Entity cause) {
        if (!LoadedBlockGrid.ready(level, at)) return;
        var state = level.getBlockState(at);
        String kind = kind(state);
        if (kind.isEmpty()) return;
        var point = anchor(at, state);
        var town = SettlementData.get(level.getServer()).townAt(level, point).orElse(null);
        if (town == null) return;
        for (var person : town.settlement.people) {
            var bed = TownRooms.bedOf(level, person);
            if (bed == null || !person.housed || !person.ownsBedroom || !LoadedBlockGrid.ready(level, bed)) continue;
            if (kind.equals("bed") ? !bed.equals(point) : town.placedRooms.stream().noneMatch(r ->
                    person.id.equals(r.owner()) && new net.minecraft.world.phys.AABB(r.min().getCenter(), r.max().getCenter()).inflate(2).contains(point.getCenter()))) continue;
            var by = com.cybersicilian.exile_core.house.BedBuilders.builder(level, bed).orElse(null);
            if (by == null || cause instanceof ServerPlayer p && by.equals(Characters.id(p))
                    || person.post != null || person.isChild(town.settlement.day)) continue;
            if (!belongs(level, bed, point, kind)) continue;
            var data = get(level);
            data.lost.values().removeIf(r -> r.expires() <= level.getGameTime());
            if (data.lost.size() >= 2048 && !data.lost.containsKey(point)) return;
            data.lost.put(point, new Loss(town.settlement.id, person.id, by, bed, kind, level.getGameTime() + 7 * 24_000));
            data.setDirty();
            return;
        }
    }

    private static boolean belongs(ServerLevel level, BlockPos bed, BlockPos at, String kind) {
        var house = PropertyPerks.scan(level, bed);
        int i = Tenancies.roomOf(house, bed);
        if (i < 0) return false;
        var room = house.rooms().get(i);
        return HomeScore.bedroomProblems(room).isEmpty() && switch (kind) {
            case "bed" -> bed.equals(at);
            case "door" -> room.doors().contains(Tenancies.pos(at)) || room.doors().contains(Tenancies.pos(at.above()));
            case "light" -> room.interior().contains(Tenancies.pos(at));
            default -> false;
        };
    }

    static void replacing(ServerLevel level, BlockPos at, ServerPlayer p) {
        var state = level.getBlockState(at);
        if (kind(state).isEmpty()) return;
        var where = anchor(at, state);
        var data = get(level);
        var loss = data.lost.get(where);
        if (loss != null) data.placed.put(where, new Replacement(p, Characters.id(p), loss));
    }

    /** Let vanilla finish placement, consume the item, and register the new bed's POI first. */
    private static void after(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var data = get(level);
        if (data.placed.isEmpty()) return;
        data.placed.forEach((at, r) -> {
            if (!LoadedBlockGrid.ready(level, at) || !kind(level.getBlockState(at)).equals(r.loss().kind())
                    || !data.lost.remove(at, r.loss())) return;
            data.setDirty();
            if (r.player().serverLevel() == level && NicheActs.real(r.player()) && r.by().equals(Characters.id(r.player()))
                    && !r.player().isCreative() && !r.player().isSpectator() && ExileSkills.has(r.player(), OddJobsWaveNinePerks.FIX_IT))
                restore(level, at, r.loss(), r.player());
        });
        data.placed.clear();
    }

    static boolean restore(ServerLevel level, BlockPos at, Loss loss, ServerPlayer p) {
        var bed = loss.bed();
        if (loss.expires() <= level.getGameTime() || !loss.builder().equals(Characters.id(p))
                || !Tenancies.built(level, loss.builder(), bed) || !kind(level.getBlockState(at)).equals(loss.kind())
                || !belongs(level, bed, at, loss.kind())) return false;
        var data = SettlementData.get(level.getServer());
        var town = data.town(loss.town()).orElse(null);
        if (town == null || !town.contains(level, bed)) return false;
        var person = town.settlement.person(loss.tenant()).orElse(null);
        if (person == null || person.post != null || person.isChild(town.settlement.day) || town.settlement.people.stream().anyMatch(other -> other != person
                && bed.equals(TownRooms.bedOf(level, other)))) return false;
        var current = TownRooms.bedOf(level, person);
        if (current != null && !bed.equals(current)) return false;
        if (loss.kind().equals("bed")) {
            if (TownRooms.othersRoom(town, bed, person.id)) return false;
            if (!(level.getEntity(person.id) instanceof TownspersonEntity body) || body.keepsPost()
                    || !RoomOffers.reserve(level, bed)) return false;
            body.setBed(bed);
            person.housed = person.ownsBedroom = true;
            Law.roomsChanged(town.settlement.id);
        } else if (current == null) return false;
        person.needs.home = Needs.clamp(person.needs.home + 15);
        data.setDirty();
        Tenancies.say(p, "mended");
        ExileXp.awardFirst(p, Skill.named("property"), 4, "fix_it:" + at.asLong());
        return true;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag rows = new ListTag();
        lost.forEach((pos, loss) -> {
            CompoundTag row = new CompoundTag();
            row.putLong("at", pos.asLong());
            row.putLong("bed", loss.bed().asLong());
            row.putUUID("town", loss.town());
            row.putUUID("who", loss.tenant());
            row.putUUID("by", loss.builder());
            row.putString("kind", loss.kind());
            row.putLong("until", loss.expires());
            rows.add(row);
        });
        tag.put("lost", rows);
        return tag;
    }

    static TenantRepairs load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new TenantRepairs();
        for (var row : tag.getList("lost", 10)) {
            var t = (CompoundTag) row;
            if (t.hasUUID("town") && t.hasUUID("who") && t.hasUUID("by"))
                data.lost.put(BlockPos.of(t.getLong("at")), new Loss(t.getUUID("town"), t.getUUID("who"),
                        t.getUUID("by"), BlockPos.of(t.getLong("bed")), t.getString("kind"), t.getLong("until")));
        }
        return data;
    }
}
