package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_legends.emporium.BoulCity.Ward;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Local block coordinates. The same plan drives construction, hit targets, exhibit placement and route checks. */
final class WardPlan {
    enum Piece { TILE, DARK, CARVED, CRACKED, BRASS, WOOD, BEAM, COLUMN, STACK, DESK, LAMP, REGISTER,
        SCALE, BELL, PENDULUM, NORTH, SOUTH, EAST, WEST }
    enum Use { STREET, CASES, EXHIBIT, SHOP, STORES }
    record Stop(BlockPos at,Use use,int index) {}
    static final int X=10,Z=13;
    final Ward ward;
    final BlockPos base,entry,exit;
    final int height;
    final Map<BlockPos,Piece> blocks=new LinkedHashMap<>();
    final List<Stop> stops=new ArrayList<>();

    // Stable plots independent of enum ordering. Keep the archive, cases, warehouse and private gallery untouched.
    WardPlan(Ward ward) {
        this.ward=ward;
        int plot=switch (ward) {
            case LIBRARY -> 0; case MILL -> 1; case COURT -> 2; case DEPTHS -> 3;
            case OFFICE -> 4; case HOMES -> 5; case MARKET -> 6;
        };
        base=new BlockPos(plot*64,ward==Ward.DEPTHS?56:64,-704);
        height=switch (ward) {
            case LIBRARY -> 20; case MILL,DEPTHS -> 17; case COURT -> 14; default -> 10;
        };
        int rise=ward==Ward.DEPTHS?8:0;
        entry=base.offset(0,1+rise,10);
        exit=base.offset(0,1+rise,12);
        shell();
        switch (ward) {
            case LIBRARY -> library();
            case MILL -> mill();
            case COURT -> court();
            case DEPTHS -> depths();
            case OFFICE -> vault();
            case HOMES -> homes();
            case MARKET -> exchange();
        }
        stop(0,1+rise,12,Use.STREET,-1,Piece.REGISTER);
    }
    boolean contains(BlockPos at) {
        int y=at.getY()-base.getY();
        return y>=0 && y<=height && Math.abs(at.getX()-base.getX())<=X && Math.abs(at.getZ()-base.getZ())<=Z;
    }
    private void put(int x,int y,int z,Piece piece) { blocks.put(new BlockPos(x,y,z),piece); }
    private void stop(int x,int y,int z,Use use,int index,Piece piece) {
        put(x,y,z,piece);
        stops.add(new Stop(new BlockPos(x,y,z),use,index));
    }
    private void cases(int x,int z) { stop(x,1,z,Use.CASES,-1,Piece.REGISTER); }
    private void exhibit(int i,int x,int y,int z,Piece piece) { stop(x,y,z,Use.EXHIBIT,i,piece); }

    private void shell() {
        Piece wall=switch (ward) {
            case LIBRARY -> Piece.STACK;
            case MILL -> Piece.CARVED;
            case COURT,HOMES,MARKET -> Piece.WOOD;
            case OFFICE -> Piece.DARK;
            case DEPTHS -> Piece.CRACKED;
        };
        for (int x=-X;x<=X;x++) for (int z=-Z;z<=Z;z++) {
            int u=Math.abs(x),v=Math.abs(z);
            boolean rib=z%6==0 || v==Z;
            boolean rim=u==X || v==Z;
            Piece floor=u==2 || u+v==8 ? Piece.BRASS : u<2 ? Piece.DARK : (x+z)%4==0 ? Piece.CARVED : Piece.TILE;
            if (ward==Ward.OFFICE && u>2) floor=(u+v)%2==0?Piece.DARK:Piece.CARVED;
            if (ward==Ward.DEPTHS) floor=(x*x+v)%5==0?Piece.CRACKED:Piece.DARK;
            put(x,0,z,floor);
            put(x,height,z,rib ? Piece.BEAM : u==0 && v%4==0 ? Piece.LAMP : wall);
            if (rim) for (int y=1;y<height;y++) {
                boolean upright=u==X?rib:x%4==0;
                put(x,y,z,upright && y%6==3 ? Piece.LAMP : y%5==0 ? Piece.BEAM :
                        upright ? Piece.COLUMN : wall);
            }
            if (!rim && rib && u>=5) for (int y=0;y<(u-3)/2;y++)
                put(x,height-1-y,z,y==0 ? Piece.BEAM : Piece.BRASS);
        }
    }

