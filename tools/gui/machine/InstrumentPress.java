package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Maintainer command in tools/gui/machine/README.md. No AWT or texture generation in the game. */
public final class InstrumentPress {
    public static void main(String[] args) throws Exception {
        var path=Path.of(args[0]);
        boolean check=args.length==2 && args[1].equals("--check");
        if (!check) Files.createDirectories(path);
        var sheet=new BufferedImage(SIZE,SIZE,BufferedImage.TYPE_INT_ARGB);
        var g=sheet.createGraphics();
        int high=0;
        for(var s:values()){
            BufferedImage tile=switch(s) {
                case STOCK, PIPE, CHAMBER, GLASS, FIRE, SCALE_BEAM, BATTERY, CURSOR, CELL, LINE, SCALE_TICK,
                     FRAME, SIEVE, STONE, FLECK, SHACKLE, FLYWHEEL, WOOD_HANDLE, ROD, TURN, TRAY -> new WorkshopDies(s).draw(s);
                case PISTON, PLATEN, AXLE, SPROCKET, FAN, GLOBE, COIL, RAKE, GATE, LENS, BELLOWS, BLADE, VIAL,
                     ANVIL, HEAT, WHEEL, ARC, GEM, SPARK, TOOTH, RUNNER, BELTING, ROLLER, VALVE, WINDING, BOOK,
                     NET, REED, WICK -> new ProcessDies(s).draw(s);
                case SAIL, LOUVRE, CANOPY, EYELET, FABRIC, SHUTTLE, CUT, SEDIMENT, AUGER, BOILER, SAW, REAGENT,
                     REFLECTOR -> new TradeDies(s).draw(s);
                default -> new CabinetDies(s).draw(s);
            };
            g.drawImage(tile,s.u,s.v,null);
            high=Math.max(high,s.v+tile.getHeight());
        }
        g.dispose();
        System.out.println(values().length+" dies used "+high+" / "+SIZE+" rows");
        CastingDies.make(path,check);
        publish(sheet,path.resolve("hardware.png"),check);
        publish(CabinetDies.cabinet(),path.resolve("cabinet.png"),check);
        for(var era:EraDies.values()) publish(FittingsPress.sheet(era),path.resolve(era.asset+".png"),check);
    }

    static void publish(BufferedImage art,Path path,boolean check) throws Exception {
        if (!check) {
            if (!ImageIO.write(art,"png",path.toFile())) throw new IllegalStateException("PNG writer unavailable");
            return;
        }
        var actual=ImageIO.read(path.toFile());
        if (actual==null || actual.getWidth()!=art.getWidth() || actual.getHeight()!=art.getHeight())
            throw new IllegalStateException("Invalid dimensions for "+path);
        for(int y=0;y<art.getHeight();y++) for(int x=0;x<art.getWidth();x++)
            if (art.getRGB(x,y)!=actual.getRGB(x,y)) throw new IllegalStateException("Stale "+path+" at "+x+", "+y);
        System.out.println("Verified "+path.getFileName()+" ("+art.getWidth()+" x "+art.getHeight()+")");
    }
}
