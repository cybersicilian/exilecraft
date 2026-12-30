package trial;

final class Flight {
    static double drag(int density,boolean spear){
        return spear?1:1/(1+Math.max(0,density)/1000d);
    }
    static double blast(double power,double radius,double distance){
        return radius<=0?0:power*Math.max(0,1-distance/(2*radius));
    }
    static int reload(String weapon,int ticks,int amount){
        return weapon.equals("nailgun")?15+ticks*((amount+9)/10)+20:ticks;
    }
    static boolean contiguous(long now,long last){return now>=last&&now-last<=1;}
    static int transfer(int max,int held,int available,int units,int step){
        if(held<0||held>=max||units<1||step<1||available<1)return 0;
        return Math.min(Math.min(available,step),(max-held)/units);
    }
    static int air(int stored,int external){return (int)Math.min(Integer.MAX_VALUE,(long)stored+external);}
    static boolean inReach(double distance,double alignment){return distance<=5&&alignment>=Math.cos(Math.toRadians(20));}
    static void check(){
        assert contiguous(11,10)&&!contiguous(12,10)&&!contiguous(10,11);
        for(int n=0;n<=40;n++)for(int available=0;available<=64;available++){
            int left=n,stock=available;
            for(int step=0;step<4;step++){
                int moved=transfer(40,left,stock,1,10);
                assert moved>=0&&moved<=10;left+=moved;stock-=moved;
                assert left<=40&&stock>=0&&left+stock==n+available;
            }
            assert left==Math.min(40,n+available);
        }
        assert transfer(20000,0,16,20000,16)==1&&transfer(20000,1,16,20000,16)==0;
        System.out.println("PASS 2665 interrupted and complete cartridge budgets, stale ticks, single tank debit");
        assert inReach(5,1)&&!inReach(5.01,1)&&!inReach(4,Math.cos(Math.toRadians(21)));

        assert drag(1000,false)==.5 && drag(1000,true)==1 && drag(-1,false)==1;
        assert blast(20,4,4)==10 && blast(20,4,8)==0 && blast(20,4,9)==0;
        assert reload("nailgun",15,1)==50 && reload("nailgun",15,40)==95;
        assert air(3,2)==5 && air(Integer.MAX_VALUE,10)==Integer.MAX_VALUE;
        System.out.println("PASS fluid drag, blast falloff, reload segments and air budgeting");
    }
}
