package dev.xpotato.mc.insight.search;

import dev.xpotato.mc.domain.MetalRecipe;
import java.util.*;

/** Optional Core integration. Search by exact spec, not ore tags. One empty carry per machine. */
public final class MetalRoute {
    private MetalRoute() {}
    public record Step(MetalRecipe recipe, MetalRecipe.Plan plan) {}
    private record Node(String spec, MetalRecipe from, int depth) {}

    public static List<Step> plan(Collection<MetalRecipe> recipes, String input, String output, int quantity, int tier) {
        if (quantity <= 0 || input.equals(output)) return List.of();
        var queue = new ArrayDeque<Node>();
        var visited = new HashMap<String, Node>();
        var start = new Node(input, null, 0);
        queue.add(start);
        visited.put(input, start);
        int checks = 0;
        while (!queue.isEmpty() && !visited.containsKey(output)) {
            var current = queue.remove();
            if (current.depth() >= 8) continue;
            for (var r : recipes) {
                if (++checks > 65536) return List.of();
                if (r.tier() > tier || !r.input().equals(current.spec()) || visited.containsKey(r.product())) continue;
                if (current.from()!=null && (current.from().productSize()!=r.inputMu()
                        || !current.from().metal().equals(r.metal()))) continue;
                var node = new Node(r.product(), r, current.depth()+1);
                queue.add(node);
                visited.put(node.spec(), node);
                if (node.spec().equals(output)) break;
            }
        }
        var result = new ArrayList<Step>();
        for (var node = visited.get(output); node != null && node.from()!=null; ) {
            var r = node.from();
            long n = Math.ceilDiv((long)quantity * r.productSize(), r.productMu());
            if (n > Integer.MAX_VALUE) return List.of();
            quantity = (int)n;
            var plan = r.plan(r.machine(), tier, r.input(), quantity, quantity,
                    Integer.MAX_VALUE, Integer.MAX_VALUE, MetalRecipe.Carry.EMPTY);
            if (!(plan instanceof MetalRecipe.Plan valid)) return List.of();
            result.add(new Step(r,valid));
            node = visited.get(r.input());
        }
        Collections.reverse(result);
        return result;
    }
}
