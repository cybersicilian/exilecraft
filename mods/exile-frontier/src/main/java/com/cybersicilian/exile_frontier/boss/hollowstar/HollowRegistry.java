package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Hollow Star's own registers (#3200): the Nullium its opened faces lie as (the petals and their lit seams), its
 * adds (the Hollow motes), and the Dark Realm's arena rules ({@link DarkRealmArena}: placed blocks crumble, rubble
 * can't be broken). Kept here so the Frontier's main registry does not grow; the Star and its hoard stars stay in
 * {@code FrontierRegistries}.
 */
public final class HollowRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** Nullium: the Star's shell, laid as the floor of its opened faces. It can't be broken, it drops nothing and it
     * has no item (the material is its drop, Exile Tinkers'); the fight lays it and takes it up. */
    public static final DeferredBlock<Block> NULLIUM = BLOCKS.registerSimpleBlock("nullium",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3_600_000.0F).noLootTable()
                    .sound(SoundType.NETHERITE_BLOCK).pushReaction(PushReaction.BLOCK));
    /** A Nullium seam: the hoard's light through a petal's joints (light 9), blazing its force's colour at a gaze. */
    public static final DeferredBlock<Block> NULLIUM_SEAM = BLOCKS.registerSimpleBlock("nullium_seam",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(-1.0F, 3_600_000.0F).noLootTable()
                    .sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 9).pushReaction(PushReaction.BLOCK));

    /** A Hollow mote: a dark core that hunts whoever carries a star (docs/bosses/20-hollow-star.md, Adds). */
    public static final DeferredHolder<EntityType<?>, EntityType<HollowMoteEntity>> HOLLOW_MOTE = ENTITIES.register("hollow_mote",
            () -> EntityType.Builder.<HollowMoteEntity>of(HollowMoteEntity::new, MobCategory.MISC)
                    .sized(0.6F, 0.6F).fireImmune().noSave().clientTrackingRange(10).updateInterval(2)
                    .build(ExileFrontier.MOD_ID + ":hollow_mote"));

    /** The Dark Realm's dimension id, for the client (which must not load {@link HollowRift}'s server classes). */
    public static final net.minecraft.resources.ResourceLocation DARK_REALM = ExileFrontier.id("dark_realm");

    private HollowRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        NeoForge.EVENT_BUS.addListener(DarkRealmArena::onPlace);
        NeoForge.EVENT_BUS.addListener(DarkRealmArena::onBreak);
        NeoForge.EVENT_BUS.addListener(DarkRealmArena::onDetonate);
        NeoForge.EVENT_BUS.addListener(HollowKeys::onServerTick);
        NeoForge.EVENT_BUS.addListener(HollowNet::loggedIn);
        HollowRift.register(); // the Cannon's rift, the arrival on the Landing and the way home (#3454)
    }
}
