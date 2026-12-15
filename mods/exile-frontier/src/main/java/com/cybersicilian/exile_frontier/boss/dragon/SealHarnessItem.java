package com.cybersicilian.exile_frontier.boss.dragon;

import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The Seal harness (#3455; docs/bosses/11-ender-dragon.md § Drops, "the fifth accessory harness"): straps of dragon
 * membrane round a Seal Shard. Used, it is buckled on for good and opens one more place in the accessory pool
 * ({@link AccessoryPool#grow}, source {@code seal_harness}); the pool still never passes its six. One a character:
 * a second is refused and kept. The fitting is saved with the player and survives death, as the implant frame's is;
 * the slot itself is a transient modifier, so {@link DragonRegistry} sets it again once a second.
 */
public final class SealHarnessItem extends Item {
    /** The pool slots a fitted harness opens. */
    public static final int SLOTS = 1;
    static final String SOURCE = "seal_harness";
    private static final String FITTED = "exile_frontier:seal_harness";

    public SealHarnessItem(Properties properties) {
        super(properties);
    }

    /** Whether this player's character wears a Seal harness. */
    public static boolean fitted(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(FITTED)
                .getBoolean(Characters.id(player).toString());
    }

    private static void fit(ServerPlayer player) {
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag worn = kept.getCompound(FITTED);
        worn.putBoolean(Characters.id(player).toString(), true);
        kept.put(FITTED, worn);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }

    /** Sets the harness's pool slot for {@code player}: there while it is fitted, gone without it. */
    static void pool(ServerPlayer player) {
        AccessoryPool.grow(player, SOURCE, fitted(player) ? SLOTS : 0);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer wearer)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        if (fitted(wearer)) {
            Cue.no(wearer, Why.DONE);
            return InteractionResultHolder.fail(stack);
        }
        fit(wearer);
        pool(wearer);
        stack.consume(1, wearer);
        level.playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), SoundEvents.ARMOR_EQUIP_ELYTRA.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".lore").withStyle(ChatFormatting.GRAY));
    }
}
