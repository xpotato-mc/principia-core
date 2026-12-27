package dev.xpotato.mc.neoforge;

public class MineralBudgetTest {
    public static void main(String[] args) {
        int samples=100000;
        for (var e:MineralIndex.ALL) for (int tier:new int[]{1,2}) {
            long total=0;
            for (int i=0;i<samples;i++) {
                int x=i%500-250, z=i/500-100;
                int n=MineralBudget.count(e,420L,x,z,tier,100);
                if (MineralBudget.count(e,420L,x,z,tier,0)!=0
                        || MineralBudget.count(e,420L,x,z,tier,400)<n
                        || MineralBudget.count(e,420L,x,z,tier,100)!=n)
                    throw new AssertionError(e.id());
                total+=n;
            }
            if (Math.abs(total-samples*tier*e.weight()/100)>800)
                throw new AssertionError(e.id()+" "+total);
        }
        System.out.println("Verified 35 minerals in both tiers over 100000 chunk coordinates");
    }
}
