package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.ConstructionPlans;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MountBookGameTest {
    private MountBookGameTest() {}

    @GameTest(template="empty",batch="exile_frame_atlas")
    public static void completeCatalog(GameTestHelper h) {
        var guides=new ArrayList<FrameGuide>();
        var kits=new HashMap<ResourceLocation,MountBook.Kit>();
        for (var id : MultiblockTable.INSTANCE.ids()) {
            var base=MultiblockTable.INSTANCE.get(id).orElseThrow();
            guides.add(FrameGuide.of(base,ConstructionPlans.resolve(base,b->0)));
            var alternative=FrameDrawings.alternative(base);
            if (!FrameBenefits.structural(id)) {
                h.assertTrue(alternative.isEmpty() && FrameDrawings.resolve(FrameDrawings.framed(id)).isEmpty(),
                        "legacy-only drawing offered for new construction "+id);
                continue;
            }
            h.assertTrue(alternative.isPresent(),"missing structural drawing "+id);
            var def=alternative.get();
            h.assertTrue(FrameDrawings.original(def.id()).equals(id) && base.act()==def.act(),"identity "+id);
            h.assertTrue(FrameDrawings.resolve(def.id()).isPresent(),"lost plan "+id);
            guides.add(verify(h,def,kits));
        }
        h.assertTrue(!kits.isEmpty(),"no modular drawings");
        for (var def:RetrofitPlans.available(Integer.MAX_VALUE)) {
            h.assertTrue(RetrofitPlans.available(def.act()-1).stream().noneMatch(f->f.id().equals(def.id())),
                    "locked plan disclosed "+def.id());
            guides.add(verify(h,def,kits));
        }
        for (String name : List.of("exile_framed:bad","exile_framed:exile_framed/exile_core/storehouse",
                "exile_framed:exile_core/unknown","exile_rails:unknown","exile_rails:bad/host/no"))
            h.assertTrue(FrameDrawings.resolve(ResourceLocation.parse(name)).isEmpty(),"invented plan "+name);

        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try {
            var listing=new FrameGuide.Listing(guides);
            FrameGuide.Listing.CODEC.encode(buf,listing);
            int pages=buf.readableBytes();
            h.assertTrue(pages<1000000 && FrameGuide.Listing.CODEC.decode(buf).equals(listing),"catalog limits");
            buf.clear();
            var book=new MountBook(kits);
            MountBook.CODEC.encode(buf,book);
            int mounts=buf.readableBytes();
            h.assertTrue(mounts<200000 && MountBook.CODEC.decode(buf).equals(book),"mount limits");
            h.assertTrue(!buf.isReadable(),"trailing bytes");
            System.out.println("EXILE_MOUNT_BOOK "+guides.size()+" guides "+kits.size()+" fitted "+pages+" + "+mounts+" bytes");
        } finally { buf.release(); }
        h.succeed();
    }

    private static FrameGuide verify(GameTestHelper h,MultiblockDefinition def,HashMap<ResourceLocation,MountBook.Kit> kits) {
        var profile=FrameDrawings.profile(def.id());
        var plan=ConstructionPlans.resolve(def,s->s.endsWith("_machine_frame") ? 1 : 0);
        var guide=FrameGuide.of(def,plan);
        var kit=MountBook.kit(guide);
        h.assertTrue(kit!=null && kit.routes().size()==2 && !kit.routes().getFirst().equals(kit.routes().getLast()),
                "missing fitting choices "+def.id());
        h.assertTrue(kits.putIfAbsent(def.id(),kit)==null,"duplicate "+def.id());
        boolean signal = kit.routes().stream().flatMap(List::stream).anyMatch(p -> p.role()==FrameSocket.Role.SIGNAL);
        h.assertTrue(signal==profile.controls().contains("signal"),"missing or unsupported Signal Interface "+def.id());
        var bounds=def.pattern().bounds(0);
        int count=0;
        for (var c:plan.cells()) if (c.key()==profile.frame().charAt(0)) {
            var glyph=guide.layers().get(c.y()).get(c.z()).charAt(c.x());
            var material=guide.palette().get(glyph);
            h.assertTrue(material.chosen().equals(c.block()) && material.options().equals(def.pattern().keys().get(c.key())),
                    "narrowed mixed grades "+def.id());
            count++;
        }
        h.assertTrue(count>0,"no frames "+def.id());
        for (var group:kit.routes()) for (var p:group) {
            for (var grade:PanelGrade.values())
                h.assertTrue(!FacadeItem.stack(p.role(),grade).isEmpty(),"missing fitting "+p.role()+" "+grade);
            for (var dir:Direction.Plane.HORIZONTAL) {
                int turn=Math.floorMod(dir.get2DDataValue()-Direction.NORTH.get2DDataValue(),4);
                var origin=guide.position(BlockPos.ZERO,dir,-bounds.minX(),-bounds.minY(),-bounds.minZ());
                var delta=guide.position(BlockPos.ZERO,dir,p.x(),p.y(),p.z()).subtract(origin);
                var face=p.turn(dir);
                h.assertTrue(profile.allows(FramePlans.offset(delta),turn,p.role().getSerializedName(),face.getStepX(),face.getStepZ()),
                        "bad face "+def.id()+" "+dir+" "+p);
            }
        }
        System.out.println("M3845-KIT "+def.id()+" "+kit.routes().size()+" "+count+" "+signal);
        return guide;
    }
}
