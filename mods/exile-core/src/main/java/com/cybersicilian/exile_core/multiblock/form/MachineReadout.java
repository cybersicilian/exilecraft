package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.compat.Diagnose;
import com.cybersicilian.exile_core.cue.Tells;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Supplemental look-at slip. No held-item or block interactions, packets, ticks or world searches. */
public final class MachineReadout {
    private MachineReadout() {}

    public static List<Tells.Slip> at(ServerPlayer player,BlockHitResult hit,int room) {
        if (room<=0 || player instanceof FakePlayer || !player.isAlive() || player.isSpectator() || !player.isShiftKeyDown())
            return List.of();
        var level=player.serverLevel();
        var pos=hit.getBlockPos();
        if (!level.hasChunkAt(pos) || !player.canInteractWithBlock(pos,0)) return List.of();
        var block=level.getBlockState(pos).getBlock();
        var id=BuiltInRegistries.BLOCK.getKey(block);
        boolean create="create".equals(id.getNamespace());
        if (!create && !EquipmentInstruments.supports(id.getNamespace())) return List.of();
        if (!Diagnose.reads(player) || !ControllerRights.permits(player,pos,ControllerRights.Action.READ)) return List.of();
        var owner=level.getBlockEntity(pos);
        if (owner!=null && (owner.isRemoved() || owner.getLevel()!=level || !pos.equals(owner.getBlockPos())
                || owner.getBlockState()!=level.getBlockState(pos))) return List.of();
        String reading;
        try {
            reading=create ? com.cybersicilian.exile_core.compat.create.CreateReadout.instrument(level,pos,owner)
                    : EquipmentInstruments.read(level,pos,hit.getDirection(),id,owner);
        } catch (RuntimeException | LinkageError unavailable) {
            return List.of();
        }
        if (reading==null || reading.isBlank()) return List.of();
        return lines(reading,block.asItem(),room);
    }

    static List<Tells.Slip> lines(String text,Item block,int room) {
        List<Tells.Slip> lines=new ArrayList<>();
        // Keep the text on the slip narrow enough to read over the target, including compound names.
        for (String part:text.split("[;•·|]")) {
            part=part.strip();
            Item icon=icon(part.toLowerCase(Locale.ROOT),block);
            while (!part.isEmpty() && lines.size()<Math.min(room,8)) {
                int end=part.length();
                if (end>30) {
                    end=part.lastIndexOf(' ',30);
                    if (end<8) end=part.offsetByCodePoints(0,Math.min(30,part.codePointCount(0,part.length())));
                }
                lines.add(new Tells.Slip(new ItemStack(icon),Component.literal(part.substring(0,end)),""));
                part=part.substring(end).strip();
            }
            if (lines.size()>=room) break;
        }
        return List.copyOf(lines);
    }

    private static Item icon(String text,Item block) {
        if (text.contains("unavailable") || text.contains("incomplete") || text.contains("full")
                || text.contains("overstressed") || text.contains("failed") || text.contains("unloaded")
                || text.endsWith(" offline") || text.endsWith(" conflicted") || text.endsWith(" suppressed")
                || text.startsWith("invalid ") || text.startsWith("below minimum") || text.contains("disabled by")
                || text.contains("unassembled") || text.contains("unformed") || text.startsWith("no ") || text.contains("disabled: true")) return Items.REDSTONE_TORCH;
        if (text.contains("energy") || text.contains("charge") || text.contains("power")
                || text.matches(".*[0-9] [kmgtpe]?[wj]")) return Items.LIGHTNING_ROD;
        if (text.contains("mana")) return Items.AMETHYST_SHARD;
        if (text.endsWith(" rpm")) return Items.COMPASS;
        if (text.contains("fluid") || text.endsWith(" mb")) return Items.BUCKET;
        if (text.contains("ticks") || text.contains("progress") || text.contains("remaining")) return Items.CLOCK;
        if (text.contains("input") || text.contains("output")) return Items.HOPPER;
        if (text.contains("redstone") || text.contains("signal")) return Items.COMPARATOR;
        return block==Items.AIR?Items.SPYGLASS:block;
    }
}
