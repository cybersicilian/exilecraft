package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.IdSet;
import com.cybersicilian.exile_core.inventory.CarriedSlots;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * What each character has met: every item they have carried, picked up or made, every fluid they have carried or stood
 * in, every effect they have had. The Ledger's recipes show only what is made of these ({@link Known}). Kept through
 * death and with the character; the server keeps it and tells the client.
 */
public final class Met {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    public static final Supplier<AttachmentType<IdSet>> THINGS =
            ATTACHMENTS.register("things_met", () -> AttachmentType.serializable(IdSet::new).copyOnDeath().build());

    private static final int EVERY = 20, AT_ONCE = 2000;

    private record Pending(IdSet owner, java.util.UUID character, List<String> additions) {}
    private static final java.util.Map<ServerPlayer, Pending> PENDING = new java.util.IdentityHashMap<>();

    private Met() {}

    /** Server to client: things met; {@code whole}: the first of all of them, else more of them. */
    public record Sync(boolean whole, List<String> ids) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "things_met"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Sync::whole,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Sync::ids, Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> flush());
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> PENDING.remove(e.getEntity()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> PENDING.clear());
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (m, ctx) -> ctx.enqueueWork(() -> Known.learn(m))));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> { if (e.getEntity() instanceof ServerPlayer p) sendAll(p); });
        // OnePattern registers first at LOWEST and clears the lost sleeper's attachments. Send the new body.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (PlayerEvent.PlayerRespawnEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) sendAll(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.ItemCraftedEvent e) -> { if (e.getEntity() instanceof ServerPlayer p) meet(p, e.getCrafting()); });
        NeoForge.EVENT_BUS.addListener((ItemEntityPickupEvent.Post e) -> { if (e.getPlayer() instanceof ServerPlayer p) meet(p, e.getOriginalStack()); });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && (p.tickCount + p.getId()) % EVERY == 0) look(p);
        });
    }

    private static void sendAll(ServerPlayer p) {
        PENDING.remove(p);
        List<String> all = List.copyOf(p.getData(THINGS).ids());
        ToClient.send(p, new Sync(true, all.subList(0, Math.min(AT_ONCE, all.size()))));
        for (int i = AT_ONCE; i < all.size(); i += AT_ONCE) ToClient.send(p, new Sync(false, all.subList(i, Math.min(i + AT_ONCE, all.size()))));
    }

    public static void meet(ServerPlayer p, ItemStack stack) { add(p, names(stack, new ArrayList<>())); }

    /** All they carry, the fluid they stand in and the effects they have. */
    private static void look(ServerPlayer p) {
        Set<String> ids = new LinkedHashSet<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) names(p.getInventory().getItem(i), ids);
        names(p.containerMenu.getCarried(), ids);
        if (p.containerMenu instanceof CarriedSlots menu) {
            for (Slot s : menu.carriedSlots()) if (s.container != p.getInventory()) names(s.getItem(), ids);
        }
        FluidState in = p.getInBlockState().getFluidState();
        if (!in.isEmpty()) ids.add(fluid(BuiltInRegistries.FLUID.getKey(in.getType()), in));
        p.getActiveEffects().forEach(e -> e.getEffect().unwrapKey().ifPresent(k -> ids.add("effect:" + k.location())));
        add(p, ids);
    }

    /** A flowing fluid is met as its source, which is what recipes name. */
    private static String fluid(ResourceLocation id, FluidState state) {
        return "fluid:" + (state.getType() instanceof net.minecraft.world.level.material.FlowingFluid f ? BuiltInRegistries.FLUID.getKey(f.getSource()) : id);
    }

    private static <C extends Collection<String>> C names(ItemStack stack, C to) {
        if (stack.isEmpty()) return to;
        to.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        FluidUtil.getFluidContained(stack).filter(f -> !f.isEmpty()).ifPresent(f -> to.add("fluid:" + BuiltInRegistries.FLUID.getKey(f.getFluid())));
        return to;
    }

    private static void add(ServerPlayer p, Collection<String> ids) {
        IdSet met = p.getData(THINGS);
        List<String> fresh = ids.stream().filter(id -> !met.has(id)).distinct().toList();
        if (fresh.isEmpty()) return;
        fresh.forEach(met::add);
        // Award immediately. Only the notification waits until the end of this tick.
        var character = com.cybersicilian.exile_core.character.Characters.id(p);
        Pending pending = PENDING.get(p);
        if (pending == null || pending.owner() != met || !pending.character().equals(character)) {
            pending = new Pending(met, character, new ArrayList<>());
            PENDING.put(p, pending);
        }
        pending.additions().addAll(fresh);
    }

    private static void flush() {
        if (PENDING.isEmpty()) return;
        PENDING.forEach((p, pending) -> {
            if (p.isRemoved() || pending.owner() != p.getData(THINGS)
                    || !pending.character().equals(com.cybersicilian.exile_core.character.Characters.id(p))) return;
            var ids = pending.additions();
            ids.removeIf(key -> !pending.owner().has(key));
            for (int i = 0; i < ids.size(); i += AT_ONCE)
                ToClient.send(p, new Sync(false, List.copyOf(ids.subList(i, Math.min(i + AT_ONCE, ids.size())))));
        });
        PENDING.clear();
    }
}
