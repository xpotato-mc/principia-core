package dev.xpotato.mc;

import static dev.xpotato.mc.ContractTest.expect;

final class MetalRouteTest {
    static void run() {
        var roll = new dev.xpotato.mc.domain.MetalRecipe("test:roll",1,"test:roller",1,"test:cu",
                "test:ingot",144,"test:sheet",108,144,"test:scrap",18,18,18);
        var cut = new dev.xpotato.mc.domain.MetalRecipe("test:cut",1,"test:cutter",2,"test:cu",
                "test:sheet",144,"test:wire",144,36,"test:scrap",0,18,0);
        var routes = java.util.List.of(cut,roll);
        var path = dev.xpotato.mc.domain.MetalRoute.plan(routes,"test:ingot","test:wire",12,2);
        expect(path.size()==2 && path.getFirst().plan().consume()==4 && path.getFirst().plan().scraps()==4);
        expect(path.getFirst().plan().lossMu()==72 && path.getLast().plan().products()==12);
        expect(dev.xpotato.mc.domain.MetalRoute.plan(routes,"test:ingot","test:wire",12,1).isEmpty());
    }
}
