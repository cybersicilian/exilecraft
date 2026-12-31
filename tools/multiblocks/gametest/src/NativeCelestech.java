package com.cybersicilian.exile_core.multiblock.form;

import com.crist.celestech.ensamblador.Colocacion;
import com.crist.celestech.guia.Plano;
import com.crist.celestech.ensamblador.EnsambladorItem;
import com.crist.celestech.ensamblador.Biblioteca;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile.rules.Skill;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import com.crist.celestech.multibloque.ControladorBE;
import com.crist.celestech.multibloque.BloqueDeDos;
import com.crist.celestech.multibloque.Multibloque;
import java.util.Comparator;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Ask the installed blueprint for buildable offsets and its reserved volume,
 * construct at the quoted tier, remove one paid member and restore it. */
final class NativeCelestech {
    private NativeCelestech() {}

    static void enumerate(GameTestHelper h, BlockPos centre) {
        var player=MockPlayers.join(h,"FrameBuilder");
        try {
            MockPlayers.trained(player,centre.north(2),Skill.ENGINEERING,90);
            for (var plan:Plano.values()) for (var dir:Direction.Plane.HORIZONTAL)
                build(h,centre,plan,dir,player);
        } finally {
            MockPlayers.leave(player);
        }
        for (var block:BuiltInRegistries.BLOCK) {
            var id=BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals("celestech") || Plano.porControlador(block)!=null) continue;
            if (block instanceof BloqueDeDos<?> || id.getPath().equals("water_pump"))
                for (var dir:Direction.Plane.HORIZONTAL) compact(h,centre,block,dir);
        }
    }

    private static void compact(GameTestHelper h, BlockPos pos,net.minecraft.world.level.block.Block block,Direction dir) {
        var level=h.getLevel();
        var state=block.defaultBlockState();
        var facing=BlockStateProperties.HORIZONTAL_FACING;
        if (state.hasProperty(facing)) state=state.setValue(facing,dir);
        var id=BuiltInRegistries.BLOCK.getKey(block);
        var parts=block instanceof BloqueDeDos<?> pair ? pair.posPartes(pos,dir):java.util.List.<BlockPos>of();
        for (var at:parts) h.assertTrue(level.hasChunkAt(at) && level.isEmptyBlock(at),"compact site "+id);
        h.assertTrue(level.isEmptyBlock(pos),"compact controller site "+id);
        try {
            level.setBlock(pos,state,2);
            block.setPlacedBy(level,pos,state,null,net.minecraft.world.item.ItemStack.EMPTY);
            var machine=(ControladorBE)level.getBlockEntity(pos);
            machine.comprobarEstructura();
            NativeFaces.survey(level,pos,id.toString(),id.getPath(),dir.getName());
            NativeFrameTest.build(h,pos,id.toString(),id.getPath(),dir.getName());
            var cells=parts.stream().map(p->point(p.subtract(pos))+","+BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()))
                    .collect(Collectors.joining(";"));
            System.out.println("M3845-PAIR "+id+" "+dir.getName()+" formed="+machine.isFormado()+
                    " facing="+machine.frente().getName()+" parts="+cells);
        } finally {
            level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            for (var at:parts) level.setBlock(at,Blocks.AIR.defaultBlockState(),2);
        }
    }

    private static String point(BlockPos p) {
        return p.getX()+","+p.getY()+","+p.getZ();
    }

    private static void build(GameTestHelper h,BlockPos pos,Plano plan,Direction dir,ServerPlayer player) {
        var level=h.getLevel();
        var shape=plan.forma();
        var occupied=new TreeMap<BlockPos,Multibloque.Rol>();
        var envelope=new TreeSet<>(Colocacion.celdas(plan,BlockPos.ZERO,dir));
        for (var entry:shape.piezas().entrySet())
            occupied.put(Multibloque.girar(entry.getKey(),dir),entry.getValue());
        var id=BuiltInRegistries.BLOCK.getKey(plan.controlador());
        var prefix="M3845-CE "+id+" "+plan.id()+" "+dir.getName()+" "+plan.tierMinimo()+" "+plan.paredes();
        var positions=occupied.entrySet().stream().map(e->point(e.getKey())+","+e.getValue().name())
            .collect(Collectors.joining(";"));
        var reserved=envelope.stream().filter(p->!occupied.containsKey(p)).map(NativeCelestech::point)
            .collect(Collectors.joining(";"));
        System.out.println(prefix+" layout="+positions+" reserved="+reserved+
                " model="+plan.modelo()+" animation="+plan.animacion());
        envelope.addAll(occupied.keySet());
        envelope.add(BlockPos.ZERO);
        for (var p:envelope) {
            var at=pos.offset(p);
            h.assertTrue(level.hasChunkAt(at) && level.isEmptyBlock(at),"not an empty test area "+prefix+" "+point(p));
        }
        try {
            var machine=plan.controlador().defaultBlockState();
            var facing=BlockStateProperties.HORIZONTAL_FACING;
            if (machine.hasProperty(facing)) machine=machine.setValue(facing,dir);
            var casing=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("celestech:machine_structure_"+plan.tierMinimo()));
            level.setBlock(pos,machine,2);
            shape.construir(level,pos,dir,casing.defaultBlockState());
            var host=(ControladorBE)level.getBlockEntity(pos);
            host.comprobarEstructura();
            int tall=host instanceof com.crist.celestech.banco.BancoBE bank?bank.alto():0;
            boolean established=host.isFormado();
            NativeFaces.survey(level,pos,id.toString(),plan.id(),dir.getName());
            NativeFrameTest.build(h,pos,id.toString(),plan.id(),dir.getName());
            if (occupied.isEmpty()) {
                System.out.println(prefix+" standalone="+established+" facing="+host.frente().getName());
                return;
            }
            var check=shape.validar(level,pos,dir);
            var member=occupied.entrySet().stream().filter(e->e.getValue()==Multibloque.Rol.PARED)
                    .map(java.util.Map.Entry::getKey).min(Comparator.naturalOrder()).orElseThrow();
            var at=pos.offset(member);
            var part=level.getBlockState(at);
            level.setBlock(at,Blocks.AIR.defaultBlockState(),2);
            boolean invalidated=!shape.validar(level,pos,dir).valido();
            host.comprobarEstructura();
            boolean held=host.isFormado();
            level.setBlock(at,part,2);
            host.comprobarEstructura();
            boolean repaired=host.isFormado() && !host.isRemoved() && shape.validar(level,pos,dir).valido();

            // CelesTech tolerates one bad check. Repeated failure packs the
            // entire assembly. Rebuild only with the exact dropped package.
            level.setBlock(at,Blocks.AIR.defaultBlockState(),2);
            host.comprobarEstructura();
            host.comprobarEstructura();
            boolean withdrawn=host.isRemoved() && level.isEmptyBlock(pos);
            var drops=level.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(3),
                    item->!item.isRemoved() && item.getItem().getItem() instanceof EnsambladorItem);
            boolean packed=false,placed=false,spent=false;
            if (drops.size()==1) {
                var entity=drops.getFirst();
                var stack=entity.getItem().copy();
                var pack=EnsambladorItem.paquete(stack);
                packed=stack.getCount()==1 && pack!=null && pack.planoOrNull()==plan && pack.tier()==check.tier();
                entity.discard();
                if (packed) {
                    player.setItemInHand(InteractionHand.MAIN_HAND,stack);
                    placed=Colocacion.colocar(player,pos,dir);
                    spent=stack.isEmpty() || Biblioteca.total(stack)==0 && EnsambladorItem.paquete(stack)==null;
                }
            }
            var current=level.getBlockEntity(pos);
            boolean returned=current instanceof ControladorBE back && back!=host && !back.isRemoved() &&
                    back.isFormado() && back.frente()==dir && back.getTier()==check.tier();
            System.out.println(prefix+" formed="+check.valido()+" quality="+check.tier()+" broken="+invalidated+
                    " repaired="+repaired+" live="+established+" held="+held+" withdrawn="+withdrawn+
                    " count="+drops.size()+" packed="+packed+" placed="+placed+" spent="+spent+
                    " returned="+returned+" height="+tall);
        } finally {
            level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            for (var p:envelope) level.setBlock(pos.offset(p),Blocks.AIR.defaultBlockState(),2);
        }
    }
}
