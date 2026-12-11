package com.cybersicilian.exile_legends.haunt;

import com.cybersicilian.exile.rules.story.delve.HauntRules;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A Haunt Lantern's kept state as an item component ({@code exile_legends:lantern_state}, #3240): its cleared depth,
 * up to {@link HauntRules#MAX_OMENS} socketed omens, and the delve site it was last bound to, so breaking and moving
 * the lantern keeps its depth and omens (KeepsState rule).
 */
public record LanternState(int depth, List<String> omens, int boundSite) {
    public static final LanternState EMPTY = new LanternState(0, List.of(), -1);

    public static final Codec<LanternState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("depth", 0).forGetter(LanternState::depth),
            Codec.STRING.listOf().optionalFieldOf("omens", List.of()).forGetter(LanternState::omens),
            Codec.INT.optionalFieldOf("bound_site", -1).forGetter(LanternState::boundSite)
    ).apply(i, LanternState::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, LanternState> STREAM =
            ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public LanternState {
        depth = Math.max(0, depth);
        omens = omens == null ? List.of() : List.copyOf(omens);
    }

    public boolean isEmpty() {
        return depth == 0 && omens.isEmpty() && boundSite < 0;
    }

    public Optional<LanternState> withOmen(String id) {
        if (id == null || id.isBlank() || omens.size() >= HauntRules.MAX_OMENS) return Optional.empty();
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        if (HauntRules.hasEffect(omens, path)) return Optional.empty();
        List<String> next = new ArrayList<>(omens);
        next.add(id);
        return Optional.of(new LanternState(depth, next, boundSite));
    }

    public LanternState popOmen() {
        if (omens.isEmpty()) return this;
        return new LanternState(depth, omens.subList(0, omens.size() - 1), boundSite);
    }

    public LanternState withDepth(int nextDepth) {
        return new LanternState(Math.max(0, nextDepth), omens, boundSite);
    }

    public LanternState boundTo(int site) {
        return new LanternState(depth, omens, site);
    }
}
