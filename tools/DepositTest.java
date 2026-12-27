package dev.xpotato.mc.neoforge;

import java.util.*;
import static dev.xpotato.mc.neoforge.MineralIndex.*;

public class DepositTest {
    record P(int x,int y,int z) {}
    static Entry get(String name) {
        return ALL.stream().filter(e->e.id().equals(name)).findFirst().orElseThrow();
    }
    static Set<P> plan(String id,int seed,int rate,boolean reverse) {
        var e=get(id);
        Set<P> points=new HashSet<>();
        for(int i=0;i<1024;i++) {
            int k=reverse ? 1023-i : i;
            int x=k%32-16,z=k/32-16;
            DepositPattern.chunk(e,seed,x,z,1,rate,(a,b,c)->{
                if ((a>>4)!=x || (c>>4)!=z) throw new AssertionError("foreign chunk");
                points.add(new P(a,b,c));
            });
        }
        return points;
    }
    public static void main(String[] args) {
        if(ALL.size()!=42) throw new AssertionError();
        for (var e:ALL) {
            Set<P> body=new HashSet<>();
            for(int cx=-1;cx<=0;cx++) for(int cz=-1;cz<=0;cz++)
                DepositPattern.body(e,0L,0,0,0,cx,cz,(x,y,z)->body.add(new P(x,y,z)));
            if(body.size()!=e.size()) throw new AssertionError(e.id()+" "+body);
        }
        for(int seed:new int[]{0,42,-731,20261227}) {
            int total=0;
            for(var e:ALL) {
                if(Set.of("zinc","lead").contains(e.id())) continue;
                var normal=plan(e.id(),seed,100,false);
                if(normal.isEmpty() || !normal.equals(plan(e.id(),seed,100,true))
                    || !plan(e.id(),seed,0,false).isEmpty()
                    || !plan(e.id(),seed,400,false).containsAll(normal)) throw new AssertionError(e.id());
                total+=normal.size();
            }
            for(var pair:List.of(List.of("pyrite","chalcopyrite"),List.of("galena","sphalerite"))) {
                var rim=plan(pair.get(0),seed,100,false);
                var core=plan(pair.get(1),seed,100,false);
                long close=rim.stream().filter(p->core.stream().anyMatch(q->Math.abs(p.x-q.x)<=5
                        && Math.abs(p.z-q.z)<=5 && Math.abs(p.y-q.y)<=1)).count();
                if(close<rim.size()*0.95) throw new AssertionError(pair.toString());
            }
            System.out.println("Seed "+seed+" shaped base points before terrain filters: "+total);
        }
    }
}
