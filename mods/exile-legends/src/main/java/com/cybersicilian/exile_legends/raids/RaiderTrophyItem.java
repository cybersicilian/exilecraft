package com.cybersicilian.exile_legends.raids;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * What is left of a raid leader who was hunted down: its name, the town it harried and the trick it had learned,
 * in the {@code exile_legends:trophy} component. Hang it in an item frame (or a display case, later).
 */
public class RaiderTrophyItem extends Item {
    /** The leader this trophy was taken from. */
    public record Trophy(String leader, String town, String trick, long day) {
        public static final Codec<Trophy> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("leader").forGetter(Trophy::leader),
                Codec.STRING.optionalFieldOf("town", "").forGetter(Trophy::town),
                Codec.STRING.optionalFieldOf("trick", "none").forGetter(Trophy::trick),
                Codec.LONG.optionalFieldOf("day", 0L).forGetter(Trophy::day)
        ).apply(i, Trophy::new));
        public static final StreamCodec<ByteBuf, Trophy> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);
    }

    public RaiderTrophyItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Trophy t = stack.get(RaidsInit.TROPHY.get());
        return t == null ? super.getName(stack) : Component.translatable("item.exile_legends.raider_trophy.named", t.leader());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Trophy t = stack.get(RaidsInit.TROPHY.get());
        if (t == null) return;
        if (!t.town().isEmpty()) {
            tooltip.add(Component.translatable("item.exile_legends.raider_trophy.town", t.town()).withStyle(ChatFormatting.GRAY));
        }
        if (!"none".equals(t.trick())) {
            tooltip.add(Component.translatable("item.exile_legends.raider_trophy.trick." + t.trick()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
