package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.Facing;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile_core.defense.TurretBlockEntity;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Place a real standing structure. Native buildings keep their controller, paid
 * wall upgrades and the original survey. Every interaction is against an actual block. */
public final class SiteFixture {
    final ServerLevel level;
    private final Map<BlockPos,Block> placed=new LinkedHashMap<>();
    private final ServerPlayer player;
    private final List<Fitting> attachments=new ArrayList<>();
    record Fitting(BlockPos at,Direction face,Role role) {}
    BlockPos controller;
    ResourceLocation id;
    InterfacePlan plan;
    int turn;
    public SiteFixture(ServerLevel world, ServerPlayer actor) { level=world; player=actor; }

    public static List<ResourceLocation> designs() {
        return MultiblockTable.INSTANCE.ids().stream().filter(i->SiteFrames.variant(i)!=null)
                .sorted(Comparator.comparing(ResourceLocation::toString)).toList();
    }
    public BlockPos origin() { return controller; }
    static void require(boolean pass,String message) { if (!pass) throw new IllegalStateException(message); }
    static Block block(String name) { return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(name)).orElseThrow(); }

    public void build(ResourceLocation identity,int mode,int r,BlockPos base) {
        require(placed.isEmpty(),"Uncleared site");
        id=identity;
        plan=SiteFrames.plan(id);
        var def=mode==0 ? MultiblockTable.INSTANCE.get(id).orElseThrow() : SiteFrames.variant(id);
        var pattern=def.pattern();
        var box=pattern.bounds(r);
        controller=base.offset(-box.minX(),-box.minY(),-box.minZ());
        var key=plan.controller();
        placed.put(controller,AtlasFixture.pick(plan.choices().get(key).stream().map(BlockMatcher::parse).toList(),0));
        var materials=new java.util.HashMap<Character,Block>();
        for (var cell:pattern.cells(r)) {
            var pos=controller.offset(cell.dx(),cell.dy(),cell.dz());
            var material=materials.computeIfAbsent(cell.key(),k->{
                var options=pattern.keys().get(k);
                if (k=='M') return Blocks.BARREL;
                return AtlasFixture.pick(options,mode==2 && k==plan.frame().charAt(0) ? 2 : 0);
            });
            require(level.isLoaded(pos) && level.getBlockState(pos).isAir(),"Occupied site "+pos);
            if (material!=Blocks.AIR) placed.put(pos,material);
        }
        require(level.isLoaded(controller) && level.getBlockState(controller).isAir(),"Controller blocked");
        for (var part:placed.entrySet()) level.setBlock(part.getKey(),part.getValue().defaultBlockState(),FormService.QUIET);
        require(MultiblockService.INSTANCE.check(level,controller,id,Direction.valueOf(Facing.ofRotation(r).name())).isPresent(),
                "No structural match");
        var be=level.getBlockEntity(controller);
        if (mode==2) {
            var first=be instanceof MultiblockControllerBlockEntity ? 2 : 0;
            turn=pattern.match(MultiblockService.lookup(level,controller),first).orElseThrow().rotation();
            var pre=location(plan.arrangements().get(1).getFirst());
            var stack=FacadeItem.stack(pre.role,pre.role.rated()?PanelGrade.BRONZE:PanelGrade.BRASS);
            use(pre,stack);
            require(stack.isEmpty() && items(pre)==null && level.getBlockEntity(pre.at) instanceof FormedPartBlockEntity part
                    && part.masterPos().equals(controller),"Preinstalled attachment was live or unowned "+pre);
            attachments.add(pre);
        }
        if (be instanceof MultiblockControllerBlockEntity building) {
            building.recheck();
            require(building.isFormed(),"Unformed building");
            turn=Facing.valueOf(building.facing().name()).rotation();
        } else if (be instanceof TurretBlockEntity turret) {
            player.setPos(controller.south(2).getCenter());
            player.setGameMode(GameType.CREATIVE);
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            try {
                level.getBlockState(controller).useWithoutItem(level,player,
                        new BlockHitResult(controller.getCenter(),Direction.SOUTH,controller,false));
            } finally { player.setGameMode(GameType.SURVIVAL); }
            var site=turret.saveWithoutMetadata(level.registryAccess()).getCompound("fortification");
            require(id.toString().equals(site.getString("id")) && site.getBoolean("machineFrames")==(mode!=0),
                    "Wrong commission "+site.getString("id"));
            turn=site.getInt("turn");
            require(turret.fort().display()!=null && turret.fort().display().running(),"Missing live mechanism");
        } else throw new IllegalStateException("Foreign controller "+be);
        require(MachinePanels.host(level,controller).isPresent(),"Missing native panel");
        if (mode==2) {
            var first=attachments.getFirst();
            require(first.equals(location(plan.arrangements().get(1).getFirst())) &&
                    SiteFrames.resolve(level,first.at,first.face,first.role)!=null,"Not adopted after commissioning");
            remove();
        }
        if (mode!=0) install(mode-1);
    }

    private Fitting location(InterfacePlan.Mount entry) {
        var o=entry.at(turn);
        var normal=entry.normal(turn);
        return new Fitting(controller.offset(o.x(),o.y(),o.z()),Direction.fromDelta(normal.x(),0,normal.z()),
                Role.valueOf(entry.role().toUpperCase(Locale.ROOT)));
    }

    private void use(Fitting f,ItemStack stack) {
        player.setPos(f.at.relative(f.face,2).getCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var hit=new BlockHitResult(f.at.getCenter().relative(f.face,.5),f.face,f.at,false);
        level.getBlockState(f.at).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit);
    }

    public void install(int layout) {
        require(attachments.isEmpty(),"Already installed");
        for (var entry:plan.arrangements().get(layout)) {
            var f=location(entry);
            var stack=FacadeItem.stack(f.role,f.role.rated() && layout==1?PanelGrade.BRONZE:PanelGrade.BRASS);
            use(f,stack);
            require(stack.isEmpty() && MachineFrame.staged(level.getBlockState(f.at))
                    && level.getBlockState(f.at).is(placed.get(f.at)),"No paid mount "+f);
            var part=(FormedPartBlockEntity)level.getBlockEntity(f.at);
            require(part!=null && part.masterPos().equals(controller) && part.rack().role(f.face)==f.role,"Wrong attachment");
            attachments.add(f);
            if (f.role==Role.PANEL) {
                require(MachinePanels.inReach(player,controller),"Panel out of reach "+f);
                use(f,ItemStack.EMPTY);
            } else require(items(f)!=null,"Missing item endpoint "+f);
        }
    }

    Fitting first(Role role) { return attachments.stream().filter(f->f.role==role).findFirst().orElseThrow(); }
    IItemHandler items(Fitting f) { return level.getCapability(Capabilities.ItemHandler.BLOCK,f.at,f.face); }

    void negatives() {
        var f=first(Role.PANEL);
        var stack=FacadeItem.stack(Role.PANEL,PanelGrade.BRASS);
        var part=(FormedPartBlockEntity)level.getBlockEntity(f.at);
        long rev=part.fitRevision();
        use(f,stack);
        require(!stack.isEmpty() && part.fitRevision()==rev,"Charged twice");
        require(SiteFrames.resolve(level,controller,f.face,Role.PANEL)==null,"Controller is a mounting site");
        var before=part.rack().item(f.face);
        var tool=FormGameTest.hammer();
        use(f,tool);
        require(!level.getBlockState(f.at).isAir(),"Support lost");
        var outside=f.at.relative(f.face);
        require(level.getBlockState(outside).isAir(),"Unexpected adjacent block");
        try {
            level.setBlock(outside,Blocks.STONE.defaultBlockState(),FormService.QUIET);
            use(f,stack);
            require(!stack.isEmpty(),"Mounted through a wall");
        } finally { level.setBlock(outside,Blocks.AIR.defaultBlockState(),FormService.QUIET); }
        use(f,before);
        require(before.isEmpty(),"Could not restore panel");
    }

    void dismantle() {
        var f=first(Role.PANEL);
        var original=SiteFrames.resolve(level,f.at,f.face,f.role);
        var old=plan.ports().containsKey("input") ? items(first(Role.INPUT)) : null;
        var free=placed.entrySet().stream().filter(e->e.getValue() instanceof MachineFrame
                && !MachineFrame.staged(level.getBlockState(e.getKey()))).findFirst().orElseThrow();
        var at=free.getKey();
        var state=level.getBlockState(at);
        level.setBlock(at,Blocks.AIR.defaultBlockState(),FormService.QUIET);
        require(original!=null && SiteFrames.resolve(level,f.at,f.face,f.role)==null,"Broken structure still issued panels");
        require(old==null || old.getSlots()==0,"Old connection still accepts");
        require(MultiblockService.INSTANCE.check(level,controller,id,null).isEmpty(),"Missing frame still matched");
        level.setBlock(at,state,FormService.QUIET);
        var owner=level.getBlockEntity(controller);
        if (owner instanceof MultiblockControllerBlockEntity building) building.recheck();
        else {
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            player.setPos(controller.south(2).getCenter());
            level.getBlockState(controller).useWithoutItem(level,player,
                    new BlockHitResult(controller.getCenter(),Direction.SOUTH,controller,false));
        }
        require(SiteFrames.resolve(level,f.at,f.face,f.role)!=null,"Repaired frame did not reopen");
        require(old==null || old.getSlots()==0,"Repair resumed a stale handler");
        System.out.println("M3845-SITE-REOPEN "+id);
    }

    void configure() {
        if (!plan.ports().containsKey("input")) return;
        var f=first(Role.INPUT);
        var old=items(f);
        use(f,ItemStack.EMPTY);
        var part=(FormedPartBlockEntity)level.getBlockEntity(f.at);
        var editor=FaceConsole.session(player,null,part,f.face);
        var e=editor.view().values();
        var edit=new FaceConsole.Edit(e.id(),e.op(),e.a(),e.b(),e.c(),e.output(),e.target(),
                HatchPolicy.Mode.DENY,"minecraft:bedrock",1,0,0);
        require(editor.current(player) && editor.change(player,edit) && !editor.change(player,edit),"Native settings acceptance");
        require(old.getSlots()==0,"Stale input still works after editing");
    }

    public void remove() {
        var tool=FormGameTest.hammer();
        for (var f:attachments) {
            var view=items(f);
            use(f,tool);
            require(level.getBlockState(f.at).is(placed.get(f.at)),"Lost material on removal");
            require(view==null || view.getSlots()==0,"Old handler still open");
        }
        for (var f:attachments) require(!MachineFrame.staged(level.getBlockState(f.at)),"Paid fitting stranded");
        attachments.clear();
    }

    public void clear() {
        if (controller!=null && placed.containsKey(controller) && level.getBlockState(controller).is(placed.get(controller)))
            level.setBlock(controller,Blocks.AIR.defaultBlockState(),FormService.QUIET);
        for (var part:placed.entrySet()) if (level.isLoaded(part.getKey()) && level.getBlockState(part.getKey()).is(part.getValue()))
            level.setBlock(part.getKey(),Blocks.AIR.defaultBlockState(),FormService.QUIET);
        placed.clear();
        attachments.clear();
    }
}