    private void library() {
        // A clockwise square spiral. Two treads across, with level reading bays at the corners.
        int x=5,z=5,y=0;
        for (var dir:List.of(Direction.NORTH,Direction.WEST,Direction.SOUTH,Direction.EAST)) {
            Piece stair=Piece.valueOf(dir.name());
            for (int step=0;step<10;step++) {
                x+=dir.getStepX(); z+=dir.getStepZ();
                boolean climb=step==1 || step==4 || step==7;
                if (climb) y++;
                int dx=dir.getStepZ()==0?0:Integer.signum(x);
                int dz=dir.getStepX()==0?0:Integer.signum(z);
                for (int i=0;i<2;i++) put(x+dx*i,y,z+dz*i,climb?stair:Piece.WOOD);
            }
            int a=Integer.signum(x),b=Integer.signum(z);
            for (int i=0;i<=3;i++) for (int j=0;j<=3;j++) put(x+a*i,y,z+b*j,Piece.WOOD);
            exhibit(y/3-1,x+a*2,y+1,z+b*2,Piece.DESK);
            put(x+a*3,y+1,z+b*2,Piece.LAMP);
        }
        for (int side:new int[]{-1,1}) for (int i=-3;i<=3;i++)
            for (int h=1;h<height;h++) put(side*9,h,i,h%4==0 ? Piece.BRASS : Piece.STACK);
        for (int i=-3;i<=3;i++) for (int h=1;h<height;h++)
            put(i,h,-12,h%4==0 ? Piece.BEAM : Piece.STACK);
        exhibit(4,0,1,-11,Piece.DESK);
        exhibit(5,-6,1,8,Piece.BELL);
        cases(0,1);
    }

    private void mill() {
        for (int i=0;i<4;i++) {
            int side=i%2==0?-1:1,z=i<2?5:-2;
            for (int x=5;x<=9;x++) for (int d=-2;d<=2;d++) {
                put(side*x,1,z+d,Piece.DARK);
                if (Math.abs(d)==2 && x%2==1) for (int h=2;h<=8;h++)
                    put(side*x,h,z+d,h==7 ? Piece.LAMP : Piece.BRASS);
                put(side*x,9,z+d,Piece.CARVED);
            }
            exhibit(i,side*4,1,z,Piece.SCALE);
        }
        for (int x=-7;x<=7;x++) for (int y=1;y<=14;y++)
            if (Math.abs(x)>=5 || y>11) put(x,y,-10,y%4==0 ? Piece.BRASS : Piece.COLUMN);
        exhibit(4,0,1,-7,Piece.BELL);
        cases(2,7);
    }

    private void court() {
        for (int x=-9;x<=9;x++) for (int z=-10;z<=9;z++) {
            int u=Math.abs(x);
            int ring=(int)Math.floor(Math.hypot(x,z+3));
            if (ring<5 || ring>11 || z<-7 || u<2) continue;
            int tier=(ring-3)/2;
            for (int y=1;y<=tier;y++) put(x,y,z,Piece.WOOD);
            if (ring%2==1 && z!=0) put(x,tier+1,z,u>z+3 ? x>0?Piece.EAST:Piece.WEST : Piece.SOUTH);
        }
        for (int s:new int[]{-1,1}) {
            for (int y=1;y<=11;y++) put(6*s,y,-10,y%4==0?Piece.LAMP:Piece.COLUMN);
            exhibit(s<0?0:1,3*s,1,-6,Piece.DESK);
        }
        put(0,1,-6,Piece.BRASS);
        put(0,height-1,-6,Piece.LAMP);
        exhibit(2,0,1,-3,Piece.BELL);
        cases(0,6);
    }

