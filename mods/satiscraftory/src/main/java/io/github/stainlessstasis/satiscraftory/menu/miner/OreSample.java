package io.github.stainlessstasis.satiscraftory.menu.miner;

import io.github.stainlessstasis.satiscraftory.factory_component.miner.OreRichness;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * One sample window on the miner's panel (#1271): a kind of ore under the drill, the block there is most of (shown
 * behind the glass) and how many blocks the ground scan counted. Sent with the menu, in panel order.
 */
public record OreSample(String kind, ResourceLocation block, int ore) {
    public static final StreamCodec<ByteBuf, OreSample> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, OreSample::kind,
            ResourceLocation.STREAM_CODEC, OreSample::block,
            ByteBufCodecs.VAR_INT, OreSample::ore,
            OreSample::new
    );
    public static final StreamCodec<ByteBuf, List<OreSample>> LIST_CODEC = STREAM_CODEC.apply(ByteBufCodecs.list());

    /** Rich enough to mine: a window that can be chosen; a leaner one is dusty. */
    public boolean minable() {
        return OreRichness.minable(ore);
    }

    /** Where its needle rests: the pace as a share of the cap. */
    public double share() {
        return OreRichness.rateShare(ore);
    }
}
