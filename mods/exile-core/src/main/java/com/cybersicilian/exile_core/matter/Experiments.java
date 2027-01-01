package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.Discovery;
import com.cybersicilian.exile.rules.matter.Material;
import com.cybersicilian.exile.rules.matter.WorldWeights.Response;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Resolve the held sample on the server for each attempt. No player or block is held by a future. */
public final class Experiments {
    private Experiments() {}
    public interface Facing {
        Optional<Material> backing(ItemStack tool);
        boolean apply(ItemStack tool,Material face);
        List<String> examine(ItemStack tool);
    }
    private static Facing facing;
    public static void facing(Facing handler) { facing=handler; }

    static void init() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event)-> {
            var node=Commands.literal("materials");
            for (String action:List.of("pulse","bond","notes","inspect","parts")) {
                node.then(Commands.literal(action).executes(ctx->perform(ctx.getSource().getPlayerOrException(),action)));
            }
            node.then(Commands.literal("copy").then(Commands.argument("page",IntegerArgumentType.integer(1,16))
                    .executes(ctx->copy(ctx.getSource().getPlayerOrException(),IntegerArgumentType.getInteger(ctx,"page")-1))));
            node.then(Commands.literal("audit").requires(s->s.hasPermission(2))
                    .executes(ctx->audit(ctx.getSource(),""))
                    .then(Commands.argument("filter",com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                            .executes(ctx->audit(ctx.getSource(),ctx.getArgument("filter",String.class)))));
            node.then(Commands.literal("rollback").requires(s->s.hasPermission(2)).executes(ctx->{
                var d=MaterialArchive.get(ctx.getSource().getServer()).research();
                boolean ok=d!=null && d.rollback();
                ctx.getSource().sendSuccess(()->Component.literal(ok?"Last material ruling withdrawn.":"No active ruling."),false);
                return ok?1:0;
            }));
            event.getDispatcher().register(Commands.literal("exile").then(node));
        });
    }

    private static int audit(net.minecraft.commands.CommandSourceStack source,String filter) {
        source.sendSuccess(()->Component.literal(MaterialBlocks.inventory(filter.trim())),false);
        return 1;
    }

    private static int say(ServerPlayer player,String text) {
        player.sendSystemMessage(Component.literal(text));
        return 0;
    }
    private static int copy(ServerPlayer p,int index) {
        String note=MaterialArchive.get(p.serverLevel().getServer()).note(p,index);
        ItemStack paper=p.getMainHandItem();
        if (note.isEmpty() || !paper.is(Items.PAPER) || !paper.getComponentsPatch().isEmpty() || p.isSpectator())
            return say(p,"Hold plain paper and select a recorded page.");
        ItemStack record=new ItemStack(Items.PAPER);
        record.set(DataComponents.CUSTOM_NAME,Component.literal("Experimental Record"));
        record.set(DataComponents.LORE,new ItemLore(List.of(Component.literal(note))));
        paper.shrink(1);
        if (!p.addItem(record)) p.drop(record,false);
        return 1;
    }

    private static int perform(ServerPlayer p,String action) {
        ServerLevel level=p.serverLevel();
        var archive=MaterialArchive.get(level.getServer());
        if (p.isSpectator() || archive.research()==null) return say(p,"Research unavailable.");
        if (action.equals("notes")) {
            for (int i=0;i<16;i++) {
                String note=archive.note(p,i);
                if (note.isEmpty()) return i==0?say(p,"No observations yet."):1;
                say(p,(i+1)+". "+note);
            }
            return 1;
        }
        if (action.equals("parts")) {
            var held=p.getMainHandItem();
            var rows=facing==null?List.<String>of():facing.examine(held);
            if (rows.isEmpty()) return say(p,"Hold an assembled tool or a material part.");
            for (String row:rows) {
                archive.record(p,row);
                say(p,row);
            }
            return 1;
        }
        if (!(p.pick(4,0,false) instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK)
            return say(p,"Look at the apparatus.");
        BlockPos pos=hit.getBlockPos();
        if (!level.isLoaded(pos) || !level.mayInteract(p,pos)) return 0;
        if (action.equals("inspect")) {
            var state=MaterialBlocks.exposed(level,pos,level.getBlockState(pos));
            var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
            var m=MaterialBlocks.surface(level,pos,state);
            String report;
            if (m.isPresent()) {
                var sample=m.get();
                report=sample.id()+" · "+sample.form()+" · "+(sample.sorption()>.4?"porous":"dense")+" · "
                        +(sample.conductivity()>.4?"conductive":"low conduction");
            } else {
                var shell=MakeupData.assembly(id);
                if (shell.coverage()==0) return say(p,"Structure unresolved.");
                report=id+" · "+Math.round(100*shell.coverage())+"% of component slots identified";
            }
            if (com.cybersicilian.exile_core.compat.GoggleSight.sees(p)
                    || BuiltInRegistries.ITEM.getKey(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD)
                            .getItem()).toString().equals("create:goggles")) {
                var ambient=air(level,pos.relative(hit.getDirection()));
                report+=" · air "+ambient.degree+" °C · "+ambient.humidity+"% game humidity";
            }
            archive.record(p,report);
            say(p,report);
            return 1;
        }
        if (!p.mayBuild()) return say(p,"You cannot work here.");
        if (action.equals("bond")) return bond(p,archive,pos);
        ItemStack payment=p.getMainHandItem();
        if (!payment.is(Items.REDSTONE) || !payment.getComponentsPatch().isEmpty())
            return say(p,"Hold plain redstone to pulse a metal block touching an aligned quartz pillar.");
        return pulse(level,pos,p,payment)?1:say(p,"No aligned crystal contact.");
    }

    private record Air(int degree,int humidity) {}
    private static Air air(ServerLevel level,BlockPos pos) {
        var r=RoomClimates.nearby(level,pos,false);
        return new Air((int)Math.round(r.tempC()),(int)Math.round(r.humidity()*100));
    }

    private static int bond(ServerPlayer p,MaterialArchive archive,BlockPos pos) {
        var level=p.serverLevel();
        var tool=p.getMainHandItem();
        var sample=p.getOffhandItem();
        if (facing==null || !level.getBlockState(pos).is(Blocks.SMITHING_TABLE) || tool.getCount()!=1
                || sample.isEmpty() || sample.hasCraftingRemainingItem() || !sample.getComponentsPatch().isEmpty())
            return say(p,"At a smithing table, hold a metal-headed tool and plain facing material.");
        var back=facing.backing(tool);
        var face=MakeupData.material(BuiltInRegistries.ITEM.getKey(sample.getItem()));
        if (back.isEmpty() || face.isEmpty()) return say(p,"No eligible bare head or facing.");
        Air air=air(level,pos.above());
        var trial=back.get().bond(face.get(),air.degree,air.humidity);
        if (trial.isEmpty()) return say(p,"Use a brick, terracotta or glass facing.");
        var result=archive.research().observe(trial.get(),true,ExileServices.judge(),level.getServer());
        if (result.result()==Response.STABLE) {
            if (!facing.apply(tool,face.get())) return say(p,"The part changed.");
            sample.shrink(1);
            p.getInventory().setChanged();
        }
        record(p,archive,back.get(),face.get(),air,result);
        return 1;
    }

    private static void record(ServerPlayer p,MaterialArchive archive,Material a,Material b,Air air,Discovery.Reading r) {
        String result=switch(r.result()) {
            case STABLE -> "facing bonded";
            case UNSTABLE -> "unstable joint";
            case SCATTER -> "scattered light";
            case COUPLE -> "crystal excited";
            case INERT -> "no secondary response";
            case UNRESOLVED -> switch(r.status()) {
                case PENDING -> "under study, repeat to check";
                case REVIEW -> "requires review";
                case FULL -> "archive full";
                default -> "no verdict, repeat later";
            };
        };
        String text=a.id()+" + "+b.id()+" · "+air.degree+" °C · "+air.humidity+"% game humidity · "+result;
        archive.record(p,text);
        say(p,text);
    }

    /** A real spell hit has already paid for its excitation. The live caller can never debit redstone. */
    public static void strike(ServerLevel level,BlockPos pos) {
        if (MaterialBlocks.ENABLED) pulse(level,pos,null,ItemStack.EMPTY);
    }

    static boolean pulse(ServerLevel level,BlockPos pos,ServerPlayer player,ItemStack payment) {
        if (!level.isLoaded(pos)) return false;
        var stateAtSource=level.getBlockState(pos);
        var source=stateAtSource.getBlock() instanceof SpecimenBlock?SpecimenBlock.surface(level,pos)
                :MaterialBlocks.of(stateAtSource);
        if (source.isEmpty() || source.get().conductivity()<.5) return false;
        for (Direction direction:Direction.values()) {
            BlockPos at=pos.relative(direction);
            if (!level.isLoaded(at) || (player!=null && !level.mayInteract(player,at))) continue;
            var state=level.getBlockState(at);
            if (!state.hasProperty(BlockStateProperties.AXIS)
                    || state.getValue(BlockStateProperties.AXIS)!=direction.getAxis()) continue;
            var target=MaterialBlocks.of(state);
            if (target.isEmpty()) continue;
            Air air=air(level,pos.above());
            var trial=source.get().contact(target.get(),true,air.degree,air.humidity);
            if (trial.isEmpty()) continue;
            var archive=MaterialArchive.get(level.getServer());
            if (archive.research()==null) return false;
            if (player!=null) payment.shrink(1);
            var reading=archive.research().observe(trial.get(),player!=null,ExileServices.judge(),level.getServer());
            var split=Material.pulse(reading);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,
                    split.loss()/10,.2,.2,.2,.03);
            if (split.scatter()>0) level.sendParticles(ParticleTypes.END_ROD,at.getX()+.5,at.getY()+.5,
                    at.getZ()+.5,split.scatter()/2,.5,.5,.5,.05);
            if (split.coupled()>0) {
                level.sendParticles(ParticleTypes.ENCHANT,at.getX()+.5,at.getY()+.5,at.getZ()+.5,10,.1,.1,.1,.1);
                level.gameEvent(GameEvent.BLOCK_ACTIVATE,at,GameEvent.Context.of(state));
            }
            if (player!=null) record(player,archive,source.get(),target.get(),air,reading);
            return true;
        }
        return false;
    }
}
