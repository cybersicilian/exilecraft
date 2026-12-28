package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.hints.GameplayDiscovery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The salt line (#1126): any salt in {@link #SALTS} sprinkled on the ground makes one; there is no salt line item, the
 * salt is the item (rule 7). Undead and spirits ({@link #WARDED}) won't path across it. Sprinkling trains Warding.
 */
public final class SaltLine {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredBlock<SaltLineBlock> BLOCK = BLOCKS.register("salt_line", () -> new SaltLineBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).noCollission().instabreak().noLootTable()
                    .sound(SoundType.SAND).pushReaction(PushReaction.DESTROY)));
    /** Salts that sprinkle into a line: {@code #c:dusts/salt} and Core's sea and rock salt. */
    public static final TagKey<Item> SALTS = TagKey.create(Registries.ITEM, id("salt_line_salts"));
    /** Mobs that won't cross a salt line: {@code #minecraft:undead} and {@code #c:spirit}. */
    public static final TagKey<EntityType<?>> WARDED = TagKey.create(Registries.ENTITY_TYPE, id("salt_warded"));
    static final double XP = 1.0;

    private SaltLine() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        NeoForge.EVENT_BUS.addListener(SaltLine::sprinkle);
        NeoForge.EVENT_BUS.addListener(SaltLine::ward);
    }

    /** After the clicked block had its say (a chest still opens), salt in hand sprinkles a line where it lands. */
    static void sprinkle(UseItemOnBlockEvent e) {
        if (e.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK || !e.getItemStack().is(SALTS)) return;
        Level level = e.getLevel();
        BlockPos at = level.getBlockState(e.getPos()).canBeReplaced() ? e.getPos() : e.getPos().relative(e.getFace());
        SaltLineBlock line = BLOCK.get();
        BlockState placed = line.joined(line.defaultBlockState(), level, at);
        if (!level.getBlockState(at).canBeReplaced() || !placed.canSurvive(level, at)) return;
        e.cancelWithResult(ItemInteractionResult.sidedSuccess(level.isClientSide));
        if (level.isClientSide) return;
        boolean laid = level.setBlockAndUpdate(at, placed);
        level.playSound(null, at, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.6f, 1.4f);
        Player p = e.getPlayer();
        if (laid) GameplayDiscovery.WARD.record(p);
        ItemStack held = e.getItemStack();
        if (p == null || !p.getAbilities().instabuild) held.shrink(1);
        if (p instanceof ServerPlayer sp) ExileXp.award(sp, Skill.WARDING, XP);
    }

    /** Warded mobs treat the line's path type as impassable from the moment they join a level. */
    static void ward(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof Mob mob && mob.getType().is(WARDED)) mob.setPathfindingMalus(SaltLineBlock.WARD, -1.0f);
    }
}
