package com.cybersicilian.exile_legends.storied;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Save and network codecs for {@link Story}, kept apart so the story itself stays free of Minecraft types. */
public final class StoryCodecs {
    private StoryCodecs() {}

    public static final Codec<Story.Deed> DEED = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("target").forGetter(Story.Deed::target),
            Codec.STRING.fieldOf("name").forGetter(Story.Deed::name),
            Codec.LONG.fieldOf("day").forGetter(Story.Deed::day),
            Codec.BOOL.optionalFieldOf("boss", false).forGetter(Story.Deed::boss)
    ).apply(i, Story.Deed::new));

    public static final Codec<Story.Wielder> WIELDER = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Story.Wielder::id),
            Codec.STRING.fieldOf("name").forGetter(Story.Wielder::name)
    ).apply(i, Story.Wielder::new));

    public static final Codec<Story> STORY = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.optionalFieldOf("maker_id").forGetter(s -> Optional.ofNullable(s.makerId())),
            Codec.STRING.optionalFieldOf("maker", "").forGetter(Story::makerName),
            Codec.LONG.optionalFieldOf("made_day", -1L).forGetter(Story::madeDay),
            DEED.listOf().optionalFieldOf("deeds", List.of()).forGetter(Story::deeds),
            Codec.INT.optionalFieldOf("kills", 0).forGetter(Story::notableKills),
            WIELDER.listOf().optionalFieldOf("wielders", List.of()).forGetter(Story::wielders),
            Codec.STRING.optionalFieldOf("name", "").forGetter(Story::earnedName)
    ).apply(i, (maker, makerName, day, deeds, kills, wielders, name) ->
            new Story(maker.orElse(null), makerName, day, deeds, kills, wielders, name)));

    public static final StreamCodec<RegistryFriendlyByteBuf, Story> STREAM = ByteBufCodecs.fromCodecWithRegistries(STORY);
}
