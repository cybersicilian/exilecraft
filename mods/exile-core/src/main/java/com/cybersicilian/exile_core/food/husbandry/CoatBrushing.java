package com.cybersicilian.exile_core.food.husbandry;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.food.FoodStacks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Comb the loose coat of a fed adult once per husbandry day. Sheep keep their own shearing rules. */
final class CoatBrushing {
    private static final DataMapType<EntityType<?>, Item> COATS = DataMapType.builder(
                    ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "brushable_coats"),
                    Registries.ENTITY_TYPE, BuiltInRegistries.ITEM.byNameCodec())
            .synced(BuiltInRegistries.ITEM.byNameCodec(), false).build();
    static final String LAST = ExileCore.MODID + ":coat_brushed";

    private CoatBrushing() {}

    static void init(IEventBus modBus) {
        modBus.addListener(RegisterDataMapTypesEvent.class, event -> event.register(COATS));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CoatBrushing::onInteract);
    }

    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.isCanceled() || !event.getItemStack().is(Items.BRUSH)
                || !(event.getTarget() instanceof Animal animal) || !animal.isAlive() || animal.isBaby()
                || event.getEntity().isSpectator() || event.getEntity() instanceof FakePlayer) return;
        Item fibre = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(animal.getType()).getData(COATS);
        if (fibre == null || fibre == Items.AIR) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        if (event.getEntity() instanceof ServerPlayer player) brush(player, event.getHand(), animal, fibre);
    }

    private static void brush(ServerPlayer player, InteractionHand hand, Animal animal, Item fibre) {
        if (animal instanceof OwnableEntity pet && pet.getOwnerUUID() != null
                && !player.getUUID().equals(pet.getOwnerUUID())) {
            Cue.no(player, animal, Why.OWNED);
            return;
        }
        if (!Livestock.fed(animal)) {
            Livestock.refuse(animal);
            return;
        }
        long today = FoodStacks.today(animal.level());
        var coat = animal.getPersistentData();
        if (coat.contains(LAST) && coat.getLong(LAST) >= today) {
            Cue.no(player, animal, Why.TIME);
            return;
        }
        coat.putLong(LAST, today);
        ItemStack fur = new ItemStack(fibre, 2);
        player.getInventory().add(fur);
        if (!fur.isEmpty()) player.drop(fur, false);
        animal.level().playSound(null, animal, SoundEvents.ARMADILLO_BRUSH, SoundSource.NEUTRAL, 1, 1);
        Beats.beat(player, WorkBeat.BRUSH, "husbandry");
        player.getItemInHand(hand).hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        animal.gameEvent(GameEvent.ENTITY_INTERACT, player);
    }
}
