package com.cybersicilian.exile_core.ui.client.machine;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Ordered appearance layers, compiled at reload. Binding chooses an observed channel only.
 * Selectors cannot change a displayed quantity, a command, or anything in storage. */
record MediumBook(List<Layer> shared,Map<String,List<Layer>> local,Set<ResourceLocation> textures) {
    enum Phase { AUTO, LIQUID, VAPOUR, MOLTEN, SOLID, ELECTRIC }
    record Surface(ResourceLocation art,Integer tint,int luminosity,int viscosity,int temperature,
                   Phase phase,double speed,double travel,double opacity,double shimmer) {
        static Surface natural() { return new Surface(null,null,-1,-1,-1,Phase.AUTO,1,1,.92,1); }
        Surface with(Layer r) {
            return new Surface(r.art!=null?r.art:art,r.tint!=null?r.tint:tint,r.light>=0?r.light:luminosity,
                    r.viscosity>0?r.viscosity:viscosity,r.heat>=0?r.heat:temperature,r.phase!=null?r.phase:phase,
                    r.speed>=0?r.speed:speed,r.travel>=0?r.travel:travel,
                    r.opacity>=0?r.opacity:opacity,r.shimmer>=0?r.shimmer:shimmer);
        }
    }
    record Layer(Era era,String device,String id,String bind,PanelResource.Kind kind,ResourceLocation resource,ResourceLocation tag,
                 ResourceLocation art,Integer tint,int light,int viscosity,int heat,Phase phase,
                 double speed,double travel,double opacity,double shimmer) {
        boolean applies(Era chapter,String shape,String key) {
            return (era==null || era==chapter) && (device.isEmpty() || device.equals(shape)) && (id.isEmpty() || id.equals(key));
        }
    }
    record Selection(String source,List<Layer> layers) {
        Surface finish(PanelResource value) {
            var result=Surface.natural();
            for (var layer:layers) {
                if (layer.kind!=null && (value==null || layer.kind!=value.kind())) continue;
                if (layer.resource!=null && (value==null || !layer.resource.equals(value.id()))) continue;
                if (layer.tag!=null && !tagged(layer.tag,value)) continue;
                result=result.with(layer);
            }
            return result;
        }
    }

    private static boolean tagged(ResourceLocation tag,PanelResource value) {
        if (value==null || value.empty()) return false;
        return switch(value.kind()) {
            case FLUID -> value.fluid().getFluid().defaultFluidState().is(TagKey.create(Registries.FLUID,tag));
            case ITEM -> value.item().is(TagKey.create(Registries.ITEM,tag));
            case ENERGY -> false;
        };
    }

    Selection select(Era era,String rig,String shape,String key,String source) {
        var layers=new ArrayList<Layer>();
        for (var rules:List.of(shared,local.getOrDefault(rig,List.of()))) {
            for (var rule:rules) if (rule.applies(era,shape,key)) {
                if (!rule.bind.isEmpty()) source=rule.bind;
                layers.add(rule);
            }
        }
        return new Selection(source,List.copyOf(layers));
    }

