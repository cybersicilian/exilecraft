package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.BestiaryBook;
import com.cybersicilian.exile_core.bestiary.CritterCatch;
import com.cybersicilian.exile_core.critters.client.CritterNetClient;
import java.util.UUID;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The butterfly net catches every critter (Ian, 2026-12-02: "The butterfly net should work with all critters"). Bok's
 * net only knows its own butterflies; swung at anything else it is a stick. Here an empty net in
 * {@code #exile_core:critter_nets} swung at a living critter (a bestiary page of kind critter, so the same 300-odd the
 * book calls critters) lets the net's own catch go first, and if it passes, takes the critter whole into a
 * {@link NettedCritterItem}: the net, full, holding the creature as it was. A plain net can't hold a creature that
 * doesn't burn (a small magma cube, a lava moth): it burns, as Bok's net does on a lava moth, and a net in
 * {@code #exile_core:fireproof_critter_nets} is the answer. Someone else's tamed critter can't be netted. Every catch
 * is a bestiary study through {@link CritterCatch}.
 */
public final class CritterNet {
    /** Empty nets that catch any critter on a swing. */
    public static final TagKey<Item> NETS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "critter_nets"));
    /** Nets that hold a creature that doesn't burn. */
    public static final TagKey<Item> FIREPROOF_NETS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "fireproof_critter_nets"));
    /** What a plain net becomes when it touches a fiery critter: Bok's burnt net, when Bok's is loaded. */
    static final ResourceLocation BURNT_NET = ResourceLocation.fromNamespaceAndPath("butterflies", "butterfly_net_burnt");
    /** How far ahead of the player a released critter is set down, as Bok's nets do. */
    static final double RELEASE_REACH = 1.5;

    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<NettedCritterItem.Netted>> NETTED =
            COMPONENTS.registerComponentType("netted_critter",
                    b -> b.persistent(NettedCritterItem.Netted.CODEC).networkSynchronized(NettedCritterItem.Netted.STREAM));
    public static final DeferredItem<NettedCritterItem> NETTED_CRITTER = ITEMS.registerItem("netted_critter",
            NettedCritterItem::new, new Item.Properties().stacksTo(1));

    private CritterNet() {}

    static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        SpecimenCase.init(modBus);
        NeoForge.EVENT_BUS.addListener(CritterNet::onAttack);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(CritterNetGameTest.class));
        if (FMLEnvironment.dist == Dist.CLIENT) CritterNetClient.init(modBus);
    }

    /** A swing of an empty net at a critter: the net's own catch first, then Core's. Never a blow either way. */
    static void onAttack(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getTarget() instanceof LivingEntity target)) return;
        ItemStack net = p.getMainHandItem();
        if (!net.is(NETS) || !catchable(p, target)) return;
        e.setCanceled(true);   // also keeps the vanilla path from calling the net's own catch a second time
        if (!(p instanceof FakePlayer)) CritterCatch.watch(p, target);   // before anything takes it: a catch is a study
        // A lava moth can burn the net. Bok's reports the swing handled even when the moth flies away.
        boolean nativeCatch = net.getItem().onLeftClickEntity(net, p, target);
        boolean handled = nativeCatch || take(p, net, target);
        if (handled && target.getRemovalReason() == Entity.RemovalReason.DISCARDED && !target.isDeadOrDying()) {
            if (nativeCatch) NetSweep.sweep(p, target);
            com.cybersicilian.exile_core.event.SkillActs.netted(p, target);
        } else CritterCatch.forget(target);
    }

    /** A critter by the bestiary's word, alive, and nobody else's pet. */
    public static boolean catchable(Player player, LivingEntity target) {
        if (target instanceof Player || !target.isAlive()) return false;
        if (target instanceof OwnableEntity pet && pet.getOwnerUUID() != null && !pet.getOwnerUUID().equals(player.getUUID())) return false;
        return isCritter(target.getType());
    }

    public static boolean isCritter(EntityType<?> type) {
        return BestiaryBook.of(BuiltInRegistries.ENTITY_TYPE.getKey(type)).map(p -> p.kind() == BestiaryEntry.Kind.CRITTER).orElse(false);
    }

    /**
     * Takes the critter into the net in the player's main hand: true if caught. A plain net on a creature that
     * doesn't burn burns instead (Bok's burnt net, if there is one) and catches nothing.
     */
    public static boolean take(Player player, ItemStack net, LivingEntity critter) {
        if (critter.fireImmune() && !net.is(FIREPROOF_NETS)) {
            BuiltInRegistries.ITEM.getOptional(BURNT_NET).ifPresent(burnt -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(burnt)));
            player.level().playSound(null, critter.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6f, 1.2f);
            return false;
        }
        ItemStack full = bag(net, critter);
        if (full.isEmpty()) return false;
        if (player instanceof ServerPlayer p)
            com.cybersicilian.exile_core.skills.CollectionBook.capture(p,full,critter.blockPosition());
        player.setItemInHand(InteractionHand.MAIN_HAND, full);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 1f);
        Beats.beat(player, WorkBeat.NET, "field");   // the body's beat (#2884)
        NetSweep.sweep(player, critter);
        return true;
    }

    /**
     * Takes a critter off the world into one empty net: the full net, or empty if it couldn't be saved. The caller has
     * checked {@link #catchable} and the fire rule; {@code net} itself is left as it is.
     */
    public static ItemStack bag(ItemStack net, LivingEntity critter) {
        if (critter.isPassenger()) critter.stopRiding();
        critter.ejectPassengers();
        if (critter instanceof Leashable leashed && leashed.isLeashed()) leashed.dropLeash(true, true);
        CompoundTag saved = new CompoundTag();
        if (!critter.save(saved)) return ItemStack.EMPTY;
        ItemStack full = new ItemStack(NETTED_CRITTER.get());
        full.set(NETTED.get(), new NettedCritterItem.Netted(CustomData.of(saved), critter.getName(), net.copyWithCount(1)));
        com.cybersicilian.exile_core.skills.Diorama.habitat(critter,full);
        critter.discard();
        return full;
    }

    /**
     * Lets a netted critter go ahead of the player (at their feet if that spot is in a wall) and gives back the empty
     * net. With a catcher in the other hand (a jar, a cage, a water bucket) the critter is offered to it at once, so
     * a net catch goes straight into a terrarium; whatever won't take it is simply free.
     */
    public static boolean release(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        NettedCritterItem.Netted netted = stack.get(NETTED.get());
        if (netted == null) return false;
        ServerLevel level = player.serverLevel();
        Entity critter = EntityType.create(netted.entity().copyTag(), level).orElse(null);
        player.setItemInHand(hand, netted.net().copy());
        if (critter == null) return true;   // its mod is gone: the net is empty again
        if (level.getEntity(critter.getUUID()) != null) critter.setUUID(UUID.randomUUID());   // a copied stack
        Vec3 ahead = player.position().add(player.getLookAngle().normalize().scale(RELEASE_REACH)).add(0, 1, 0);
        critter.moveTo(ahead.x, ahead.y, ahead.z, player.getYRot() + 180f, 0f);
        if (!level.noCollision(critter)) critter.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot() + 180f, 0f);
        critter.setDeltaMovement(Vec3.ZERO);
        critter.fallDistance = 0;
        level.addFreshEntity(critter);
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack holder = player.getItemInHand(other);
        if (holder.is(CritterCatch.CATCHERS) && !holder.is(NETS) && !holder.is(NETTED_CRITTER.get())) {
            player.interactOn(critter, other);
            CritterCatch.forget(critter);   // it was studied when it was netted
        }
        return true;
    }

    /** Whether a netted critter's net is fireproof: the client's model picks the fireproof full net by it. */
    public static boolean fireproof(ItemStack stack) {
        NettedCritterItem.Netted netted = stack.get(NETTED.get());
        return netted != null && netted.net().is(FIREPROOF_NETS);
    }
}
