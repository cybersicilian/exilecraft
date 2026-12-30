package com.cybersicilian.exile_core.purse;

import com.cybersicilian.exile.rules.Coins;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * A purse stores the value of gem beads in garnets. Each denomination is worth 100 of the one below it.
 * Pickups and container transfers go straight in. The periodic sweep leaves hotbar beads available for use.
 * On death, half the value (rounded up) spills as items with the other drops.
 *
 * <p>Creative players pay nothing. Operators can add beads with {@code /exile beads add}.
 * The saved balance, network fields and {@code #exile_core:coins/<garnet|topaz|sapphire|diamond>}
 * item tags keep their original identifiers across upgrades.
 */
public final class Purse {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    /** The purse's value in garnets. Kept through death; the dropped half is taken off first. */
    public static final Supplier<AttachmentType<Long>> COPPER = TYPES.register("purse",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).copyOnDeath().build());

    /** Gem beads in ascending order, with item tags and garnet values. */
    public enum Kind {
        GARNET(1L), TOPAZ(100L), SAPPHIRE(10_000L), DIAMOND(1_000_000L);

        public final long value;
        public final TagKey<Item> tag;

        Kind(long value) {
            this.value = value;
            this.tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,
                    "coins/" + name().toLowerCase(java.util.Locale.ROOT)));
        }
    }

    /** Ticks between sweeps of the main inventory. */
    static final int SWEEP_TICKS = 20;
    /** Bead stacks the purse won't take (registered by content mods), so they stay physical items. */
    private static final java.util.List<java.util.function.Predicate<ItemStack>> REFUSED =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    private Purse() {}

    // ---- Network -------------------------------------------------------------------------------------------

    /** Server to client: the purse's value in garnets. */
    public record Sync(long copper) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "purse"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of(
                (buf, s) -> buf.writeVarLong(s.copper), buf -> new Sync(buf.readVarLong()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: take {@code count} beads of a kind out onto the cursor. */
    public record Withdraw(int kind, int count) implements CustomPacketPayload {
        public static final Type<Withdraw> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "purse_withdraw"));
        public static final StreamCodec<FriendlyByteBuf, Withdraw> CODEC = StreamCodec.of(
                (buf, w) -> { buf.writeVarInt(w.kind); buf.writeVarInt(w.count); },
                buf -> new Withdraw(buf.readVarInt(), buf.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: put the beads on the cursor back in the purse. */
    public record Deposit() implements CustomPacketPayload {
        public static final Type<Deposit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "purse_deposit"));
        public static final StreamCodec<FriendlyByteBuf, Deposit> CODEC = StreamCodec.unit(new Deposit());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void init(IEventBus modBus) {
        TYPES.register(modBus);
        com.cybersicilian.exile_core.shop.Shop.init(modBus); // the shop spends the purse
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ClientState.set(msg.copper)))
                .playToServer(Withdraw.TYPE, Withdraw.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) withdraw(p, msg.kind, msg.count);
                }))
                .playToServer(Deposit.TYPE, Deposit.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) depositCarried(p);
                })));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> PurseCommand.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(Purse::pickup);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Purse::drops);
        NeoForge.EVENT_BUS.addListener(Purse::tick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> sync(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> sync(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> sync(e.getEntity()));
    }

    // ---- API -----------------------------------------------------------------------------------------------

    /**
     * Keep matching stacks physical. Pickup, inventory sweeps, payments and shop counters skip them.
     */
    public static void refuse(java.util.function.Predicate<ItemStack> rule) {
        REFUSED.add(java.util.Objects.requireNonNull(rule));
    }

    static boolean refused(ItemStack stack) {
        for (var rule : REFUSED) if (rule.test(stack)) return true;
        return false;
    }

    /** The purse's value in garnets. */
    public static long balance(Player player) {
        return player.getData(COPPER);
    }

    /** Credit a value in garnets. */
    public static void add(ServerPlayer player, long copper) {
        if (copper <= 0) return;
        player.setData(COPPER, Math.addExact(balance(player), copper));
        sync(player);
    }

    /** Creative payments succeed without a charge on either side. */
    public static boolean free(Player player) {
        return player.getAbilities().instabuild;
    }

    /** What a creative player can spend: no limit, kept well below overflow when other money is added to it. */
    public static final long UNLIMITED = Long.MAX_VALUE / 4;

    /** Available garnets including a consenting partner, or {@link #UNLIMITED} in creative. */
    public static long spendable(Player player) {
        if(free(player))return UNLIMITED;
        var other=player instanceof ServerPlayer p?com.cybersicilian.exile_core.skills.FeatCamp.payer(p):null;
        return balance(player)+(other==null?0:balance(other));
    }

    /**
     * Pay from the purse, including an agreed shortfall from a nearby partner. Leave both balances intact on refusal.
     */
    public static boolean take(ServerPlayer player, long copper) {
        if (copper < 0) return false;
        return free(player) || remove(player, copper) || share(player,copper,0);
    }

    private static boolean share(ServerPlayer player,long copper,long loose) {
        ServerPlayer other=com.cybersicilian.exile_core.skills.FeatCamp.payer(player);
        long shortfall=copper-balance(player)-loose;
        if(other==null||shortfall<=0||!remove(other,shortfall))return false;
        if(loose>0)add(player,sweep(player.getInventory(),0));
        if(remove(player,copper-shortfall))return true;
        add(other,shortfall);
        return false;
    }

    /** Gives back a payment {@link #pay} or {@link #take} made; nothing for a creative player, who paid nothing. */
    public static void refund(ServerPlayer player, long copper) {
        if (!free(player)) add(player, copper);
    }

    /** Debit this purse alone, even in creative. Insufficient funds leave it untouched. */
    private static boolean remove(ServerPlayer player, long copper) {
        long have = balance(player);
        if (copper < 0 || have < copper) return false;
        player.setData(COPPER, have - copper);
        sync(player);
        return true;
    }

    /**
     * Pays a price in garnets from the purse, then from loose beads in the inventory; change goes back into the
     * purse. False, and nothing taken, when the player can't cover it. Free for a creative player.
     */
    public static boolean pay(ServerPlayer player, long copper) {
        if (copper <= 0 || free(player)) return true;
        long loose = looseValue(player.getInventory());
        if (balance(player) + loose < copper) return share(player,copper,loose);
        if (balance(player) < copper) {
            add(player, sweep(player.getInventory(), 0));
        }
        return remove(player, copper);
    }

    /** What one item of this stack is worth in garnets, or 0 for anything that isn't a bead or that the purse refuses. */
    public static long value(ItemStack stack) {
        if (stack.isEmpty() || refused(stack)) return 0;
        for (Kind k : Kind.values()) if (stack.is(k.tag)) return k.value;
        return 0;
    }

    /** What one item of a bead tag is worth in garnets, or 0 for a tag that isn't one of the four. */
    public static long value(TagKey<Item> tag) {
        for (Kind k : Kind.values()) if (k.tag.equals(tag)) return k.value;
        return 0;
    }

    /** The purse refuses this stack ({@link #refuse}), so no trader takes it as payment either (#506). */
    public static boolean refuses(ItemStack stack) {
        return !stack.isEmpty() && refused(stack);
    }

    /** The bead item for a kind: the first item in its tag, or empty when no mod fills it. */
    public static ItemStack coin(Kind kind, int count) {
        for (Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(kind.tag)) return new ItemStack(h, count);
        return ItemStack.EMPTY;
    }

    /** Each count followed by its bead icon, largest first. */
    public static String format(long copper) {
        return BeadText.format(copper);
    }

    /** Pay loose beads into the hotbar. Keep overflow and unavailable denominations in
     * the purse. Do not drop items or disturb held equipment, even with a full inventory. */
    public static void payInHand(ServerPlayer player,long garnets) {
        if (garnets<=0) return;
        var inv=player.getInventory();
        var kinds=Kind.values();
        long remaining=garnets;
        for (int n=kinds.length-1;n>=0 && remaining>0;n--) {
            Kind kind=kinds[n];
            if (remaining<kind.value) continue;
            var item=coin(kind,1);
            if (value(item)!=kind.value) continue;
            for (int pass=0;pass<2;pass++) {
                for (int i=0;i<Inventory.getSelectionSize() && remaining>=kind.value;i++) {
                    var stack=inv.getItem(i);
                    if (pass==0 ? !ItemStack.isSameItemSameComponents(item,stack) : !stack.isEmpty()) continue;
                    int room=Math.min(item.getMaxStackSize(),inv.getMaxStackSize())-stack.getCount();
                    int give=(int)Math.min(room,remaining/kind.value);
                    if (give<=0) continue;
                    if (stack.isEmpty()) inv.setItem(i,item.copyWithCount(give));
                    else stack.grow(give);
                    remaining-=give*kind.value;
                }
            }
        }
        if (remaining<garnets) inv.setChanged();
        if (remaining>0) add(player,remaining);
    }

    /** An amount in garnets as the fewest bead stacks, largest first. */
    public static java.util.List<ItemStack> asCoins(long copper) {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        Coins.Purse p = Coins.split(copper);
        long[] counts = {p.garnet(), p.topaz(), p.sapphire(), p.diamond()};
        for (int i = 3; i >= 0; i--) {
            long n = counts[i];
            while (n > 0) {
                ItemStack s = coin(Kind.values()[i], 1);
                if (s.isEmpty()) break;
                int take = (int) Math.min(n, s.getMaxStackSize());
                s.setCount(take);
                out.add(s);
                n -= take;
            }
        }
        return out;
    }

    // ---- Events --------------------------------------------------------------------------------------------

    /** Beads picked up off the ground go into the purse, not a slot. */
    static void pickup(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isSpectator()) return;
        ItemEntity entity = event.getItemEntity();
        ItemStack stack = entity.getItem();
        long each = value(stack);
        if (each == 0 || entity.hasPickUpDelay() || !entity.isAlive()) return;
        event.setCanPickup(TriState.FALSE);
        int count = stack.getCount();
        player.take(entity, count);
        entity.discard();
        clink(player);
        add(player, each * count + com.cybersicilian.exile_core.skills.FeatLuck.penny(player));
    }

    /**
     * Shift-clicking these beads goes to the purse: they sit in a slot outside the player's own inventory (a chest,
     * a backpack, a crafting grid, a trade window's output) and can be taken. Either side, so the client skips
     * vanilla's move too.
     */
    public static boolean quickMovable(Player player, Slot slot) {
        return !player.isSpectator() && !(slot.container instanceof Inventory)
                && value(slot.getItem()) > 0 && slot.mayPickup(player);
    }

    /**
     * Takes the beads in a {@link #quickMovable} slot into the purse. A result slot (a trade that pays in beads)
     * refills after each take, so it repeats while beads keep coming, as vanilla's shift-click repeats a trade.
     */
    public static void quickMove(ServerPlayer player, Slot slot) {
        long found = 0;
        for (int i = 0; i < 64 && quickMovable(player, slot); i++) {
            ItemStack taken = slot.safeTake(slot.getItem().getCount(), Integer.MAX_VALUE, player);
            if (taken.isEmpty()) break;
            found += value(taken) * taken.getCount();
        }
        if (found <= 0) return;
        clink(player);
        add(player, found);
        player.containerMenu.broadcastChanges();
    }

    private static void clink(ServerPlayer player) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHAIN_STEP,
                SoundSource.PLAYERS, 0.4F, 1.6F + player.getRandom().nextFloat() * 0.3F);
    }

    /** On death, half the purse (rounded up) spills as beads with the rest of the drops. */
    static void drops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        long have = balance(player);
        long spill = (have + 1) / 2;
        if (spill <= 0) return;
        player.setData(COPPER, have - spill);
        if(com.cybersicilian.exile_core.skills.FeatLuck.keep(player,spill))return;
        for (ItemStack s : asCoins(spill)) {
            ItemEntity e = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), s);
            e.setDefaultPickUpDelay();
            event.getDrops().add(e);
        }
    }

    /** Loose beads in the main inventory (not the hotbar, where you hold beads to use them) go into the purse. */
    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % SWEEP_TICKS != 0) return;
        if (player.isSpectator()) return;
        long found = sweep(player.getInventory(), Inventory.getSelectionSize());
        if (found > 0) add(player, found);
    }

    /** Removes the beads in slots {@code from} up to the end of the main inventory and returns their value. */
    static long sweep(Inventory inv, int from) {
        long found = 0;
        for (int i = from; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            long each = value(s);
            if (each == 0) continue;
            found += each * s.getCount();
            inv.items.set(i, ItemStack.EMPTY);
        }
        if (found > 0) inv.setChanged();
        return found;
    }

    static long looseValue(Inventory inv) {
        long v = 0;
        for (ItemStack s : inv.items) v += value(s) * s.getCount();
        return v;
    }

    static void withdraw(ServerPlayer player, int kindIndex, int count) {
        if (kindIndex < 0 || kindIndex >= Kind.values().length || count <= 0) return;
        Kind kind = Kind.values()[kindIndex];
        AbstractContainerMenu menu = player.containerMenu;
        ItemStack carried = menu.getCarried();
        ItemStack coin = coin(kind, 1);
        if (coin.isEmpty()) return;
        if (!carried.isEmpty() && !ItemStack.isSameItemSameComponents(carried, coin)) return;
        int room = coin.getMaxStackSize() - carried.getCount();
        int n = (int) Math.min(Math.min(count, room), balance(player) / kind.value);
        if (n <= 0 || !remove(player, n * kind.value)) return;
        if (carried.isEmpty()) {
            coin.setCount(n);
            menu.setCarried(coin);
        } else {
            carried.grow(n);
        }
        menu.broadcastChanges();
    }

    static void depositCarried(ServerPlayer player) {
        AbstractContainerMenu menu = player.containerMenu;
        ItemStack carried = menu.getCarried();
        long each = value(carried);
        if (each == 0) return;
        long v = each * carried.getCount();
        menu.setCarried(ItemStack.EMPTY);
        menu.broadcastChanges();
        add(player, v);
    }

    static void sync(Player player) {
        if (player instanceof ServerPlayer sp) ToClient.send(sp, new Sync(balance(sp)));
    }

    /** What the client knows of its own purse. */
    public static final class ClientState {
        private static volatile long copper;

        private ClientState() {}

        public static long copper() { return copper; }

        static void set(long value) { copper = value; }
    }
}
