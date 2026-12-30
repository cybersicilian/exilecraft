package com.cybersicilian.exile_core.hunt;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.hunt.HuntTally;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Hunt trophies, Terraria's banners reshaped (#299; docs/inspiration/2026-11-29-games-and-mods.md, "Hunt trophies").
 * Every 50th kill of a species drops its trophy to the killer: a head where one exists (vanilla's five skulls, then
 * Just Mob Heads for the other vanilla mobs), otherwise a hunt banner drawn from the species' spawn egg
 * ({@link HuntBanners}). Either way the trophy is a vanilla block item carrying the {@link #TROPHY} component, and the
 * placed block entity keeps it, so heads and banners are one kind of thing to the ward (Exile Commons), the furniture
 * table and the museum. Bosses ({@code #c:bosses}, through {@code exile_core:hunt/no_trophy}) earn none.
 */
public final class HuntTrophies {
    private HuntTrophies() {}

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    /** The species a trophy stands for, an entity type id. On the item, and kept by the block entity once mounted. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> TROPHY =
            COMPONENTS.registerComponentType("trophy",
                    b -> b.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));
    /** The scored quality of a hunt trophy (#1818, {@code hunting.trophy_score}); kept on the item and block entity. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> TROPHY_SCORE =
            COMPONENTS.registerComponentType("trophy_score",
                    b -> b.persistent(Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    private static final Codec<HuntTally> TALLY_CODEC =
            Codec.unboundedMap(Codec.STRING, Codec.INT).xmap(HuntTally::of, HuntTally::counts);
    /** Each player's kills per species; kept through death. */
    public static final Supplier<AttachmentType<HuntTally>> KILLS = ATTACHMENTS.register("hunt_kills",
            () -> AttachmentType.builder(HuntTally::new).serialize(TALLY_CODEC).copyOnDeath().build());

    /** Species that never earn a trophy: bosses (their trophies are their own) and anything a pack lists. */
    public static final TagKey<EntityType<?>> NO_TROPHY = TagKey.create(Registries.ENTITY_TYPE, id("hunt/no_trophy"));
    /**
     * Trophy blocks that never ward (#1236): a pelt rug is a trophy to the furniture table and the museum, but the ward
     * stays the 50th kill's.
     */
    public static final TagKey<Block> NO_WARD = TagKey.create(Registries.BLOCK, id("hunt/no_ward"));
    /** Blocks that hold a trophy on show, mounting it like a placed head or banner (#367; {@link TrophyStands}). */
    public static final TagKey<Block> STANDS = TagKey.create(Registries.BLOCK, id("hunt/trophy_stands"));
    /** The hunt banner's charge: a beast's skull over crossed spears (data/exile_core/banner_pattern/hunt_trophy.json). */
    public static final ResourceKey<BannerPattern> PATTERN = ResourceKey.create(Registries.BANNER_PATTERN, id("hunt_trophy"));
    /** The furniture-table row every mounted trophy scores as (data/exile_core/exile/furniture/hunt.json). */
    public static final ResourceLocation FURNITURE_ROW = id("hunt_trophy");

    private static final Map<EntityType<?>, Item> VANILLA_SKULLS = Map.of(
            EntityType.ZOMBIE, Items.ZOMBIE_HEAD, EntityType.SKELETON, Items.SKELETON_SKULL,
            EntityType.CREEPER, Items.CREEPER_HEAD, EntityType.PIGLIN, Items.PIGLIN_HEAD,
            EntityType.WITHER_SKELETON, Items.WITHER_SKELETON_SKULL);

    /** The one call from ExileCore's constructor. */
    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.register(new HuntEvents());
        com.cybersicilian.exile_core.hunt.pelt.Pelts.init(modBus);
    }

    /** Whether kills of this species count toward trophies: creatures and monsters, never bosses or players. */
    public static boolean earnsTrophies(EntityType<?> type) {
        return type != EntityType.PLAYER && type.getCategory() != MobCategory.MISC && !type.is(NO_TROPHY);
    }

    public static Optional<ResourceLocation> species(ItemStack stack) {
        return Optional.ofNullable(stack.get(TROPHY.get()));
    }

    public static Optional<ResourceLocation> species(@Nullable BlockEntity be) {
        return be == null ? Optional.empty() : Optional.ofNullable(be.components().get(TROPHY.get()));
    }

    /** The recorded trophy score on an item stack, or 0 when unscored. */
    public static int score(ItemStack stack) {
        Integer v = stack.get(TROPHY_SCORE.get());
        return v == null ? 0 : v;
    }

    /** The recorded trophy score on a mounted block entity, or 0 when unscored. */
    public static int score(@Nullable BlockEntity be) {
        if (be == null) return 0;
        Integer v = be.components().get(TROPHY_SCORE.get());
        return v == null ? 0 : v;
    }

    /** Whether a trophy in this block keeps its species from spawning in town (most do; see {@link #NO_WARD}). */
    public static boolean wards(BlockState state) {
        return !state.is(NO_WARD);
    }

    /** The species of the trophy mounted at {@code pos}, if a trophy hangs there or a stand there holds one. */
    public static Optional<ResourceLocation> mountedAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasBlockEntity()) return Optional.empty();
        BlockEntity be = level.getBlockEntity(pos);
        Optional<ResourceLocation> own = species(be);
        if (own.isPresent() || be == null || !state.is(STANDS)) return own;
        return species(TrophyStands.held(be));
    }

    /**
     * Whether the trophy mounted at {@code pos} wards its town: not when the block, or the trophy a stand holds, is a
     * {@link #NO_WARD} block (a pelt rug on a pedestal still only exhibits).
     */
    public static boolean wardsAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!wards(state)) return false;
        if (!state.is(STANDS)) return true;
        BlockEntity be = level.getBlockEntity(pos);
        return be == null || !(TrophyStands.held(be).getItem() instanceof BlockItem b) || wards(b.getBlock().defaultBlockState());
    }

    /** The trophy for a killed creature, stamped with its species and computed score. */
    public static ItemStack trophyFor(LivingEntity victim) {
        return trophyFor(victim, 0);
    }

    /** The trophy for a killed creature at a given species kill count, stamped with species and score. */
    public static ItemStack trophyFor(LivingEntity victim, int kills) {
        ItemStack stack = head(victim);
        if (stack.isEmpty()) stack = HuntBanners.banner(victim.registryAccess(), victim.getType());
        stack.set(TROPHY.get(), BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()));
        stack.set(TROPHY_SCORE.get(), com.cybersicilian.exile_core.skills.HuntingPerks.trophyScore(victim, kills));
        return stack;
    }

    private static ItemStack head(LivingEntity victim) {
        Item skull = VANILLA_SKULLS.get(victim.getType());
        if (skull != null) return new ItemStack(skull);
        return ModList.get().isLoaded("justmobheads") ? MobHeadsCompat.head(victim) : ItemStack.EMPTY;
    }

    /**
     * Counts a player's kill. On every 50th kill of the species (or earlier when dressed with a knife under
     * {@code hunting.mount}), its scored trophy drops at the body, for the killer alone to pick up, and a cue shows
     * the trophy. Returns the dropped trophy, or null when this kill earned none.
     */
    @Nullable
    public static ItemEntity recordKill(ServerPlayer player, LivingEntity victim) {
        HuntTally tally = player.getData(KILLS);
        String species = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString();
        int kills = tally.add(species);
        boolean champion = com.cybersicilian.exile_core.skills.HuntingPerks.isLegendaryQuarry(victim);
        if (champion) {
            com.cybersicilian.exile_core.data.ExileXp.awardFirst(player, com.cybersicilian.exile.rules.Skill.HUNTING,
                    12.0, "legendary:" + species);
        }
        if (!champion && !HuntTally.earnsTrophy(kills) && !com.cybersicilian.exile_core.skills.HuntingPerks.mounts(player, victim)) {
            return null;
        }
        ItemEntity drop = victim.spawnAtLocation(trophyFor(victim, champion ? Math.max(kills,50) : kills));
        if (drop != null) {
            drop.setTarget(player.getUUID());
            drop.setExtendedLifetime();
            Cue.show(player, victim.blockPosition(), drop.getItem());
            Cue.done(player.serverLevel(), victim.blockPosition());
        }
        return drop;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
    }
}
