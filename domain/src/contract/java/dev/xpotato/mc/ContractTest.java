package dev.xpotato.mc;

import dev.xpotato.mc.materials.Catalog;
import dev.xpotato.mc.domain.Planner.*;
import static dev.xpotato.mc.domain.Planner.one;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

public final class ContractTest {
    static void expect(boolean ok) { if (!ok) throw new AssertionError(); }
    static Input input(String id) { return new Input(1, 0, "mat:" + id, 1, 1, true); }
    static BigDecimal value(Catalog c, String spec, String prop) {
        return c.lookup("mat:" + spec, "mat:" + prop).orElseThrow().number();
    }
    public static void main(String[] args) throws IOException {
        HeatTest.verify();
        var flow=new dev.xpotato.mc.domain.RiverFlow(1,-3,4,new dev.xpotato.mc.materials.FlowSection(2,10));
        expect(flow.velocityX()==-3 && flow.velocityZ()==4);
        expect(dev.xpotato.mc.domain.RiverFlow.UNKNOWN.sample(0,0,0).isEmpty());
        var air=new dev.xpotato.mc.domain.Atmosphere(80,288.15,101325,.5,3,0,-4);
        expect(air.horizontalSpeedMps()==5 && air.airDensityKgPerM3()>1.20 && air.airDensityKgPerM3()<1.225);
        try { new dev.xpotato.mc.domain.Atmosphere(0,300,101325,1.1,0,0,0); throw new AssertionError(); }
        catch (IllegalArgumentException expected) {}
        String data;
        try (var s = ContractTest.class.getResourceAsStream("/materials.tsv")) {
            data = new String(s.readAllBytes(), StandardCharsets.UTF_8);
        }
        var c = Catalog.readFixture(new StringReader(data));
        expect(c.specs().size() == 6);
        var ink = new Minimum("mat:ink_suitability","score_0_5","test:ink",BigDecimal.valueOf(3));
        expect(one(c,input("paper_plain"),ink) == Reason.QUALITY);
        expect(one(c,input("missing"),ink) == Reason.UNKNOWN);
        var paper = input("paper_washed");
        Plan plan = (Plan)one(c,paper,ink);
        expect(plan.current(c,paper));
        expect(!plan.current(new Catalog(2,c.specs()),paper));
        expect(!plan.current(c,new Input(1,1,paper.spec(),1,1,true)));
        expect(one(c,paper,new Minimum(ink.property(), ink.unit(), "test:wire", ink.threshold()))
                == Reason.INCOMPATIBLE);
        expect(value(c,"glass_annealed","transmittance").equals(value(c,"glass_raw","transmittance")));
        expect(value(c,"glass_annealed","residual_stress_magnitude")
                .compareTo(value(c,"glass_raw","residual_stress_magnitude")) < 0);
        expect(value(c,"cu_refined","resistivity").compareTo(value(c,"cu_standard","resistivity")) < 0);
        try {
            Catalog.readFixture(new StringReader(data + data.lines().skip(1).findFirst().orElseThrow()));
            throw new AssertionError("accepted duplicate");
        } catch (IOException expected) { expect(expected.getMessage().contains("duplicate")); }
        BindingTest.run(c);
        YieldTest.run();
        TimedJobTest.run();
        MetalRouteTest.run();
        System.out.println("All contract checks passed");
    }
}
