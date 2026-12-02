package com.cybersicilian.exile_core.data;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.PlacedBlocks;
import com.cybersicilian.exile_core.house.OthersBeds;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ExileAttachments {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    /** The player's Exile Core data; kept through death (skills and stomach are not lost on respawn). */
    public static final Supplier<AttachmentType<PlayerData>> PLAYER =
            TYPES.register("player", () -> AttachmentType.serializable(PlayerData::new).copyOnDeath().build());

    /** Per chunk: blocks players placed that would pay work XP when broken ({@link PlacedBlocks}, #81). */
    public static final Supplier<AttachmentType<Long2IntOpenHashMap>> PLACED_BLOCKS =
            TYPES.register("placed_blocks", PlacedBlocks::type);

    /** Per chunk: where its beds stood when it was made and where townsfolk sleep ({@link OthersBeds}). */
    public static final Supplier<AttachmentType<Long2LongOpenHashMap>> OTHERS_BEDS =
            TYPES.register("others_beds", OthersBeds::type);

    private ExileAttachments() {}
}
