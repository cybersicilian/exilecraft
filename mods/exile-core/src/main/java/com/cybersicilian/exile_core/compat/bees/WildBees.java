package com.cybersicilian.exile_core.compat.bees;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ByName;
import java.lang.invoke.MethodHandle;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Vanilla bees join Complicated Bees' genome (#811): a wild vanilla bee is the common wild species. Scooped (the mod's
 * scoop used on it) it comes away as a princess and a drone of {@code complicated_bees:common}, each with the species'
 * genes, ready for a hive. The scoop is a critter catcher, so the catch is also a study of the bee's page (#414).
 * Complicated Bees is reached by name, as {@link BeeRooms} does.
 */
public final class WildBees {
    /** The species a vanilla bee is: Complicated Bees' own common wild bee. */
    public static final ResourceLocation SPECIES = ResourceLocation.fromNamespaceAndPath("complicated_bees", "common");
    private static final String CB = "com.accbdd.complicated_bees.";
    private static final MethodHandle SPECIES_OF = ByName.method(CB + "registry.SpeciesRegistration", "getFromResourceLocation", true,
            CB + "bees.Species", ResourceLocation.class);
    private static final MethodHandle DEFAULT_CHROMOSOME = ByName.method(CB + "bees.Species", "getDefaultChromosome", false,
            CB + "bees.Chromosome");
    private static final MethodHandle NEW_GENOME = ByName.constructor(CB + "bees.Genome", CB + "bees.Chromosome");
    private static final MethodHandle SET_GENOME = ByName.method(CB + "bees.GeneticHelper", "setGenome", true, ItemStack.class,
            ItemStack.class, CB + "bees.Genome");

    private WildBees() {}

    /** Called by ExileCompat when Complicated Bees is loaded. */
    public static void init(IEventBus game) {
        game.addListener(WildBees::onInteract);
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Bee bee) || !e.getItemStack().is(item("scoop"))) return;
        if (!(e.getEntity() instanceof ServerPlayer p)) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            return;
        }
        List<ItemStack> caught = scoop(bee);
        if (caught.isEmpty()) return;
        for (ItemStack s : caught) if (!p.getInventory().add(s)) p.drop(s, false);
        com.cybersicilian.exile_core.event.SkillActs.scooped(p, bee);   // Husbandry
        Beats.beat(p, WorkBeat.NET, "husbandry");
        e.getItemStack().hurtAndBreak(1, p, e.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    /**
     * Takes {@code bee} whole (discarded, so a catch, not a kill) and returns its princess and drone of {@link #SPECIES}
     * with the species' genes; empty when it is a baby or the mod's classes are missing, leaving the bee be.
     */
    public static List<ItemStack> scoop(Bee bee) {
        if (bee.isBaby() || SPECIES_OF == null || DEFAULT_CHROMOSOME == null || NEW_GENOME == null || SET_GENOME == null) return List.of();
        try {
            Object species = SPECIES_OF.invoke(SPECIES);
            if (species == null) return List.of();
            Object genome = NEW_GENOME.invoke(DEFAULT_CHROMOSOME.invoke(species));
            ItemStack princess = (ItemStack) SET_GENOME.invoke(new ItemStack(item("princess")), genome);
            ItemStack drone = (ItemStack) SET_GENOME.invoke(new ItemStack(item("drone")), genome);
            bee.level().playSound(null, bee.blockPosition(), SoundEvents.BEEHIVE_ENTER, SoundSource.NEUTRAL, 1f, 1f);
            bee.discard();
            return List.of(princess, drone);
        } catch (Throwable t) {
            ExileCore.LOGGER.warn("Scooping a vanilla bee failed: {}", t.toString());
            return List.of();
        }
    }

    private static Item item(String path) {
        Item i = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("complicated_bees", path));
        return i == null ? Items.AIR : i;
    }
}
