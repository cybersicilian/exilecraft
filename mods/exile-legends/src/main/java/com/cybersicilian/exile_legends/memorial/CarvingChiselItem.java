package com.cybersicilian.exile_legends.memorial;

import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.hooks.PlaceNames;
import com.cybersicilian.exile_legends.world.ChronicleData;
import com.cybersicilian.exile_legends.world.ChronicleTemplates;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * The carving chisel. On a blank memorial, each use shows the next of the {@link MemorialCycle#CHOICES} Chronicle
 * entries nearest it, on the action bar; a sneak-use carves the one shown, for good. On a carved memorial it reads
 * the carving back.
 */
public class CarvingChiselItem extends Item {
    public CarvingChiselItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        if (!(context.getLevel().getBlockEntity(pos) instanceof MemorialBlockEntity memorial)) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        if (memorial.carved()) {
            player.displayClientMessage(Component.translatable("block.exile_legends.memorial.reads",
                    memorial.text(), memorial.carver()), true);
            return InteractionResult.CONSUME;
        }
        Chronicle chronicle = ChronicleData.get(level.getServer()).chronicle;
        List<Chronicle.Entry> near = chronicle.near(level.dimension().location().toString(), pos.getX(), pos.getZ(),
                MemorialCycle.RADIUS, MemorialCycle.CHOICES);
        if (near.isEmpty()) {
            player.displayClientMessage(Component.translatable("item.exile_legends.carving_chisel.nothing"), true);
            return InteractionResult.CONSUME;
        }
        List<Long> ids = near.stream().map(Chronicle.Entry::id).toList();

        if (player.isSecondaryUseActive()) {
            if (!MemorialCycle.canCarve(ids, memorial.shown())) {
                player.displayClientMessage(Component.translatable("item.exile_legends.carving_chisel.choose"), true);
                return InteractionResult.CONSUME;
            }
            Optional<Chronicle.Entry> entry = chronicle.byId(memorial.shown());
            if (entry.isEmpty()) return InteractionResult.CONSUME;
            String line = ChronicleTemplates.INSTANCE.render(entry.get());
            memorial.carve(entry.get().id(), line, player.getName().getString());
            context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
            level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.8F, 1.2F);
            player.displayClientMessage(Component.translatable("item.exile_legends.carving_chisel.carved", line), true);
            ChronicleData.record(level, "memorial_carved", pos, Map.of("who", player.getName().getString(),
                    "where", PlaceNames.of(level, pos)), List.of(player.getUUID()), false);
            return InteractionResult.CONSUME;
        }

        long next = MemorialCycle.next(ids, memorial.shown());
        memorial.show(next);
        String line = chronicle.byId(next).map(ChronicleTemplates.INSTANCE::render).orElse("");
        level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.5F, 1.4F);
        player.displayClientMessage(Component.translatable("item.exile_legends.carving_chisel.shown",
                MemorialCycle.position(ids, next), ids.size(), line), true);
        return InteractionResult.CONSUME;
    }
}
