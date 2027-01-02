package com.cybersicilian.exile_core.lockpick;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile_core.ExileCore;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The lock items, one per {@link LockTier} ({@code exile_core:iron_lock}, {@code brass_lock}, {@code steel_lock}),
 * and the lockpick ({@code exile_core:lockpick}), which wears each time the pins drop and breaks when worn out.
 * Recipes are pack materials by {@code #c:} tag ({@code recipe/lockpick/}).
 */
public final class LockItems {
    /** Pin drops a fresh pick survives. */
    public static final int PICK_DURABILITY = 24;

    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final Map<LockTier, DeferredItem<LockItem>> LOCKS = new EnumMap<>(LockTier.class);

    static {
        for (LockTier t : LockTier.values())
            LOCKS.put(t, ITEMS.register(t.id() + "_lock", () -> new LockItem(t, new Item.Properties().stacksTo(16))));
    }

    public static final DeferredItem<Item> LOCKPICK = ITEMS.register("lockpick",
            () -> new PickItem(new Item.Properties().durability(PICK_DURABILITY)));

    private LockItems() {}

    static void init(IEventBus modBus) {
        OffhandUse.register("exile_core.ledger.offhand.pick",
                LockItems::isPick);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeSections.TRAVEL) return;
            for (DeferredItem<LockItem> lock : LOCKS.values()) e.accept(lock);
            e.accept(LOCKPICK);
        });
    }

    public static Item lock(LockTier tier) { return LOCKS.get(tier).get(); }

    /** The tier of a lock item, or empty for anything else. */
    public static Optional<LockTier> tierOf(ItemStack stack) {
        return stack.getItem() instanceof LockItem l ? Optional.of(l.tier) : Optional.empty();
    }

    public static boolean isPick(ItemStack stack) { return stack.is(LOCKPICK.get()); }

    /** A lock: sneak-use it on a door, trapdoor, gate or container to fit it, keyed to you and your team. */
    public static final class LockItem extends Item {
        final LockTier tier;

        LockItem(LockTier tier, Properties props) {
            super(props);
            this.tier = tier;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.exile_core." + tier.id() + "_lock.desc").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("item.exile_core.lock.fit").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** A pick and tension wrench: use it on a lock that isn't yours. */
    public static final class PickItem extends Item {
        PickItem(Properties props) { super(props); }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.exile_core.lockpick.desc").withStyle(ChatFormatting.GRAY));
        }
    }
}
