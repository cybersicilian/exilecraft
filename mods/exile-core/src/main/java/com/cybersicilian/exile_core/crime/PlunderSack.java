package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Plundering 45's Plunder Sack (#1552): a hide sack that holds a chest's worth ({@value #SLOTS} slots, kept on the
 * stack), opened from the hand like a chest. While a sack you carry is full (no slot empty) it slows you by
 * {@value #SLOW}, less {@value #SLOW_BONUS} (−30% of it at Plundering 99). A sack can't go in a sack, nor anything
 * that can't sit in a container item (a shulker box). The recipe's Plundering 45 gate is the unlock (ledger,
 * lockpicking.csv).
 */
public final class PlunderSack extends Item {
    public static final String SLOW_BONUS = "plundering.slow_full_sack";
    public static final int SLOTS = 27;
    static final double SLOW = 0.2;
    static final ResourceLocation SLOWED = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "plunder_sack");

    public PlunderSack(Properties props) {
        super(props);
    }

    @Override
    public boolean canFitInsideContainerItems() { return false; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack sack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) {
            p.openMenu(new SimpleMenuProvider((id, inv, who) -> new Menu(id, inv, sack), sack.getHoverName()));
            level.playSound(null, p.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 0.6F, 0.8F);
        }
        return InteractionResultHolder.sidedSuccess(sack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, java.util.List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_core.plunder_sack.fill", filled(stack), SLOTS));
    }

    /** How many of the sack's slots hold something. */
    public static int filled(ItemStack sack) {
        int n = 0;
        for (ItemStack ignored : sack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItems()) n++;
        return n;
    }

    public static boolean full(ItemStack sack) {
        return sack.getItem() instanceof PlunderSack && filled(sack) >= SLOTS;
    }

    /** The slow a full sack puts on this player: {@value #SLOW}, less the bonus. */
    public static double slow(ServerPlayer p) {
        return SLOW * (1 - Mth.clamp(ExileSkills.bonus(p, SLOW_BONUS), 0, 1));
    }

    /** The sack's contents, written back to the stack on every change. */
    static final class Contents extends SimpleContainer {
        private final ItemStack sack;

        Contents(ItemStack sack) {
            super(SLOTS);
            this.sack = sack;
            NonNullList<ItemStack> in = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
            sack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(in);
            for (int i = 0; i < SLOTS; i++) super.setItem(i, in.get(i));
        }

        @Override
        public void setChanged() {
            super.setChanged();
            sack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(getItems()));
        }
    }

    /**
     * A chest's menu over the sack. The sack itself can't be clicked, swapped or thrown while it's open, and anything
     * that can't sit in a container item is handed back.
     */
    static final class Menu extends ChestMenu {
        private final ItemStack sack;
        private final Contents contents;

        Menu(int id, Inventory inv, ItemStack sack) {
            this(id, inv, sack, new Contents(sack));
        }

        private Menu(int id, Inventory inv, ItemStack sack, Contents contents) {
            super(MenuType.GENERIC_9x3, id, inv, contents, 3);
            this.sack = sack;
            this.contents = contents;
        }

        @Override
        public void clicked(int slotId, int button, ClickType type, Player player) {
            if (slotId >= 0 && slotId < slots.size() && slots.get(slotId).getItem() == sack) return;
            if (type == ClickType.SWAP && player.getInventory().getItem(button) == sack) return;
            super.clicked(slotId, button, type, player);
            for (int i = 0; i < SLOTS; i++) {
                Slot s = slots.get(i);
                if (!s.hasItem() || s.getItem().getItem().canFitInsideContainerItems()) continue;
                player.getInventory().placeItemBackInInventory(s.getItem().copy());
                s.set(ItemStack.EMPTY);
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return !sack.isEmpty() && (player.getMainHandItem() == sack || player.getOffhandItem() == sack);
        }

        @Override
        public void removed(Player player) {
            super.removed(player);
            contents.setChanged();
        }
    }

    /** Once a second: a full sack anywhere in the pack slows its carrier. */
    public static final class Load {
        @SubscribeEvent
        public void onTick(PlayerTickEvent.Post e) {
            if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
            AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed == null) return;
            Inventory inv = p.getInventory();
            boolean loaded = false;
            for (int i = 0; i < inv.getContainerSize() && !loaded; i++) loaded = full(inv.getItem(i));
            double amount = loaded ? -slow(p) : 0;
            AttributeModifier now = speed.getModifier(SLOWED);
            if (now != null && now.amount() == amount) return;
            speed.removeModifier(SLOWED);
            if (amount != 0) speed.addTransientModifier(new AttributeModifier(SLOWED, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
