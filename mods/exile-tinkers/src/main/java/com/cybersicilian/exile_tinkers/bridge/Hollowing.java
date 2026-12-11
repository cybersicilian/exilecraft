package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile.rules.gear.HollowingRules.Outcome;
import com.cybersicilian.exile.rules.gear.HollowingRules.Table;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import dev.shadowsoffire.apotheosis.affix.Affix;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.AffixInstance;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Gear Hollowing (#3244; docs/progression/design-calls-endgame-1211.md § 1): an irreversible gamble on an
 * Apotheosis-affixed item, performed at any Haunt heart ({@code #exile_tinkers:haunt_hearts}, including
 * {@code exile_tinkers:haunt_heart}). Outcomes come from the data table ({@link HollowingTable}):
 * <ul>
 *   <li>{@link Outcome#OVERCAP}: pushes one affix to max cap and surges the item's stats past cap by {@code overcap_bonus}.</li>
 *   <li>{@link Outcome#ADD_SOCKET}: opens an extra gem socket (up to {@code max_sockets}, past the normal sigil cap).</li>
 *   <li>{@link Outcome#STRIP_AFFIX}: tears away one existing affix.</li>
 *   <li>{@link Outcome#SEALED}: hollows the item dry — no further changes ever (blocks even gem setting).</li>
 * </ul>
 * Every outcome marks the item Hollowed on {@link DataComponents#CUSTOM_DATA} under {@value #KEY}, so it can never be
 * hollowed twice or reworked at the vise, and the result is shown on the item's tooltip ({@code HollowingTooltips}).
 */
public final class Hollowing {
    public static final String KEY = "exile_tinkers:hollowed";
    private static final String SURGE_PREFIX = "hollowed_surge_";

    /** Blocks that act as a Haunt's heart for Hollowing ({@code #exile_tinkers:haunt_hearts}). */
    public static final TagKey<Block> HAUNT_HEARTS =
            TagKey.create(Registries.BLOCK, ExileTinkers.id("haunt_hearts"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileTinkers.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);

    public static final DeferredBlock<Block> HAUNT_HEART = BLOCKS.registerBlock("haunt_heart", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(6.0f, 1200.0f)
                    .sound(SoundType.AMETHYST).lightLevel(s -> 9).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> HAUNT_HEART_ITEM = ITEMS.registerSimpleBlockItem(HAUNT_HEART);

    public record Result(boolean ok, Outcome outcome, String detail, Why why) {
        static Result done(Outcome outcome, String detail) { return new Result(true, outcome, detail, null); }
        static Result fail(Why why) { return new Result(false, null, "", why); }
    }

    private Hollowing() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(HAUNT_HEART_ITEM);
        });
        NeoForge.EVENT_BUS.addListener(HollowingTable::addReloadListener);
        NeoForge.EVENT_BUS.addListener(Hollowing::onUseHeart);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, Hollowing::onAttributes);
    }

    /** Whether {@code stack} has already been Hollowed (irreversible; cannot be hollowed or reworked again). */
    public static boolean isHollowed(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CompoundTag root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return root.contains(KEY);
    }

    /** Whether {@code stack} rolled {@link Outcome#SEALED} (blocks even gem socketing — no further changes ever). */
    public static boolean isSealed(ItemStack stack) {
        return outcomeOf(stack).map(o -> o == Outcome.SEALED).orElse(false);
    }

    /** The recorded Hollowing outcome on {@code stack}, or empty if it has never been Hollowed. */
    public static Optional<Outcome> outcomeOf(ItemStack stack) {
        if (!isHollowed(stack)) return Optional.empty();
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
        return Outcome.byId(tag.getString("outcome"));
    }

    /** The affix id affected by {@link Outcome#OVERCAP} or {@link Outcome#STRIP_AFFIX}, or empty. */
    public static String affectedAffix(ItemStack stack) {
        if (!isHollowed(stack)) return "";
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY).getString("affix");
    }

    /** The fractional past-cap boost recorded by {@link Outcome#OVERCAP} (0 when not overcapped). */
    public static float overcapBonus(ItemStack stack) {
        if (!isHollowed(stack)) return 0f;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
        return Outcome.OVERCAP.id().equals(tag.getString("outcome")) ? tag.getFloat("bonus") : 0f;
    }

    /** Runs the irreversible Hollowing gamble on {@code stack} using the loaded data table. */
    public static Result hollow(ItemStack stack, RandomSource random) {
        Table table = HollowingTable.current();
        if (stack.isEmpty() || !AffixHelper.hasAffixes(stack)) return Result.fail(Why.WRONG_TOOL);
        if (isHollowed(stack)) return Result.fail(Why.DONE);
        int sockets = SocketHelper.getSockets(stack);
        Outcome rolled = table.roll(random.nextDouble(), !AffixHelper.getAffixes(stack).isEmpty(), sockets);
        return hollowWithOutcome(stack, rolled, random);
    }

    /** Runs Hollowing with an explicit {@code outcome} (for deterministic tests and internal dispatch). */
    public static Result hollowWithOutcome(ItemStack stack, Outcome outcome, RandomSource random) {
        if (stack.isEmpty() || !AffixHelper.hasAffixes(stack)) return Result.fail(Why.WRONG_TOOL);
        if (isHollowed(stack)) return Result.fail(Why.DONE);
        Table table = HollowingTable.current();
        Map<DynamicHolder<Affix>, AffixInstance> current = AffixHelper.getAffixes(stack);
        String affixId = "";
        float bonus = 0f;

        switch (outcome) {
            case OVERCAP -> {
                if (current.isEmpty()) return applyMark(stack, Outcome.SEALED, "", 0f);
                List<DynamicHolder<Affix>> keys = new ArrayList<>(current.keySet());
                DynamicHolder<Affix> pick = keys.get(random.nextInt(keys.size()));
                affixId = pick.getId().toString();
                bonus = table.overcapBonus();
                Map<DynamicHolder<Affix>, Float> updated = extractLevels(current);
                updated.put(pick, 1.0f);   // push the chosen affix to its maximum legal Apotheosis level
                writeAffixes(stack, updated);
            }
            case STRIP_AFFIX -> {
                if (current.isEmpty()) return applyMark(stack, Outcome.SEALED, "", 0f);
                List<DynamicHolder<Affix>> keys = new ArrayList<>(current.keySet());
                DynamicHolder<Affix> pick = keys.get(random.nextInt(keys.size()));
                affixId = pick.getId().toString();
                Map<DynamicHolder<Affix>, Float> updated = extractLevels(current);
                updated.remove(pick);
                writeAffixes(stack, updated);
            }
            case ADD_SOCKET -> SocketHelper.setSockets(stack, SocketHelper.getSockets(stack) + 1);
            case SEALED -> {}
        }
        return applyMark(stack, outcome, affixId, bonus);
    }

    private static Result applyMark(ItemStack stack, Outcome outcome, String affixId, float bonus) {
        CompoundTag root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag mark = new CompoundTag();
        mark.putString("outcome", outcome.id());
        if (!affixId.isEmpty()) mark.putString("affix", affixId);
        if (bonus > 0f) mark.putFloat("bonus", bonus);
        root.put(KEY, mark);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        return Result.done(outcome, affixId);
    }

    /** Right-clicking a Haunt heart holding an affixed item performs the irreversible Hollowing gamble. */
    private static void onUseHeart(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        BlockPos pos = event.getPos();
        if (!event.getLevel().getBlockState(pos).is(HAUNT_HEARTS)) return;
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) return;
        Result res = hollow(held, event.getLevel().getRandom());
        event.setCanceled(true);
        if (!res.ok()) {
            Cue.no(player, pos, res.why());
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                16, 0.35, 0.35, 0.35, 0.04);
        level.playSound(null, pos, res.outcome() == Outcome.STRIP_AFFIX || res.outcome() == Outcome.SEALED
                ? SoundEvents.RESPAWN_ANCHOR_DEPLETE.value() : SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.BLOCKS, 1.0f, res.outcome() == Outcome.OVERCAP ? 1.25f : 0.85f);
        Cue.done(level, pos);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Past-cap surge: scales positive attribute modifiers on an {@link Outcome#OVERCAP}-hollowed item by {@code bonus}. */
    private static void onAttributes(ItemAttributeModifierEvent event) {
        float bonus = overcapBonus(event.getItemStack());
        if (bonus <= 0f) return;
        List<ItemAttributeModifiers.Entry> snapshot = List.copyOf(event.getModifiers());
        int idx = 0;
        for (ItemAttributeModifiers.Entry entry : snapshot) {
            AttributeModifier mod = entry.modifier();
            if (mod.amount() <= 0.0 || mod.id().getPath().startsWith(SURGE_PREFIX)) continue;
            event.addModifier(entry.attribute(),
                    new AttributeModifier(ExileTinkers.id(SURGE_PREFIX + (idx++)), mod.amount() * bonus, mod.operation()),
                    entry.slot());
        }
    }

    // ---- Apotheosis ItemAffixes bridge (handles Apotheosis 8.x ItemAffixes component cleanly) ------------------

    private static Map<DynamicHolder<Affix>, Float> extractLevels(Map<DynamicHolder<Affix>, AffixInstance> map) {
        Map<DynamicHolder<Affix>, Float> out = new LinkedHashMap<>();
        for (Map.Entry<DynamicHolder<Affix>, AffixInstance> e : map.entrySet()) {
            out.put(e.getKey(), readLevel(e.getValue()));
        }
        return out;
    }

    private static float readLevel(AffixInstance inst) {
        try {
            Method m = inst.getClass().getMethod("level");
            Object v = m.invoke(inst);
            if (v instanceof Number n) return n.floatValue();
        } catch (ReflectiveOperationException ignored) {
        }
        return 0.5f;
    }

    private static void writeAffixes(ItemStack stack, Map<DynamicHolder<Affix>, Float> levels) {
        try {
            Class<?> itemAffixes = Class.forName("dev.shadowsoffire.apotheosis.affix.ItemAffixes");
            Class<?> builderClass = Class.forName("dev.shadowsoffire.apotheosis.affix.ItemAffixes$Builder");
            Object builder = builderClass.getDeclaredConstructor().newInstance();
            Method put = builderClass.getMethod("put", DynamicHolder.class, float.class);
            for (Map.Entry<DynamicHolder<Affix>, Float> e : levels.entrySet()) {
                put.invoke(builder, e.getKey(), e.getValue());
            }
            Object built = builderClass.getMethod("build").invoke(builder);
            Method setter = AffixHelper.class.getMethod("setAffixes", ItemStack.class, itemAffixes);
            setter.invoke(null, stack, built);
            return;
        } catch (ReflectiveOperationException ignored) {
        }
        try {
            Class<?> itemAffixes = Class.forName("dev.shadowsoffire.apotheosis.affix.ItemAffixes");
            Constructor<?> ctor = itemAffixes.getDeclaredConstructor(Map.class);
            ctor.setAccessible(true);
            Object built = ctor.newInstance(levels);
            Method setter = AffixHelper.class.getMethod("setAffixes", ItemStack.class, itemAffixes);
            setter.invoke(null, stack, built);
        } catch (ReflectiveOperationException ex) {
            ExileTinkers.LOGGER.warn("Could not write Hollowed affixes to {}: {}", stack.getItem(), ex.toString());
        }
    }
}
