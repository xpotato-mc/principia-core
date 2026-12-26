package dev.xpotato.mc.insight;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.xpotato.mc.insight.search.MetalRoute;
import dev.xpotato.mc.neoforge.MetalRecipes;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;

final class MetalCommands {
    static void add(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("plan")
            .then(Commands.argument("from", ResourceLocationArgument.id())
            .then(Commands.argument("to", ResourceLocationArgument.id())
            .then(Commands.argument("quantity", IntegerArgumentType.integer(1,1000000))
            .then(Commands.argument("tier", IntegerArgumentType.integer(1)).executes(c -> {
                var source = c.getSource();
                var route = MetalRoute.plan(MetalRecipes.definitions(source.getServer()),
                        ResourceLocationArgument.getId(c,"from").toString(),
                        ResourceLocationArgument.getId(c,"to").toString(),
                        IntegerArgumentType.getInteger(c,"quantity"), IntegerArgumentType.getInteger(c,"tier"));
                if (route.isEmpty()) {
                    source.sendFailure(Component.translatableWithFallback("insight.no_path","No compatible route within search limits"));
                    return 0;
                }
                for (var step : route) {
                    var r = step.recipe();
                    var plan = step.plan();
                    source.sendSuccess(() -> Component.translatableWithFallback("insight.plan",
                            "%s T%s | %s ×%s → %s ×%s + %s ×%s | loss %s MU, carry %s/%s MU",
                            r.machine(),r.tier(),r.input(),plan.consume(),r.product(),plan.products(),r.scrap(),plan.scraps(),
                            plan.lossMu(),plan.next().product(),plan.next().scrap()), false);
                }
                return route.size();
            }))))));
    }
}
