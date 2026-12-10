package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.holder.BeltSync;
import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Client to server: the quick-drink key (#2930, {@code client/QuickDrinkKey}) was pressed. The player drinks a flask
 * from the belt without letting go of what they hold or opening the inventory. The belt is the brew bandolier hanging
 * at the waist (docs/holders.md: holders on the belt have no slot): its selected line if that is a flask with a charge,
 * else its first flask that has one. With no bandolier flask, a loose flask in the hotbar or off hand serves.
 * <p>
 * The drink is the flask's own ({@link BrewItem#finishUsingItem}'s effects, share and one charge), taken at once; the
 * flask's drink time is paid after it instead, as a cooldown on every flask, so drinking by key is no faster than
 * drinking from the hand. No flask with a charge: the refusal cue, {@link Why#EMPTY}.
 */
public record QuickDrink() implements CustomPacketPayload {
    public static final Type<QuickDrink> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "quick_drink"));
    public static final StreamCodec<FriendlyByteBuf, QuickDrink> CODEC = StreamCodec.unit(new QuickDrink());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(TYPE, CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) drink(p);
                })));
    }

    /** Drinks the first belt flask with a charge, as described above. */
    static void drink(ServerPlayer p) {
        Item flask = AlchemyRegistry.FLASK.get();
        if (p.isSpectator() || !p.isAlive() || p.isUsingItem() || p.getCooldowns().isOnCooldown(flask)) return;
        Inventory inv = p.getInventory();
        List<Item> belt = BeltSync.belt(inv);
        for (ItemStack holder : inv.items) {
            if (!HolderItem.is(holder) || !belt.contains(holder.getItem())) continue;
            HolderLines lines = HolderItem.lines(holder);
            int at = pick(lines);
            if (at < 0) continue;
            ItemStack one = lines.lines().get(at).item().copy();
            quaff(p, one);
            HolderItem.swapOne(p, holder, at, one);   // back on the belt with a charge less
            return;
        }
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            if (drinkable(inv.items.get(i))) {
                quaff(p, inv.items.get(i));
                return;
            }
        }
        if (drinkable(p.getOffhandItem())) {
            quaff(p, p.getOffhandItem());
            return;
        }
        Cue.no(p, Why.EMPTY);
    }

    /** The bandolier line to drink: the selected one when it will do, else the first that will; -1 for none. */
    private static int pick(HolderLines lines) {
        List<HolderLines.Line> all = lines.lines();
        if (all.isEmpty()) return -1;
        if (drinkable(all.get(lines.selected()).item())) return lines.selected();
        for (int i = 0; i < all.size(); i++) if (drinkable(all.get(i).item())) return i;
        return -1;
    }

    /** A flask with a charge left. */
    static boolean drinkable(ItemStack s) {
        if (!(s.getItem() instanceof BrewItem b) || b.kind() != BrewKind.FLASK) return false;
        AlchemyComponents.Brew brew = BrewItem.brew(s);
        return brew != null && brew.charges() > 0;
    }

    /**
     * One draught of {@code flask}, in place: its effects, its share, a charge off, and its drink time as a cooldown.
     * The worn flask drinks through here too ({@link WornFlask}).
     */
    static void quaff(ServerPlayer p, ItemStack flask) {
        AlchemyComponents.Brew brew = BrewItem.brew(flask);
        int ticks = flask.getUseDuration(p);
        AlchemyEffects.apply(p, brew, false);
        if (brew.stats().shared()) AlchemyEffects.share(p, brew);
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.6f, 1.0f);
        flask.set(AlchemyRegistry.BREW.get(), brew.withCharges(brew.charges() - 1));
        p.getCooldowns().addCooldown(AlchemyRegistry.FLASK.get(), ticks);
    }
}
