package com.cybersicilian.exile_core.explosive;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Thrown charges, after Terraria's spread (docs/explosives.md): thirteen charges ({@link ChargeKind}), each in three
 * casings ({@link Casing}) carried on the stack, the lit charge they become ({@link ThrownCharge}), and the bomb rabbit
 * (a powder bomb used on a grown rabbit, {@link BombRabbit}). Numbers are data ({@link ChargeTable}).
 */
public final class Explosives {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileCore.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    private static final int STACK = 16;

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Casing>> CASING = COMPONENTS.registerComponentType(
            "casing", b -> b.persistent(Casing.CODEC).networkSynchronized(Casing.STREAM_CODEC));
    public static final DeferredItem<SlowMatch> SLOW_MATCH =
            ITEMS.registerItem("slow_match", SlowMatch::new, new Item.Properties().durability(300));
    public static final Map<ChargeKind, DeferredItem<ChargeItem>> CHARGES = charges();
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownCharge>> THROWN_CHARGE = ENTITIES.register("thrown_charge",
            () -> EntityType.Builder.<ThrownCharge>of(ThrownCharge::new, MobCategory.MISC)
                    .sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(2).build("thrown_charge"));
    public static final DeferredHolder<EntityType<?>, EntityType<BombRabbit>> BOMB_RABBIT = ENTITIES.register("bomb_rabbit",
            () -> EntityType.Builder.<BombRabbit>of(BombRabbit::new, MobCategory.MISC)
                    .sized(0.4F, 0.5F).clientTrackingRange(8).build("bomb_rabbit"));

    private Explosives() {}

    private static Map<ChargeKind, DeferredItem<ChargeItem>> charges() {
        Map<ChargeKind, DeferredItem<ChargeItem>> out = new EnumMap<>(ChargeKind.class);
        for (ChargeKind k : ChargeKind.values()) {
            out.put(k, ITEMS.registerItem(k.id, p -> new ChargeItem(k, p), new Item.Properties().stacksTo(STACK)));
        }
        return Collections.unmodifiableMap(out);
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(BOMB_RABBIT.get(), Rabbit.createAttributes().build()));
        modBus.addListener(Explosives::tab);
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() ->
                CHARGES.values().forEach(i -> DispenserBlock.registerProjectileBehavior(i.get()))));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(ChargeTable.LISTENER));
        NeoForge.EVENT_BUS.addListener(Explosives::strap);
        Lingering.init();
        Defusing.init();
        BlackPowder.init(modBus);   // powder mixed by ratio, its grade on the charge (#986)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.explosive.client.ExplosivesClient.init(modBus);
    }

    /** A charge of this kind in this casing. */
    public static ItemStack stack(ChargeKind kind, Casing casing) {
        ItemStack stack = new ItemStack(CHARGES.get(kind).get());
        if (casing != Casing.PLAIN) stack.set(CASING.get(), casing);
        return stack;
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.REDSTONE_BLOCKS) return;
        event.accept(SLOW_MATCH);
        for (ChargeKind k : ChargeKind.values()) {
            for (Casing c : Casing.values()) event.accept(stack(k, c));
        }
    }

    /**
     * A powder bomb used on a grown rabbit straps it on, lit: the rabbit becomes a {@link BombRabbit}. An empty hand on
     * a bomb rabbit takes the bomb off again ({@link Defusing#unstrap}).
     */
    private static void strap(PlayerInteractEvent.EntityInteract e) {
        if (e.getTarget() instanceof BombRabbit lit && e.getItemStack().isEmpty() && e.getHand() == InteractionHand.MAIN_HAND) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
            if (e.getEntity() instanceof ServerPlayer p) Defusing.unstrap(lit, p);
            return;
        }
        if (!(e.getTarget() instanceof Rabbit rabbit) || rabbit instanceof BombRabbit || rabbit.isBaby()) return;
        ItemStack held = e.getItemStack();
        if (!held.is(CHARGES.get(ChargeKind.POWDER_BOMB).get())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BombRabbit bomb = BOMB_RABBIT.get().create(level);
        if (bomb == null) return;
        bomb.moveTo(rabbit.getX(), rabbit.getY(), rabbit.getZ(), rabbit.getYRot(), rabbit.getXRot());
        bomb.setVariant(rabbit.getVariant());
        bomb.strappedBy(e.getEntity().getUUID());
        if (rabbit.hasCustomName()) bomb.setCustomName(rabbit.getCustomName());
        rabbit.discard();
        level.addFreshEntity(bomb);
        level.playSound(null, bomb, SoundEvents.TNT_PRIMED, SoundSource.NEUTRAL, 1.0F, 1.2F);
        held.consume(1, e.getEntity());
    }
}
