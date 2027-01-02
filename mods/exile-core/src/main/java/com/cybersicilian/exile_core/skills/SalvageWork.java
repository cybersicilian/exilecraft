package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.gear.BrokenGear;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.installation.Installation;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.FieldLab.item;

final class SalvageWork {
    private static final String NAILS="salvage.pull_nails", PAIR="salvagePair", SOURCE="salvageHost";
    private SalvageWork() {}

    static void listen() {
        OffhandUse.register("exile_core.ledger.offhand.hammer",
                SalvageWork::hammer);
        LedgerNotes.source(PartsBook::notes);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,SalvageWork::strip);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,SalvageWork::placed);
    }

    static void actions() {
        recipe(NAILS,"a nailed wreck plank and an off-hand hammer","Pull a reusable nail and keep the bare plank.",
                c -> nailed(c.h) && hammer(c.o), c -> {
                    var nail=item("cgs:nail");
                    if (nail.isEmpty()) return false;
                    var board=new ItemStack(c.h.getItem());
                    c.h.shrink(1);
                    Beats.beat(c.p, WorkBeat.PULL, "field");
                    c.o.hurtAndBreak(1,c.p,EquipmentSlot.OFFHAND);
                    give(c.p,board);
                    PartsBook.receive(c.p,nail,"minecraft:oak_boat");
                    return true;
                });
        recipe("salvage.strip_wire","a failed electric motor or alternator",
                "Hold the dropped machine and aim at the face beside its failure to recover the copper wire and shaft.",
                c -> failed(c,false), c -> failed(c,true));
        recipe(OddJobsWaveNinePerks.REBUILT,"an empty machine or its recovered parts at an anvil",
                "Dismantle one machine. To rebuild, hold the assembly with its matching copper wire off hand.",
                c -> c.edit() && HandStations.anvil(c.s) && (part(c.h)!=null || !match(c.p,c.h,c.o).isEmpty()),c -> {
                    if (part(c.h)!=null) return dismantle(c.p,c.h);
                    var machine=match(c.p,c.h,c.o);
                    if (machine.isEmpty()) return false;
                    c.o.shrink(1);
                    return c.make(machine);
                });
        add(OddmentPerks.JURY_RIG,"a broken tool","Brace it for one more use. Repair it properly before another brace.",
                c -> OddmentPerks.canRig(c.h), c -> OddmentPerks.rig(c.p,c.h));
    }

    private static boolean hammer(ItemStack h) {
        return (h.is(FormRegistry.FORMING_HAMMERS) || is(h,".*hammer")) && !BrokenGear.isBroken(h);
    }

    static boolean nailed(ItemStack plank) { return plank.is(ItemTags.PLANKS) && marked(plank,"nails"); }

    private static boolean wreck(net.minecraft.server.level.ServerLevel level,net.minecraft.core.BlockPos pos) {
        return level.structureManager().getStructureWithPieceAt(pos,h -> h.unwrapKey().map(k -> {
            String path=k.location().getPath();
            return path.contains("shipwreck") || path.contains("ruin") || path.contains("wreckage");
        }).orElse(false)).isValid();
    }

    private static void placed(BlockEvent.EntityPlaceEvent e) {
        if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                && material(e.getPlacedBlock()) && wreck(level,e.getPos())) {
            var chunk=level.getChunkAt(e.getPos());
            if (chunk.getData(ExileAttachments.STRIPPED).add(e.getPos().asLong())) chunk.setUnsaved(true);
        }
    }

    private static boolean material(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(BlockTags.PLANKS) || state.is(BlockTags.STONE_BRICKS) || state.is(BlockTags.STAIRS)
                || state.is(BlockTags.SLABS) || state.is(BlockTags.WOODEN_TRAPDOORS) || state.is(BlockTags.LOGS);
    }

    private static void strip(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p) || p.hasInfiniteMaterials()
                || e.getDrops().isEmpty() || !material(e.getState())) return;
        boolean board=e.getState().is(BlockTags.PLANKS);
        boolean clean=has(p,OddJobsWaveNinePerks.PICK_CLEAN);
        if (!board && !clean) return;
        boolean pull = board && (hammer(p.getOffhandItem()) || has(p, NAILS));
        if ((!clean && !pull) || !wreck(p.serverLevel(),e.getPos())) return;
        var chunk=p.serverLevel().getChunkAt(e.getPos());
        if (!chunk.getData(ExileAttachments.STRIPPED).add(e.getPos().asLong())) return;
        chunk.setUnsaved(true);
        if (pull) {
            for (var drop:e.getDrops()) {
                var stack=drop.getItem();
                if (!stack.is(ItemTags.PLANKS) || stack.getCount()!=1) continue;
                stack.set(DataComponents.CUSTOM_NAME,Component.translatable("exile_core.salvage.nails",stack.getHoverName()));
                mark(stack,"nails","iron");
                break;
            }
        }
        if (clean) {
            if (!pull) PartsBook.receive(p,item("cgs:nail"),"minecraft:oak_boat");
            PartsBook.receive(p,item("exile_core:rope_hinge"),"minecraft:oak_door");
            PartsBook.receive(p,item("createaddition:iron_rod"),"exile_core:kiln_hatch");
        }
    }

    private static boolean failed(PerkAction c,boolean apply) {
        if (!c.block || !c.edit() || !motor(c.h) || part(c.h)==null) return false;
        var at=c.b.relative(c.face);
        if (!allowed(c.p,at) || !c.l.getBlockState(at).canBeReplaced()) return false;
        var failures=com.cybersicilian.exile_core.compat.CreateBreaks.get(c.l);
        var record=failures.broken(at,c.now);
        if (record.isEmpty() || !c.h.is(record.get().state().getBlock().asItem())) return false;
        if (!apply) return true;
        if (!dismantle(c.p,c.h)) return false;
        failures.mend(at);
        return true;
    }

    private static boolean motor(ItemStack input) {
        return input.getItem() instanceof BlockItem && switch (PartsBook.id(input)) {
            case "createaddition:electric_motor", "createaddition:alternator" -> true;
            default -> false;
        };
    }

    /** Reject attached storage, upgrades and other non-default components before taking a machine apart. */
    static String part(ItemStack input) {
        if (input.isEmpty() || !(input.getItem() instanceof BlockItem)
                || !ItemStack.isSameItemSameComponents(input,input.getItem().getDefaultInstance())) return null;
        if (motor(input)) return "createaddition:iron_rod";
        String id=PartsBook.id(input);
        var plan=Installation.find(id);
        if (plan==null || plan.part()==null || plan.itemId().equals(id) || plan.act()<5
                || !"engineering".equals(plan.skill())) return null;
        return plan.itemId();
    }

    static boolean dismantle(ServerPlayer p,ItemStack input) {
        var part=part(input);
        if (part==null) return false;
        var frame=item(part);
        var wire=item("createaddition:copper_wire","immersiveengineering:wire_copper");
        if (frame.isEmpty() || wire.isEmpty()) return false;
        String id=PartsBook.id(input);
        String serial=Characters.id(p)+"/"+UUID.randomUUID();
        mark(frame,SOURCE,id);
        mark(frame,PAIR,serial);
        mark(wire,PAIR,serial);
        input.shrink(1);
        PartsBook.receive(p,frame,id);
        PartsBook.receive(p,wire,id);
        return true;
    }

    static ItemStack match(ServerPlayer p,ItemStack frame,ItemStack wire) {
        String pair=read(frame,PAIR);
        if (pair.isEmpty() || !pair.equals(read(wire,PAIR)) || !pair.startsWith(Characters.id(p)+"/")
                || !is(wire,"copper_wire|wire_copper")) return ItemStack.EMPTY;
        var host=read(frame,SOURCE);
        if (net.minecraft.resources.ResourceLocation.tryParse(host)==null) return ItemStack.EMPTY;
        var machine=item(host);
        return PartsBook.id(frame).equals(part(machine)) ? machine : ItemStack.EMPTY;
    }
}
