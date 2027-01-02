package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormLook;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.google.gson.JsonObject;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Bed, fence and output stack geometry in the same coordinate space as the exposed tool.
 * Data is authored in model pixels. Rendering uses blocks. */
public record SawCarriage(String body,String blade,String carriage,Vec3 pivot,Vec3 landing,
                          double radius,double nose,double length,double width,double bite,
                          double board,double stackStep,int layers,int turns,double retract,double kerf,
                          double chipTrack,double boardTrack) {
    static SawCarriage read(JsonObject o) {
        fields(o,"body","carrier","saw");
        var s=object(o,"saw");
        fields(s,"pusher","pivot","landing","radius","nose","length","width","bite",
                "board","stack_step","layers","turns","retract","kerf","chip_track","board_track");
        var fit=new SawCarriage(identifier(string(o,"body")),identifier(string(o,"carrier")),
                identifier(string(s,"pusher")),WorkingBook.point(s,"pivot",1024),
                WorkingBook.point(s,"landing",1024).scale(1./16),number(s,"radius",1,64)/16,
                number(s,"nose",-1024,1024)/16,number(s,"length",2,128)/16,number(s,"width",1,32)/16,
                number(s,"bite",0,2)/16,number(s,"board",1,128)/16,number(s,"stack_step",.25,6)/16,
                integer(s,"layers",1,12),integer(s,"turns",1,32),number(s,"retract",.05,.60),
                number(s,"kerf",.01,6,1.84)/16,number(s,"chip_track",-256,256,13.15)/16,
                number(s,"board_track",-256,256,11.42)/16);
        check(fit.landing.x-fit.board*.5>fit.pivot.x/16+fit.radius,"Boards foul the saw");
        check(fit.bite<fit.length*.25 && fit.nose+fit.length<fit.pivot.x/16,"Invalid saw travel");
        check(fit.kerf<fit.width*.6 && fit.boardTrack>fit.pivot.z/16+fit.kerf*.5+.052
                && fit.chipTrack>fit.boardTrack+.105,"Saw, board and chip runs overlap");
        return fit;
    }

    @Nullable public static SawCarriage installed(FormedMasterBlockEntity m) {
        var book=InstrumentAssets.current();
        var assembly=book.machines().get(m.definition().toString());
        if (assembly==null) return null;
        var spec=book.working().saws().get(assembly.id());
        var tool=m.body().look().signature().orElse(null);
        if (spec==null || tool==null || !spec.body.equals(m.model()) || !spec.blade.equals(tool.model())
                || tool.axis()!=Direction.Axis.Z || tool.motion()!=FormLook.Motion.SPIN || abs(tool.scale()-1)>1e-5
                || m.data().getFloat("signature_scale")>1
                || spec.pivot.distanceToSqr(tool.px(),tool.py(),tool.pz())>1e-8) return null;
        return spec;
    }
}
