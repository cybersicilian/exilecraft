package com.cybersicilian.exile_core.automata;

import com.cybersicilian.exile_core.event.EntityTicks;
import net.minecraft.world.entity.Mob;
import com.cybersicilian.exile.rules.automata.Automaton;
import com.cybersicilian.exile.rules.automata.Automaton.Duty;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.component.DataComponentType;

/**
 * Golem automata (Ian, 2026-11-29; docs/automata.md). A golem works only while a charged {@link ResonanceCell} sits
 * in the slot on its back (its chest equipment slot, so vanilla saves it, syncs it to clients and drops it). Each body
 * brings one {@link Duty}, read from three entity type tags, so data can add more golems:
 * {@code #exile_core:automata/carry} (the tuff golem), {@code /press} (the copper golem) and {@code /guard} (the iron
 * golem). Without a cell, a golem keeps its own mod's behaviour.
 *
 * <p>This class is the API other mods use: {@link #duty}, {@link #powered} and {@link #spend}. Exile Commons counts
 * powered guards toward a town's Safety through {@link #powered}.
 */
public final class Automata {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** R stored in a cell, 0 to {@link Automaton#CAPACITY}. Always present on a cell (default 0). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CHARGE =
            COMPONENTS.registerComponentType("resonance_charge",
                    b -> b.persistent(Codec.intRange(0, Automaton.CAPACITY)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Properties are built at registration (the component type exists by then). */
    public static final DeferredItem<ResonanceCell> RESONANCE_CELL = ITEMS.registerItem("resonance_cell",
            p -> new ResonanceCell(p.stacksTo(1).component(CHARGE.get(), 0)));

    private static final Map<Duty, TagKey<EntityType<?>>> TAGS = new EnumMap<>(Duty.class);

    static {
        for (Duty d : Duty.values()) {
            TAGS.put(d, TagKey.create(Registries.ENTITY_TYPE,
                    ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "automata/" + d.name().toLowerCase())));
        }
    }

    /** The slot the cell sits in: the golem's back. */
    public static final EquipmentSlot CELL_SLOT = EquipmentSlot.CHEST;

    private Automata() {}

    public static TagKey<EntityType<?>> tag(Duty duty) { return TAGS.get(duty); }

    /** The duty this entity's body brings, if it is a golem the pack knows. */
    public static Optional<Duty> duty(Entity e) {
        for (Duty d : Duty.values()) if (e.getType().is(TAGS.get(d))) return Optional.of(d);
        return Optional.empty();
    }

    public static boolean isCell(ItemStack s) { return s.is(RESONANCE_CELL.get()); }

    /** The cell in this golem's back slot, or empty. */
    public static ItemStack cell(LivingEntity e) {
        ItemStack s = e.getItemBySlot(CELL_SLOT);
        return isCell(s) ? s : ItemStack.EMPTY;
    }

    public static int charge(ItemStack cell) { return isCell(cell) ? cell.getOrDefault(CHARGE.get(), 0) : 0; }

    public static void setCharge(ItemStack cell, int r) {
        if (isCell(cell)) cell.set(CHARGE.get(), Automaton.clamp(r));
    }

    /** Whether this entity is a golem with a charged cell on its back and its duty enabled. */
    public static boolean powered(Entity e) {
        return e instanceof LivingEntity l && duty(e).isPresent() && charge(cell(l)) > 0
                && (!(e instanceof Mob mob) || !WorkOrders.held(mob, WorkOrders.Channel.DUTY));
    }

    /** Spends {@code r} from a golem's cell; returns whether it had any charge before. */
    public static boolean spend(LivingEntity golem, int r) {
        ItemStack cell = cell(golem);
        int had = charge(cell);
        if (had <= 0) return false;
        setCharge(cell, Automaton.spend(had, r));
        return true;
    }

    /** Called once from Exile Core's constructor. */
    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(RESONANCE_CELL.get());
        });
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(AutomataGameTest.class));
        IEventBus game = NeoForge.EVENT_BUS;
        game.register(new CellSlot());
        EntityTicks.server(Mob.class, AutomataWork::onTick);
        game.register(new NoVillagerGolems());
        game.register(new GolemPresses());
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.automata.client.AutomataClient.init(modBus);
    }
}
