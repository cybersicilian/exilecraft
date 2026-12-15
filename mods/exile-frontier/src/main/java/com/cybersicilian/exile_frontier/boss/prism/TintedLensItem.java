package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * The tinted lens (#3454; docs/bosses/19-prism-choir.md, the Flare: "wear a tinted lens"): Prismium ground thin and
 * smoked, the Long Noon's answer to its own glare. Set into a helmet (Exile Tinkers' slotless {@code tinted} modifier,
 * at the worktable, as goggles are), it keeps the Prism Choir's Flare from washing its wearer's sight and cuts the
 * Hollow Star's dazzle short. The lens does nothing in a pocket: it has to be over the eyes.
 *
 * <p>Who wears one: a head piece in {@code #exile_frontier:tinted_lenses}, or whoever another mod vouches for
 * ({@link #wornBy}; Exile Tinkers registers its modifier there, so Frontier names no Tinkers class).
 */
public class TintedLensItem extends Item {
    public static final TagKey<Item> LENSES = TagKey.create(Registries.ITEM, ExileFrontier.id("tinted_lenses"));
    private static final List<Predicate<Player>> WEARERS = new ArrayList<>();

    public TintedLensItem(Properties properties) {
        super(properties);
    }

    /** Lets another mod say who has a tinted lens over their eyes (a helmet modifier). */
    public static void wornBy(Predicate<Player> test) {
        WEARERS.add(test);
    }

    /** Whether {@code player} looks through a tinted lens now. */
    public static boolean shaded(Player player) {
        if (player.getItemBySlot(EquipmentSlot.HEAD).is(LENSES)) return true;
        for (Predicate<Player> test : WEARERS) if (test.test(player)) return true;
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_frontier.tinted_lens.lore")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
