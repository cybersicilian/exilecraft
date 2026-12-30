package com.cybersicilian.exile_core.data;

import com.cybersicilian.exile_core.ExileCore;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import com.cybersicilian.exile_core.event.GiantTrees;
import com.cybersicilian.exile_core.event.PlacedBlocks;
import com.cybersicilian.exile_core.house.OthersBeds;
import com.cybersicilian.exile_core.storage.Bookcases;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.function.Supplier;
import java.util.stream.LongStream;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ExileAttachments {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    /** A replaced board cannot generate a second set of wreck fittings. Server-only, per chunk. */
    public static final Supplier<AttachmentType<java.util.Set<Long>>> STRIPPED =
            TYPES.register("stripped", () -> AttachmentType.<java.util.Set<Long>>builder(() -> new java.util.HashSet<>())
                    .serialize(com.mojang.serialization.Codec.LONG.listOf().xmap(java.util.HashSet::new,java.util.List::copyOf),
                            set -> !set.isEmpty()).build());

    public static final Supplier<AttachmentType<java.util.Set<Long>>> FLUES =
            TYPES.register("flues", com.cybersicilian.exile_core.food.campfire.Flues::type);

    /** The player's Exile Core data; kept through death (skills and stomach are not lost on respawn). */
    public static final Supplier<AttachmentType<PlayerData>> PLAYER =
            TYPES.register("player", () -> AttachmentType.serializable(PlayerData::new).copyOnDeath().build());

    /** Per character: skill XP the party's rubber band holds, by skill id, until there is room ({@code company.Band}). */
    public static final Supplier<AttachmentType<java.util.Map<String, Long>>> XP_CACHE =
            TYPES.register("xp_cache", com.cybersicilian.exile_core.company.Band::type);

    /** One primitive lookup per changed cell. Encode positions only at save time. */
    public static final Supplier<AttachmentType<Long2ObjectOpenHashMap<CompoundTag>>> BUILT_WORK =
            TYPES.register("built_work", () -> {
                Codec<Long2ObjectOpenHashMap<CompoundTag>> codec=CompoundTag.CODEC.listOf().xmap(entries->{
                    var cells=new Long2ObjectOpenHashMap<CompoundTag>();
                    for(var entry:entries)cells.put(entry.getLong("pos"),entry);
                    return cells;
                },cells->java.util.List.copyOf(cells.values()));
                return AttachmentType.builder(()->new Long2ObjectOpenHashMap<CompoundTag>())
                        .serialize(codec,cells->!cells.isEmpty()).build();
            });

    public static final Supplier<AttachmentType<net.minecraft.nbt.CompoundTag>> GROVES =
            TYPES.register("groves", () -> AttachmentType.builder(() -> new net.minecraft.nbt.CompoundTag())
                    .serialize(net.minecraft.nbt.CompoundTag.CODEC).build());

    public static final Supplier<AttachmentType<Long2LongOpenHashMap>> FLAME_TINTS =
            TYPES.register("flame_tints", ExileAttachments::longMap);

    public static final Supplier<AttachmentType<Long2LongOpenHashMap>> SNUFFED =
            TYPES.register("snuffed", ExileAttachments::longMap);

    /** Per chunk: blocks players placed that would pay work XP when broken ({@link PlacedBlocks}, #81). */
    public static final Supplier<AttachmentType<Long2IntOpenHashMap>> PLACED_BLOCKS =
            TYPES.register("placed_blocks", PlacedBlocks::type);

    public static final Supplier<AttachmentType<Bookcases>> BOOKCASES =
            TYPES.register("bookcases", Bookcases::type);

    /** Per chunk: where its beds stood when it was made and where townsfolk sleep ({@link OthersBeds}). */
    public static final Supplier<AttachmentType<Long2LongOpenHashMap>> OTHERS_BEDS =
            TYPES.register("others_beds", ExileAttachments::longMap);

    /** Short continuous spells only. Unloading a chunk resets freezing and melting. */
    public static final Supplier<AttachmentType<Long2LongOpenHashMap>> THERMAL_EXPOSURE =
            TYPES.register("thermal_exposure", () -> AttachmentType.builder(() -> new Long2LongOpenHashMap()).build());

    /** Drying a material persists. A temporary fire hazard expires on unload and never dirties the chunk. */
    public static final Supplier<AttachmentType<Long2LongOpenHashMap>> DRY_EXPOSURE =
            TYPES.register("dry_exposure", ExileAttachments::longMap);
    public static final Supplier<AttachmentType<Long2LongOpenHashMap>> DRY_FUEL =
            TYPES.register("dry_fuel", () -> AttachmentType.builder(() -> new Long2LongOpenHashMap()).build());

    /** Packed sample time and damp minutes for exposed materials (#3720). */
    public static final Supplier<AttachmentType<Long2LongOpenHashMap>> DAMP_EXPOSURE =
            TYPES.register("damp_exposure", ExileAttachments::longMap);

    /** Per chunk: giant trees whose trunk stands there, not yet felled ({@link GiantTrees}, #71). */
    public static final Supplier<AttachmentType<Long2LongOpenHashMap>> GIANT_TREES =
            TYPES.register("giant_trees", ExileAttachments::longMap);

    /** Synced primary affix trait id for rendering an affixed mob's overhead icon (#3373). */
    public static final Supplier<AttachmentType<String>> VARIANT_AFFIX = TYPES.register("variant_affix",
            () -> AttachmentType.builder(() -> "")
                    .serialize(Codec.STRING, s -> !s.isEmpty())
                    .sync((holder, to) -> com.cybersicilian.exile_core.net.ToClient.canSync(to),
                            net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                    .build());

    /** A chunk's map of block position to a long, saved as flat pairs and only when it holds an entry. */
    public static AttachmentType<Long2LongOpenHashMap> longMap() {
        Codec<Long2LongOpenHashMap> codec = Codec.LONG_STREAM.xmap(s -> {
            Long2LongOpenHashMap m = new Long2LongOpenHashMap();
            long[] a = s.toArray();
            for (int i = 0; i + 1 < a.length; i += 2) m.put(a[i], a[i + 1]);
            return m;
        }, m -> m.long2LongEntrySet().stream().flatMapToLong(e -> LongStream.of(e.getLongKey(), e.getLongValue())));
        return AttachmentType.builder(() -> new Long2LongOpenHashMap()).serialize(codec, m -> !m.isEmpty()).build();
    }

    private ExileAttachments() {}
}
