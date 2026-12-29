package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Who built a house, for Property (#3016): a house is built by whoever put its bed down, so each bed a player places
 * remembers its builder's character until it is broken. A townsperson who takes the bed as their own (Exile Commons'
 * day, {@code FolkDay}) has moved into a house that player built, and the builder trains Property
 * ({@link NicheActs#PROPERTY}), once a day per tenant, when the builder is awake. Kept by the bed's head, the block
 * the townsfolk's bed POI stands on. Beds the world or a town laid have no builder ({@link OthersBeds} keeps those).
 */
public final class BedBuilders extends SavedData {
    static final String NAME = "exile_core_bed_builders";
    /** A tenant pays their builder at most once in this many ticks (a day), however often they lose and retake a bed. */
    static final long TENANT_GAP = 24_000;

    /** Bed head, keyed {@code dimension|pos}, to the builder's character id. */
    private final Map<String, UUID> builders = new HashMap<>();

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.EntityPlaceEvent.class, BedBuilders::onPlace);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.BreakEvent.class, BedBuilders::onBreak);
    }

    public static BedBuilders get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(BedBuilders::new, BedBuilders::load, null), NAME);
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !NicheActs.real(e.getEntity())) return;
        head(level, e.getPos()).ifPresent(h -> get(level).built(level, h, Characters.id((Player) e.getEntity())));
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level)) return;
        head(level, e.getPos()).ifPresent(h -> {
            BedBuilders data = get(level);
            if (data.builders.remove(key(level, h)) != null) data.setDirty();
        });
    }

    /** The head of the bed standing at {@code pos} (either half), or empty when no bed stands there. */
    static Optional<BlockPos> head(LevelAccessor level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!s.is(BlockTags.BEDS)) return Optional.empty();
        if (!s.hasProperty(BedBlock.PART) || s.getValue(BedBlock.PART) == BedPart.HEAD) return Optional.of(pos.immutable());
        return Optional.of(pos.relative(s.getValue(BedBlock.FACING)).immutable());   // a foot faces its head
    }

    private static String key(ServerLevel level, BlockPos head) {
        return level.dimension().location() + "|" + head.asLong();
    }

    /** Records {@code builder} (a character id) as who built the house around the bed whose head is {@code head}. */
    public void built(ServerLevel level, BlockPos head, UUID builder) {
        if (!builder.equals(builders.put(key(level, head), builder))) setDirty();
    }

    /** The character who built the bed at {@code bed} (either half), if a player did. */
    public static Optional<UUID> builder(ServerLevel level, BlockPos bed) {
        return head(level, bed).map(h -> get(level).builders.get(key(level, h)));
    }

    /**
     * A townsperson ({@code tenant}) takes the bed at {@code bed} as theirs: if a player built it, that player trains
     * Property. Nothing for a bed the world or a town laid, a builder asleep or away, or a tenant who paid today.
     */
    public static void movedIn(ServerLevel level, BlockPos bed, Entity tenant) {
        if (tenant instanceof Player) return;
        builder(level, bed).ifPresent(by -> {
            var builder = Characters.awake(level.getServer(), by);
            if (builder != null && NicheActs.rationed(tenant, "moved_in", TENANT_GAP)) {
                // The tenant's move-in is worth ten copper for calculating the premium.
                // Only the earned share is paid, once per tenant per day, without touching the town treasury.
                double rent = ExileSkills.bonus(builder, "property.rent");
                if (rent > 0) com.cybersicilian.exile_core.purse.Purse.add(builder,
                        SkillGains.whole(10 * rent, builder.getRandom().nextDouble()));
                NicheActs.credit(builder, NicheActs.PROPERTY, null, 0);
            }
        });
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        builders.forEach((k, by) -> {
            CompoundTag t = new CompoundTag();
            t.putString("bed", k);
            t.putUUID("by", by);
            list.add(t);
        });
        tag.put("beds", list);
        return tag;
    }

    private static BedBuilders load(CompoundTag tag, HolderLookup.Provider registries) {
        BedBuilders d = new BedBuilders();
        ListTag list = tag.getList("beds", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) d.builders.put(list.getCompound(i).getString("bed"), list.getCompound(i).getUUID("by"));
        return d;
    }
}
