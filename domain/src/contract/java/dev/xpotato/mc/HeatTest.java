package dev.xpotato.mc;

import dev.xpotato.mc.domain.HeatExchange;
import dev.xpotato.mc.domain.HeatExchange.Body;
import dev.xpotato.mc.materials.ThermalProperties;
import static dev.xpotato.mc.ContractTest.expect;

final class HeatTest {
    static void verify() {
        var copper = ThermalProperties.reference("mat:cu_reference").orElseThrow();
        var warm = Body.of(310, 2, copper);
        var cold = new Body(290, 770);
        expect(warm.capacityJPerK() == 770);
        var step = HeatExchange.tick(warm, cold, 10, true, true);
        expect(step.transferredJ() == 10);
        var reverse = HeatExchange.tick(cold, warm, 10, true, true);
        expect(reverse.transferredJ() == -10 && reverse.first().equals(step.second()));
        for (boolean first : new boolean[]{true,false}) {
            var idle = HeatExchange.tick(warm, cold, 10, first, !first);
            expect(idle.transferredJ() == 0 && idle.first() == warm && idle.second() == cold);
        }
        var finalState = HeatExchange.tick(warm, cold, Double.MAX_VALUE, true, true);
        expect(finalState.first().kelvin() == 300 && finalState.second().kelvin() == 300);
        var rng = new java.util.Random(42);
        for (int i=0; i<10000; i++) {
            var a = new Body(rng.nextDouble(1,2000), rng.nextDouble(.1,10000));
            var b = new Body(rng.nextDouble(1,2000), rng.nextDouble(.1,10000));
            var r = HeatExchange.tick(a,b,rng.nextDouble(0,100000),true,true);
            double initial = a.kelvin()*a.capacityJPerK() + b.kelvin()*b.capacityJPerK();
            double after = r.first().kelvin()*a.capacityJPerK() + r.second().kelvin()*b.capacityJPerK();
            expect(Math.abs(initial-after) <= initial*1e-12);
            expect((a.kelvin()-b.kelvin())*(r.first().kelvin()-r.second().kelvin()) >= 0);
        }
        System.out.println("Heat transfer checks passed");
    }
}