    static MediumBook parse(JsonObject root,Map<String,JsonObject> assemblies) {
        var images=new HashSet<ResourceLocation>();
        var common=read(root,images);
        var map=new HashMap<String,List<Layer>>();
        assemblies.forEach((id,file)->{
            if (file.has("media")) map.put(id,read(file,images));
        });
        return new MediumBook(common,Map.copyOf(map),Set.copyOf(images));
    }
    private static List<Layer> read(JsonObject file,Set<ResourceLocation> images) {
        if (!file.has("media")) return List.of();
        var rows=array(file,"media");
        check(rows.size()<=256,"Too many medium layers");
        var out=new ArrayList<Layer>();
        for (var row:rows) {
            check(row.isJsonObject(),"Expected a medium layer");
            var o=row.getAsJsonObject();
            fields(o,"era","device","id","bind","kind","resource","tag","texture","tint","light","viscosity",
                    "temperature","phase","speed","travel","opacity","shimmer");
            var device=text(o,"device","");
            boolean known=device.isEmpty();
            for (var face:InstrumentRack.Face.values()) known|=device.equals(face.id());
            for (var shape:ControlRack.Shape.values()) known|=device.equals(shape.id());
            check(known,"Unknown medium device "+device);
            String id=text(o,"id",""),bind=text(o,"bind","");
            for (var name:List.of(id,bind)) check(name.isEmpty() || name.matches("[a-z][a-z0-9_.-]{0,63}"),"Bad device or content name");
            if (!bind.isEmpty()) {
                boolean control=false;
                for (var shape:ControlRack.Shape.values()) control|=device.equals(shape.id());
                check(control,"Only a named control may add a separate witness glass");
                check(!o.has("kind") && !o.has("resource") && !o.has("tag"),"Bind before selecting a resource");
                check(bind.matches("tank|charge|load|wear|(?:item|tank|charge)\\.[0-9]{1,3}\\.[0-9]{1,5}|extra\\.[a-z0-9_.-]+"),
                        "Unknown witness source "+bind);
            }
            var image=o.has("texture")?ResourceLocation.parse(string(o,"texture")):null;
            if (image!=null) {
                check(image.getPath().matches("textures/[a-z0-9_./-]+\\.png") && !image.getPath().contains(".."),
                        "Use a texture path inside a resource pack");
                images.add(image);
            }
            String rgb=text(o,"tint","");
            check(!o.has("tint") || rgb.matches("[a-fA-F0-9]{6}"),"Expected an RGB tint");
            out.add(new Layer(o.has("era")?value(Era.class,string(o,"era")):null,device,id,bind,
                    o.has("kind")?value(PanelResource.Kind.class,string(o,"kind")):null,
                    o.has("resource")?ResourceLocation.parse(identifier(string(o,"resource"))):null,
                    o.has("tag")?ResourceLocation.parse(identifier(string(o,"tag"))):null,image,
                    rgb.isEmpty()?null:Integer.parseInt(rgb,16),
                    o.has("light")?integer(o,"light",0,15):-1,
                    o.has("viscosity")?integer(o,"viscosity",1,10000000):-1,
                    o.has("temperature")?integer(o,"temperature",0,100000):-1,
                    o.has("phase")?value(Phase.class,string(o,"phase")):null,
                    number(o,"speed",0,12,-1),number(o,"travel",0,3,-1),
                    number(o,"opacity",.1,1,-1),number(o,"shimmer",0,2,-1)));
        }
        return List.copyOf(out);
    }

    MediumBook validate(RackSpec<InstrumentRack.Dial> dials,RackSpec<ControlRack.Switch> switches) {
        for (var layer:shared) {
            if (layer.id.isEmpty()) continue;
            boolean valid=known(layer,dials.defaults(),switches.defaults());
            if (!valid) for (var key:dials.custom().keySet()) {
                if (known(layer,dials.forRig(key),switches.forRig(key))) { valid=true;break; }
            }
            if (!valid) for (var key:switches.custom().keySet()) {
                if (known(layer,dials.forRig(key),switches.forRig(key))) { valid=true;break; }
            }
            check(valid,"Unknown fitting "+layer.id);
        }
        local.forEach((rig,layers)->{
            for (var layer:layers) if (!layer.id.isEmpty())
                check(known(layer,dials.forRig(rig),switches.forRig(rig)),"Unknown fitting "+layer.id+" on "+rig);
        });
        return this;
    }

    private static boolean known(Layer rule,List<InstrumentRack.Dial> dials,List<ControlRack.Switch> switches) {
        for (var d:dials) if (rule.id.equals(d.id()) && (rule.device.isEmpty() || rule.device.equals(d.face().id()))) return true;
        for (var s:switches) if (rule.id.equals(s.id()) && (rule.device.isEmpty() || rule.device.equals(s.shape().id()))) return true;
        return false;
    }
}