    private void depths() {
        for (int z=0;z<=12;z++) for (int x=-3;x<=3;x++) {
            int h=Math.min(8,z+1);
            for (int y=1;y<=h;y++) put(x,y,z,z<8 && y==h ? Piece.SOUTH : Piece.CARVED);
            if (Math.abs(x)==3) {
                put(x,h+1,z,Piece.CRACKED);
                put(x,h+2,z,z%4==0?Piece.LAMP:Piece.CARVED);
            }
        }
        for (int z:new int[]{-2,-6,-10}) for (int x:new int[]{-5,5})
            for (int y=1;y<=12;y++) put(x,y,z,y==3?Piece.PENDULUM:y<5?Piece.CRACKED:Piece.COLUMN);
        for (int x=-4;x<=4;x++) for (int y=1;y<=11;y++)
            put(x,y,-11,Math.abs(x)==4||y>9?Piece.CARVED:Piece.DARK);
        exhibit(0,-3,1,-8,Piece.PENDULUM);
        cases(0,-8);
    }

    private void vault() {
        for (int i=0;i<4;i++) {
            int x=i%2==0?-6:6,z=i<2?5:-2;
            for (int a=-1;a<=1;a++) for (int b=-1;b<=1;b++) {
                put(x+a,1,z+b,Piece.CARVED);
                put(x+a,5,z+b,Piece.BRASS);
                if (a*b!=0) for (int h=2;h<=4;h++) put(x+a,h,z+b,h==4?Piece.LAMP:Piece.COLUMN);
            }
            exhibit(i,x-Integer.signum(x),1,z,Piece.DESK);
        }
        for (int x=-5;x<=5;x++) for (int h=1;h<=8;h++)
            if (Math.abs(x)>1 || h>4) put(x,h,-7,Math.abs(x)==2?Piece.BRASS:Piece.DARK);
        for (int s:new int[]{-1,1}) put(2*s,2,-6,Piece.SCALE);
        exhibit(4,0,1,-10,Piece.DESK);
        cases(2,8);
    }

    private void homes() {
        for (int i=0;i<3;i++) {
            int z=6-6*i;
            for (int x=-9;x<=-4;x++) for (int d=-2;d<=2;d++) {
                if (Math.abs(d)==2 || x==-4 && Math.abs(d)>0)
                    for (int y=1;y<=4;y++) put(x,y,z+d,y==3&&x%2==0?Piece.LAMP:Piece.BEAM);
                put(x,5,z+d,Piece.WOOD);
            }
            exhibit(i,-7,1,z,Piece.DESK);
            for (int x=3;x<=8;x++) put(x,1,z,x==5?Piece.DESK:Piece.NORTH);
        }
        for (int x=2;x<=8;x++) for (int z=-11;z<=-9;z++) put(x,0,z,Piece.WOOD);
        exhibit(3,2,1,-10,Piece.SCALE);
        cases(0,4);
    }

    private void exchange() {
        for (int i=0;i<8;i++) {
            int side=i%2==0?-1:1,z=7-4*(i/2);
            for (int d=-1;d<=1;d++) {
                put(5*side,1,z+d,Piece.WOOD);
                for (int x=4;x<=9;x++) put(x*side,5,z+d,x%2==0?Piece.BEAM:Piece.BRASS);
                if (d!=0) for (int y=2;y<5;y++) put(5*side,y,z+d,y==4?Piece.LAMP:Piece.BEAM);
            }
            exhibit(i,side*5,1,z,Piece.DESK);
        }
        for (int x=-3;x<=3;x++) for (int y=1;y<=6;y++)
            put(x,y,-11,Math.abs(x)==1?Piece.BEAM:y==4?Piece.BRASS:Piece.STACK);
        stop(0,1,-10,Use.SHOP,8,Piece.BELL);
        stop(4,1,-10,Use.STORES,-1,Piece.REGISTER);
        cases(-2,8);
    }
}
