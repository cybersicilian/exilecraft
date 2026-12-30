package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Profile;
import com.cybersicilian.exile.rules.forging.Temper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Item component {@code exile_tinkers:forged} on a Tinkers part made by hand: its quality grade, its temper (forged
 * steels only; {@link Temper#SOFT} until quenched, absent for metals that never take one), who made it, the material
 * (the forging metal row, or the Tinkers material of a whittled or carved part), how it was made ({@link Craft}) and the
 * fold whose trait it carries ({@link Folds}: folded by a smith with the Damascus perk, #302), and the profile it was
 * drawn out to ({@link Profile}, #2912; absent for a straight part, which is every part not shaped on the anvil).
 * Assembly ({@code assembly/}) reads it, through {@link ForgedTools}, for the grade of the tool built from it.
 */
public record Forged(ForgeQuality quality, Optional<Temper> temper, String smith, ResourceLocation metal,
                     Craft craft, Optional<ResourceLocation> fold, Optional<Profile> profile, boolean differential) {
    public Forged {
        differential &= temper.orElse(null) == Temper.STRAW;
    }

    public Forged(ForgeQuality quality, Optional<Temper> temper, String smith, ResourceLocation metal,
                  Craft craft, Optional<ResourceLocation> fold, Optional<Profile> profile) {
        this(quality, temper, smith, metal, craft, fold, profile, false);
    }

    private static final Codec<Craft> CRAFT = Codec.STRING.xmap(id -> Craft.byId(id).orElse(Craft.FORGED), Craft::id);
    private static final StreamCodec<ByteBuf, Craft> CRAFT_STREAM =
            ByteBufCodecs.VAR_INT.map(i -> Craft.values()[i], Craft::ordinal);

    /** A straight part: no profile. */
    public Forged(ForgeQuality quality, Optional<Temper> temper, String smith, ResourceLocation metal, Craft craft,
                  Optional<ResourceLocation> fold) {
        this(quality, temper, smith, metal, craft, fold, Optional.empty());
    }

    /** A forged part. */
    public Forged(ForgeQuality quality, Optional<Temper> temper, String smith, ResourceLocation metal) {
        this(quality, temper, smith, metal, Craft.FORGED, Optional.empty());
    }

    /** A whittled or carved part: no temper. */
    public static Forged byHand(ForgeQuality quality, String maker, ResourceLocation material, Craft craft) {
        return new Forged(quality, Optional.empty(), maker, material, craft, Optional.empty());
    }

    /** A grade by its id ({@code "fine"}), for any component that records one. */
    public static final Codec<ForgeQuality> QUALITY = Codec.STRING.xmap(
            id -> ForgeQuality.byId(id).orElse(ForgeQuality.PLAIN), ForgeQuality::id);
    private static final Codec<Temper> TEMPER = Codec.STRING.xmap(
            id -> Temper.byId(id).orElse(Temper.SOFT), Temper::id);
    public static final StreamCodec<ByteBuf, ForgeQuality> QUALITY_STREAM =
            ByteBufCodecs.VAR_INT.map(i -> ForgeQuality.values()[i], ForgeQuality::ordinal);
    private static final StreamCodec<ByteBuf, Temper> TEMPER_STREAM =
            ByteBufCodecs.VAR_INT.map(i -> Temper.values()[i], Temper::ordinal);
    private static final Codec<Profile> PROFILE = Codec.STRING.xmap(
            id -> Profile.byId(id).orElse(Profile.STRAIGHT), Profile::id);
    private static final StreamCodec<ByteBuf, Profile> PROFILE_STREAM =
            ByteBufCodecs.VAR_INT.map(i -> Profile.values()[i], Profile::ordinal);
    private static final StreamCodec<ByteBuf, Optional<Temper>> TEMPER_OPT = ByteBufCodecs.optional(TEMPER_STREAM);
    private static final StreamCodec<ByteBuf, Optional<ResourceLocation>> FOLD_OPT =
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC);
    private static final StreamCodec<ByteBuf, Optional<Profile>> PROFILE_OPT = ByteBufCodecs.optional(PROFILE_STREAM);

    public static final Codec<Forged> CODEC = RecordCodecBuilder.create(i -> i.group(
            QUALITY.fieldOf("quality").forGetter(Forged::quality),
            TEMPER.optionalFieldOf("temper").forGetter(Forged::temper),
            Codec.STRING.optionalFieldOf("smith", "").forGetter(Forged::smith),
            ResourceLocation.CODEC.fieldOf("metal").forGetter(Forged::metal),
            CRAFT.optionalFieldOf("craft", Craft.FORGED).forGetter(Forged::craft),
            ResourceLocation.CODEC.optionalFieldOf("fold").forGetter(Forged::fold),
            PROFILE.optionalFieldOf("profile").forGetter(Forged::profile),
            Codec.BOOL.optionalFieldOf("differential", false).forGetter(Forged::differential)
    ).apply(i, Forged::new));
    /** Eight fields, one more than {@code StreamCodec.composite} takes, so written out field by field. */
    public static final StreamCodec<ByteBuf, Forged> STREAM = StreamCodec.of(
            (buf, f) -> {
                QUALITY_STREAM.encode(buf, f.quality());
                TEMPER_OPT.encode(buf, f.temper());
                ByteBufCodecs.STRING_UTF8.encode(buf, f.smith());
                ResourceLocation.STREAM_CODEC.encode(buf, f.metal());
                CRAFT_STREAM.encode(buf, f.craft());
                FOLD_OPT.encode(buf, f.fold());
                PROFILE_OPT.encode(buf, f.profile());
                buf.writeBoolean(f.differential());
            },
            buf -> new Forged(QUALITY_STREAM.decode(buf), TEMPER_OPT.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ResourceLocation.STREAM_CODEC.decode(buf), CRAFT_STREAM.decode(buf), FOLD_OPT.decode(buf),
                    PROFILE_OPT.decode(buf), buf.readBoolean()));

    public Forged withTemper(Temper t) {
        return quenched(t, false);
    }

    public Forged quenched(Temper edge, boolean hardenEdge) {
        return new Forged(quality, Optional.of(edge), smith, metal, craft, fold, profile, hardenEdge);
    }

    public Forged withQuality(ForgeQuality q) {
        return new Forged(q, temper, smith, metal, craft, fold, profile, differential);
    }

    public Forged withFold(Optional<ResourceLocation> f) {
        return new Forged(quality, temper, smith, metal, craft, f, profile, differential);
    }

    /** Stamped with the profile it was drawn out to; a straight part carries none. */
    public Forged withProfile(Profile p) {
        return new Forged(quality, temper, smith, metal, craft, fold, p.leans() ? Optional.of(p) : Optional.empty(), differential);
    }

    /** The profile it was drawn out to: its stamp's, or straight. */
    public Profile shape() {
        return profile.orElse(Profile.STRAIGHT);
    }
}
