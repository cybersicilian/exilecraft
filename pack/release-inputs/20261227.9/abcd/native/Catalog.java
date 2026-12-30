package trial;
import java.util.*;
import static trial.Mechanics.*;
final class Catalog {
    static final Set<String> PARTS=Set.of("ballistazooka","big_bayonet","gatling_drum","launcher_auto","nail","nail_steel","nailgun_splitter","press_form_gatling","rocket","rocket_small","round_gatling","round_gatling_blank","round_gatling_piercing","scope","shell_gatling","spear","steam_engine","stock","tank_empty","tank_lava","tank_water");
    static final FireRules FIRE=new FireRules(Set.of("aether:the_aether","exile_scp:the_quiet","cyberspace:cyberspace_dimension","cyberspace:public_cyberspace_dimension","ae2:spatial_storage","irons_spellbooks:pocket_dimension","neovitae:dungeon"),96,10,50);
    static final List<Leach> RECIPES=List.of(
        new Leach("chemicalextractor","#c:cells/heavywater","#minecraft:water",4800,400,750,"nuclearscience:celldeuterium"),
        new Leach("chemicalextractor","#c:cells/empty","#minecraft:water",4800,400,750,"nuclearscience:cellheavywater"),
        new Leach("radioactiveprocessor","nuclearscience:irradiatedblockpetrifiedwood","#minecraft:water",100,300,480,"minecraft:coal"),
        new Leach("radioactiveprocessor","nuclearscience:irradiatedblocksoil","#minecraft:water",100,300,480,"minecraft:dirt"),
        new Leach("radioactiveprocessor","#c:raw_materials/thorium","#c:sulfuric_acid",1000,300,480,"nuclearscience:thorianitedust"));
    static final Map<String,Weapon> GUNS=Map.of("nailgun",
        new Weapon("nailgun",40,1,2,15,1.0,-2.0,List.of(new Round("cgs:nail",5.0,20.0,1200,0,0,0,false,false,0),new Round("cgs:nail_steel",8.0,20.0,1200,0,0,0,false,false,0)),Map.ofEntries(Map.entry("cgs:stock","ntgl:stock"),Map.entry("cgs:nailgun_splitter","ntgl:barrel"),Map.entry("cgs:steam_engine","cgs:engine"))),"gatling",
        new Weapon("gatling",100,1,5,50,1.2,-2.0,List.of(new Round("cgs:round_gatling",8.0,50.0,180,0,0,0,false,false,0),new Round("cgs:round_gatling_piercing",12.0,50.0,180,0,0,2,false,false,0)),Map.ofEntries(Map.entry("cgs:gatling_drum","ntgl:magazine"),Map.entry("cgs:steam_engine","cgs:engine"))),"blazegun",
        new Weapon("blazegun",20000,200,3,40,5.0,0.0,List.of(new Round("cgs:burnable",2.0,2.0,50,0,0,0,false,false,0),new Round("cgs:blaze_cake",2.0,2.0,30,0,0,0,false,false,0)),Map.ofEntries(Map.entry("cgs:steam_engine","cgs:engine"))),"launcher",
        new Weapon("launcher",4,1,4,70,3.0,-0.1,List.of(new Round("cgs:rocket",5.0,4.0,1200,4,20,0,false,true,1.0),new Round("cgs:rocket_small",1.0,8.0,120,3,8,0,false,false,0.1),new Round("cgs:spear",20.0,3,1200,0,0,0,true,false,0)),Map.ofEntries(Map.entry("cgs:scope","ntgl:scope"),Map.entry("cgs:big_bayonet","ntgl:muzzle"),Map.entry("cgs:launcher_auto","ntgl:magazine"),Map.entry("cgs:ballistazooka","ntgl:magazine"))));
}
