package com.cybersicilian.exile_core.cue;

import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Why a thing won't: the reason a refusal ({@link Cue#no}) carries, drawn as a brass mark over the knock
 * (docs/diegetic-tells.md, layer 1). One meaning each, so a player learns a mark once and reads it everywhere. The
 * first time a player meets a mark its two-word name ({@code exile_core.why.<name>}) shows under it; after that the
 * mark alone. The Ledger keeps the legend.
 *
 * <p>Pick the reason the player can act on: a kiln that is both cold and empty is {@link #EMPTY} (fuel it), not
 * {@link #HEAT}. When the answer is a thing, use {@link Cue#want} instead, which shows {@link #MISSING} and its ghost.
 */
public enum Why {
    /** Needs a thing it hasn't got; {@link Cue#want} shows a ghost of it beside the mark. */
    MISSING,
    /** The wrong tool, item or hand for this. */
    WRONG_TOOL,
    /** Needs heat, or is too hot to touch. */
    HEAT,
    /** Rain, flood or water spoils it. */
    WET,
    /** Full: take something out first. */
    FULL,
    /** Out of fuel, water or stock. */
    EMPTY,
    /** The player's skill (or act) is too low. */
    UNSKILLED,
    /** The wrong place: off a town's ground, outside a room, the wrong biome or depth, out of reach. */
    PLACE,
    /** Not now: the wrong hour or season, a cooldown, once a day already. */
    TIME,
    /** Not yours: an owner, a claim, a lock or the law. */
    OWNED,
    /** Already working on something. */
    BUSY,
    /** Set it first: pick a recipe, a line, a mode. */
    CHOOSE,
    /** Already done: carved, grown, sealed, known. */
    DONE,
    /** A person turns you away: banned, shunned, enough for today. */
    TURNED;

    static final Why[] ALL = values();

    /** The mark's texture, {@code exile_core:textures/cue/why/<name>.png}. */
    public ResourceLocation sprite() {
        return ResourceLocation.fromNamespaceAndPath("exile_core", "textures/cue/why/" + key() + ".png");
    }

    /** The lang key of its two-word name. */
    public String nameKey() { return "exile_core.why." + key(); }

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

    static Why of(int ordinal) { return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : null; }

    // ---- which marks a player has met (their names show only the first time) ----------------------------------

    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "exile_core");

    /** A bit per mark the player has been shown; kept through death. */
    static final Supplier<AttachmentType<Integer>> MET = ATTACHMENTS.register("why_met",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).copyOnDeath().build());

    static void init(IEventBus modBus) { ATTACHMENTS.register(modBus); }

    /** True the first time this player meets this mark, and records it. */
    static boolean firstMeeting(ServerPlayer player, Why why) {
        int met = player.getData(MET), bit = 1 << why.ordinal();
        if ((met & bit) != 0) return false;
        player.setData(MET, met | bit);
        return true;
    }
}
