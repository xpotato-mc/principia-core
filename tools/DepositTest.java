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
    static void checkLodes(long seed) {
        int large=0,medium=0,maxChunks=0;
        for(String id:List.of("limestone","dolomite","sulfur","tungsten","garnet","fluorite","cinnabar","chalcopyrite")) {
            var e=get(id);
            for(int percent:new int[]{0,1,75,100,200,400}) for(int tier:new int[]{1,2}) {
                int[] counts=new int[4];
                for(int a=-4;a<4;a++) for(int b=-4;b<4;b++) {
                    int x0=a*8,z0=b*8;
                    var lode=DepositPattern.Lode.plan(e,seed,x0,z0,tier,percent);
                    var body=new HashSet<P>();
                    var touched=new HashSet<Long>();
                    for(int i=0;i<64;i++) {
                        int x=x0+i%8,z=z0+i/8;
                        if(lode!=null) lode.emit(x,z,(u,h,v,normal,local)->{
                            if(normal || !local || u>>4!=x || v>>4!=z || !DepositPattern.rich(seed,x,z)
                                    || !body.add(new P(u,h,v))) throw new AssertionError("invalid emission "+lode);
                            touched.add(((long)x<<32)^Integer.toUnsignedLong(z));
                        });
                        for(int pass=0;pass<2;pass++) {
                            int index=pass*2;
                            DepositPattern.regional(e,seed,x,z,tier,percent,true,pass==1,(u,h,v,normal,local)->{
                                if(normal) counts[index]++;
                                if(local) counts[index+1]++;
                            });
                        }
                    }
                    if(lode==null) continue;
                    if(body.size()!=lode.budget() || percent==0) throw new AssertionError("budget "+lode);
                    if(lode.budget()>=128) {
                        long middle=body.stream().filter(p->{
                            int i=(lode.swap()?p.x-x0*16:p.z-z0*16)-lode.start();
                            return i>=lode.length()/4 && i<3*lode.length()/4;
                        }).count();
                        if(middle*2<=body.size()) throw new AssertionError("sparse centre "+lode);
                        if(touched.size()<4) throw new AssertionError("short vein");
                        large++;
                    } else medium++;
                    maxChunks=Math.max(maxChunks,touched.size());
                    var reverse=new HashSet<P>();
                    for(int i=63;i>=0;i--) {
                        int x=x0+i%8,z=z0+i/8;
                        var plan=DepositPattern.Lode.plan(e,seed,x,z,tier,percent);
                        if(!lode.equals(plan)) throw new AssertionError("inconsistent plan "+seed);
                        plan.emit(x,z,(u,h,v,n,l)->reverse.add(new P(u,h,v)));
                    }
                    if(!reverse.equals(body)) throw new AssertionError("chunk order");
                    var queue=new ArrayDeque<P>();
                    var first=body.iterator().next();
                    body.remove(first); queue.add(first);
                    while(!queue.isEmpty()) {
                        var p=queue.remove();
                        for(int delta:new int[]{-1,1}) {
                            for(var q:List.of(new P(p.x+delta,p.y,p.z),new P(p.x,p.y+delta,p.z),new P(p.x,p.y,p.z+delta)))
                                if(body.remove(q)) queue.add(q);
                        }
                    }
                    if(!body.isEmpty()) throw new AssertionError("disconnected "+lode);
                }
                // Small bodies can cross the outer perimeter of the sampled window.
                if(counts[0]!=counts[2] || Math.abs(counts[1]-counts[3])>Math.max(25,counts[1]/50))
                    throw new AssertionError("window drift "+id+" "+Arrays.toString(counts));
            }
        }
        if(large==0 || medium==0) throw new AssertionError("coverage");
        System.out.println("LODE_OK seed="+seed+" medium="+medium+" large="+large+" maxChunks="+maxChunks);
    }
    public static void main(String[] args) {
        checkLodes(42);
        new SplittableRandom(20261229).longs(3).forEach(DepositTest::checkLodes);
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
