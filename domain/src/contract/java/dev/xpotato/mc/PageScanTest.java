package dev.xpotato.mc;

import dev.xpotato.mc.insight.search.PageScan;
import java.util.stream.IntStream;
import static dev.xpotato.mc.ContractTest.expect;

final class PageScanTest {
    static void run() {
        var roll = new dev.xpotato.mc.domain.MetalRecipe("test:roll",1,"test:roller",1,"test:cu",
                "test:ingot",144,"test:sheet",108,144,"test:scrap",18,18,18);
        var cut = new dev.xpotato.mc.domain.MetalRecipe("test:cut",1,"test:cutter",2,"test:cu",
                "test:sheet",144,"test:wire",144,36,"test:scrap",0,18,0);
        var routes = java.util.List.of(cut,roll);
        var path = dev.xpotato.mc.insight.search.MetalRoute.plan(routes,"test:ingot","test:wire",12,2);
        expect(path.size()==2 && path.getFirst().plan().consume()==4 && path.getFirst().plan().scraps()==4);
        expect(path.getFirst().plan().lossMu()==72 && path.getLast().plan().products()==12);
        expect(dev.xpotato.mc.insight.search.MetalRoute.plan(routes,"test:ingot","test:wire",12,1).isEmpty());
        var full = new PageScan<>(IntStream.range(0, 100000).iterator(), n -> true, 5);
        expect(full.step(256, Long.MAX_VALUE) == 6 && full.hasNext() && !full.pending());
        expect(full.step(256, Long.MAX_VALUE) == 0 && full.at(4) == 4);
        full.next();
        expect(full.count() == 1 && full.at(0) == 5 && full.step(256, Long.MAX_VALUE) == 5);
        full.previous();
        expect(full.page() == 0 && full.at(0) == 0 && full.step(256, Long.MAX_VALUE) == 0);
        var sparse = new PageScan<>(IntStream.range(0, 100000).iterator(), n -> n == 99999, 5);
        int checked = 0;
        while (sparse.pending()) {
            int n = sparse.step(256, 1_500_000);
            expect(n > 0 && n <= 256);
            checked += n;
        }
        expect(checked == 100000 && sparse.count() == 1 && sparse.at(0) == 99999 && !sparse.hasNext());
        var empty = new PageScan<>(IntStream.empty().iterator(), n -> true, 5);
        expect(!empty.pending() && empty.count() == 0 && empty.step(256, Long.MAX_VALUE) == 0);
    }
}
