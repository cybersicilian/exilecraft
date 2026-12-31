package com.cybersicilian.exile_core.food.husbandry;

import com.cybersicilian.exile.rules.Husbandry;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Husbandry, first cut (#2357): milk, eggs and wool only on days the animal ate ({@link Husbandry}). An animal eats
 * when it takes its breeding food, at an Animal Feeding Trough (its SelfFeedGoal calls {@code setInLove(null)}) or from
 * a hand ({@code Animal.mobInteract} calls {@code setInLove(player)}); {@code AnimalAteMixin} records the day on the
 * {@link #LAST_FED} attachment. The gates: milking here (a {@link #PAILS} pail on an animal in {@link #MILKED}),
 * {@code ChickenLayMixin} and {@code DuckLayMixin} for eggs, {@code SheepRegrowMixin} and {@code WoolyCowRegrowMixin} for
 * wool, and a bowl on a mooshroom for stew. An unfed animal refuses the bucket with its
 * own call and a snort; a hen skips the egg; a sheep grazes without regrowing. Fed animals behave as vanilla.
 * {@link #init} is the one line ExileFood calls.
 */
public final class Livestock {
    private Livestock() {}

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    /** On an animal: the overworld day it last ate ({@link FoodStacks#today}); absent when it never has. */
    public static final Supplier<AttachmentType<Long>> LAST_FED = ATTACHMENTS.register("husbandry_fed",
            () -> AttachmentType.builder(() -> Husbandry.NEVER).serialize(Codec.LONG).build());

    /** {@code exile_core:milked_when_fed}: animals an empty bucket milks only when fed. */
    public static final TagKey<EntityType<?>> MILKED =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "milked_when_fed"));

    /** {@code exile_core:milking_pails}: the empty buckets that milk (vanilla's and Meadow's wooden one). */
    public static final TagKey<Item> PAILS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "milking_pails"));

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Livestock::onInteract);
        CoatBrushing.init(modBus);
    }

    /** Whether the animal last ate in a stable (house/RoomUses, 2026-12-09): it stays fed a day longer. */
    public static final Supplier<AttachmentType<Boolean>> STABLED = ATTACHMENTS.register("husbandry_stabled",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    /** The animal ate today (server side; the client never decides), in a stable or not: one room scan per meal. */
    public static void ate(Animal animal) {
        if (animal.level().isClientSide()) return;
        animal.setData(LAST_FED, Husbandry.ate(FoodStacks.today(animal.level())));
        animal.setData(STABLED, com.cybersicilian.exile_core.house.RoomUses.stabled(animal));
    }

    private static final TagKey<EntityType<?>> HERD = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "livestock"));

    /** Wild birds still nest on their own. Kept poultry use the same feeding record as milk and wool. */
    public static boolean mayNest(Animal bird) {
        return !bird.getType().is(HERD) || fed(bird);
    }

    public static boolean mayVisitCoop(Chicken hen) {
        return Husbandry.coopVisit(!hen.isBaby() && !hen.isChickenJockey(), fed(hen), hen.isInLove(), hen.eggTime);
    }

    /** Whether the animal is still fed today. Never true on the client, which has no copy of the attachment. */
    public static boolean fed(Animal animal) {
        if (animal.level().isClientSide() || !animal.hasData(LAST_FED)) return false;
        long days = animal.getData(STABLED) ? com.cybersicilian.exile_core.house.RoomUses.STABLE_FED_DAYS : Husbandry.FED_DAYS;
        return Husbandry.fed(animal.getData(LAST_FED), FoodStacks.today(animal.level()), days);
    }

    /**
     * Milking, at the lowest priority so claims and other guards cancel first. The client never guesses a milk bucket
     * (it cannot see the fed day): it swings and leaves it to the server, whose interact packet was already sent. The
     * server refuses an unfed animal; a fed one it milks itself (vanilla's or Meadow's {@code mobInteract}, unchanged)
     * and plays the milking sound to the milker, which vanilla leaves to the client's guess, only when it milked.
     */
    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Animal animal) || animal.isBaby()) return;
        ItemStack held = e.getItemStack();
        boolean stew = animal instanceof MushroomCow && held.is(Items.BOWL);   // mooshroom stew is milked too (#2461)
        if (!stew && !(held.is(PAILS) && animal.getType().is(MILKED))) return;
        e.setCanceled(true);
        if (e.getLevel().isClientSide()) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (!fed(animal)) {
            e.setCancellationResult(InteractionResult.CONSUME);
            refuse(animal);
            return;
        }
        Player player = e.getEntity();
        ItemStack before = held.copy();
        InteractionResult milked = animal.interact(player, e.getHand());
        e.setCancellationResult(milked);
        if (!milked.consumesAction() || !(player instanceof ServerPlayer sp)) return;
        CriteriaTriggers.PLAYER_INTERACTED_WITH_ENTITY.trigger(sp, before, animal);
        if (!stew) com.cybersicilian.exile_core.event.SkillActs.milked(sp, animal);   // the cancel hides it from SkillActs.onMilk
        if (!(sp instanceof FakePlayer)) sp.playNotifySound(stew ? SoundEvents.MOOSHROOM_MILK : milkSound(animal), SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    /** An unfed animal turns the bucket away: its own call and a snort at its muzzle. */
    static void refuse(Animal animal) {
        animal.playAmbientSound();
        if (!(animal.level() instanceof ServerLevel level)) return;
        Vec3 muzzle = animal.getEyePosition().add(animal.getLookAngle().scale(animal.getBbWidth() * 0.6));
        level.sendParticles(ParticleTypes.POOF, muzzle.x, muzzle.y - 0.1, muzzle.z, 4, 0.08, 0.04, 0.08, 0.01);
    }

    private static SoundEvent milkSound(Animal animal) {
        if (animal instanceof Goat goat) return goat.isScreamingGoat() ? SoundEvents.GOAT_SCREAMING_MILK : SoundEvents.GOAT_MILK;
        return SoundEvents.COW_MILK;
    }
}
