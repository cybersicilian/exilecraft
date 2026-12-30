package com.cybersicilian.exile_commons.law.contraband;

import com.cybersicilian.exile_commons.law.fence.Fences;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_commons.world.CoveMarket;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Dead Drop and Smuggler's Cove (#2720; docs/crime/contraband.md). A barrel a Dead Drop smuggler places in a town
 * with a fence is their drop. A cove instead quotes held contraband immediately. It never sells stored items.
 * A town runner exchanges banned goods for beads at dawn. Broken drops retire.
 */
public final class DeadDrops extends SavedData {
    public static final String DEAD_DROP = "smuggling.dead_drop", COVE = "smuggling.smuggler_s_cove";
    private static final String NAME = "exile_commons_dead_drops";

    /** A town drop belongs to the character who placed it. Old unmarked barrels stay intact. */
    record Drop(ResourceKey<Level> dimension, BlockPos pos, UUID owner, @Nullable UUID town) {}

    private final List<Drop> drops = new ArrayList<>();
    private long lastDay = Long.MIN_VALUE;

    private DeadDrops() {}

    static DeadDrops get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(DeadDrops::new, DeadDrops::load, null), NAME);
    }

    /** Called once from {@code LawInit}. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,DeadDrops::placed);
        NeoForge.EVENT_BUS.addListener(CoveMarket::use);
        NeoForge.EVENT_BUS.addListener(DeadDrops::broken);
        NeoForge.EVENT_BUS.addListener(DeadDrops::tick);
    }

    private static void placed(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)
                || !e.getPlacedBlock().is(net.neoforged.neoforge.common.Tags.Blocks.BARRELS_WOODEN) ) return;
        BlockPos pos = e.getPos();
        var data=get(level.getServer());
        if (data.drops.removeIf(d -> d.dimension().equals(level.dimension()) && d.pos().equals(pos))) data.setDirty();
        if (CoveMarket.place(p,pos) || !ExileSkills.has(p,DEAD_DROP)) return;
        var town=SettlementData.get(level.getServer()).townAt(level,pos)
                .map(t -> t.settlement.id).filter(id -> Fences.fenceIn(level,id).isPresent());
        if (town.isEmpty()) return;
        var box=level.getBlockEntity(pos);
        if (box==null) return;
        var id=Characters.id(p);
        box.getPersistentData().putUUID("exile_drop_owner",id);
        box.setChanged();
        data.drops.add(new Drop(level.dimension(),pos.immutable(),id,town.get()));
        data.setDirty();
        // marked: a soft knock and a wisp of smoke over it
        level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.4F, 0.7F);
        Cue.motes(level, Vec3.atCenterOf(pos).add(0, 0.6, 0), ParticleTypes.SMOKE, 3, 0.05);
    }

    private static void broken(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        DeadDrops data = get(level.getServer());
        if (data.drops.removeIf(d -> d.dimension().equals(level.dimension()) && d.pos().equals(e.getPos()))) data.setDirty();
    }

    private static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % 100 != 0) return;
        DeadDrops data = get(server);
        long today = WorldCalendar.today(server);
        if (data.lastDay == today) return;
        boolean first = data.lastDay == Long.MIN_VALUE;
        data.lastDay = today;
        data.setDirty();
        if (first) return;   // a world's first reading marks the day; the runner comes at the next turn
        data.drops.removeIf(d -> collect(server, d));
    }

    /** The runner's visit: pays for the banned goods in the drop; true when the drop is gone and should be forgotten. */
    private static boolean collect(MinecraftServer server, Drop d) {
        ServerLevel level = server.getLevel(d.dimension());
        if (d.town()==null) return true; // legacy private storage
        ServerPlayer owner = Characters.awake(server,d.owner());
        if (level == null || owner == null || !level.isLoaded(d.pos())) return false;   // waits for them and the place
        BlockEntity be = level.getBlockEntity(d.pos());
        if (!(be instanceof Container box) || !level.getBlockState(d.pos()).is(net.neoforged.neoforge.common.Tags.Blocks.BARRELS_WOODEN)) return true;
        var mark=be.getPersistentData();
        if (!mark.hasUUID("exile_drop_owner") || !mark.getUUID("exile_drop_owner").equals(d.owner())) return true;
        if (!ExileSkills.has(owner,DEAD_DROP) || owner.level()!=level || Fences.fenceIn(level,d.town()).isEmpty()) return false;
        var town=SettlementData.get(server).townAt(level,d.pos()).filter(t -> t.settlement.id.equals(d.town()));
        if (town.isEmpty()) return false;
        long paid = 0;
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack s = box.getItem(i);
            long price=Smuggling.fencePrice(owner,town.get(),s);
            if (price <= 0 || price > Long.MAX_VALUE-paid) continue;
            paid += price;
            box.setItem(i, ItemStack.EMPTY);
        }
        if (paid <= 0) return false;
        for (ItemStack coin : Purse.asCoins(paid)) put(level, d.pos(), box, coin);
        box.setChanged();
        Smuggling.sold(owner, paid);
        return false;
    }

    /** Puts {@code stack} in the drop; what doesn't fit lands on top of it. */
    private static void put(ServerLevel level, BlockPos pos, Container box, ItemStack stack) {
        for (int i = 0; i < box.getContainerSize() && !stack.isEmpty(); i++) {
            ItemStack in = box.getItem(i);
            if (in.isEmpty()) {
                box.setItem(i, stack.copy());
                stack.setCount(0);
            } else if (ItemStack.isSameItemSameComponents(in, stack) && in.getCount() < in.getMaxStackSize()) {
                int n = Math.min(stack.getCount(), in.getMaxStackSize() - in.getCount());
                in.grow(n);
                stack.shrink(n);
            }
        }
        if (!stack.isEmpty()) {
            net.minecraft.world.entity.item.ItemEntity dropped = new net.minecraft.world.entity.item.ItemEntity(level,
                    pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, stack);
            level.addFreshEntity(dropped);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Drop d : drops) {
            CompoundTag t = new CompoundTag();
            t.putString("dim", d.dimension().location().toString());
            t.putLong("pos", d.pos().asLong());
            t.putUUID("owner", d.owner());
            if (d.town() != null) t.putUUID("town", d.town());
            list.add(t);
        }
        tag.put("drops", list);
        tag.putLong("day", lastDay);
        return tag;
    }

    private static DeadDrops load(CompoundTag tag, HolderLookup.Provider registries) {
        DeadDrops data = new DeadDrops();
        for (Tag raw : tag.getList("drops", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
            if (dim == null) continue;
            data.drops.add(new Drop(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(t.getLong("pos")),
                    t.getUUID("owner"), t.hasUUID("town") ? t.getUUID("town") : null));
        }
        data.lastDay = tag.contains("day") ? tag.getLong("day") : Long.MIN_VALUE;
        return data;
    }
}
