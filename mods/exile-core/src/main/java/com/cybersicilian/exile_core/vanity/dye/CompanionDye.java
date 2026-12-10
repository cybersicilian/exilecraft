package com.cybersicilian.exile_core.vanity.dye;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * A dye on a companion or a mount (#1538), Terraria's pet and mount dyes: use a wearable dye vial on your tamed animal
 * (or a saddled mount) and the whole creature is drawn in it, its collar, saddle and armour too
 * ({@code mixin/vanity/CompanionDyeMixin}). A plain dye goes on the same way while sneaking, so a plain dye used
 * normally still colours a collar or a sheep. Sneak-use with an empty hand takes the dye back; a new one swaps the old
 * out; the dye drops when the creature dies. Never used up. Kept in the {@code exile_core:companion_dye} attachment
 * and sent to everyone who sees the creature.
 */
public final class CompanionDye {
    private CompanionDye() {}

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    public static final Supplier<AttachmentType<ItemStack>> DYE = ATTACHMENTS.register("companion_dye",
            () -> AttachmentType.builder(() -> ItemStack.EMPTY).serialize(ItemStack.OPTIONAL_CODEC).build());

    /** Server to client: the dye an entity is drawn in (empty: none). */
    public record Sync(int entity, ItemStack dye) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "companion_dye"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sync::entity, ItemStack.OPTIONAL_STREAM_CODEC, Sync::dye, Sync::new);

        @Override
        public Type<Sync> type() { return TYPE; }
    }

    /** Client: the dye heard for each entity id. */
    private static final Map<Integer, ItemStack> HEARD = new ConcurrentHashMap<>();

    static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (msg.dye().isEmpty()) HEARD.remove(msg.entity());
                    else HEARD.put(msg.entity(), msg.dye());
                })));
        NeoForge.EVENT_BUS.addListener(CompanionDye::onInteract);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getEntity() instanceof ServerPlayer viewer) {
                ItemStack dye = dyeOf(e.getTarget());
                if (!dye.isEmpty()) ToClient.send(viewer, new Sync(e.getTarget().getId(), dye));
            }
        });
        NeoForge.EVENT_BUS.addListener((EntityLeaveLevelEvent e) -> {
            if (e.getLevel().isClientSide()) HEARD.remove(e.getEntity().getId());
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent e) -> {
            LivingEntity dead = e.getEntity();
            ItemStack dye = dyeOf(dead);
            if (dead.level().isClientSide || dye.isEmpty() || dead instanceof Player) return;
            dead.setData(DYE.get(), ItemStack.EMPTY);
            dead.spawnAtLocation(dye);
        });
    }

    /** Server: the dye on {@code e}, or empty. */
    public static ItemStack dyeOf(Entity e) {
        return e.hasData(DYE.get()) ? e.getData(DYE.get()) : ItemStack.EMPTY;
    }

    /** Client: the dye {@code e} is drawn in, or empty. */
    public static ItemStack shown(Entity e) { return HEARD.getOrDefault(e.getId(), ItemStack.EMPTY); }

    /** Whether {@code p} may dye {@code e}: their own tamed animal, or a saddled mount. */
    static boolean companion(Player p, Entity e) {
        if (e instanceof Player) return false;
        if (e instanceof OwnableEntity o) return p.getUUID().equals(o.getOwnerUUID());
        return e instanceof Saddleable s && s.isSaddled();
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        Player p = e.getEntity();
        Entity target = e.getTarget();
        ItemStack held = e.getItemStack();
        if (!companion(p, target)) return;
        boolean client = p.level().isClientSide;
        ItemStack old = client ? shown(target) : dyeOf(target);
        boolean putOn = held.is(Dyes.WEARABLE_DYE.get()) || p.isShiftKeyDown() && !held.isEmpty() && Dyes.fits(held);
        boolean takeOff = p.isShiftKeyDown() && held.isEmpty() && !old.isEmpty();
        if (!putOn && !takeOff) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(client));
        if (client) return;
        ItemStack dye = putOn ? held.copyWithCount(1) : ItemStack.EMPTY;
        if (putOn && !p.getAbilities().instabuild) held.shrink(1);
        set(target, dye);
        if (!old.isEmpty()) p.getInventory().placeItemBackInInventory(old);
        p.level().playSound(null, target.blockPosition(), SoundEvents.DYE_USE, SoundSource.PLAYERS, 0.8F, putOn ? 1.0F : 0.8F);
    }

    /** Server: puts {@code dye} on {@code e} (empty: takes it off) and tells everyone who sees it. */
    public static void set(Entity e, ItemStack dye) {
        e.setData(DYE.get(), dye);
        PacketDistributor.sendToPlayersTrackingEntity(e, new Sync(e.getId(), dye));
    }
}
