package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.domain.Binding;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod("xpotato_core")
public final class XpotatoCore {
    public XpotatoCore(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        OreOverlap.register(modBus, container);
        MaterialComponents.register(modBus);
        Ores.register(modBus);
        modBus.addListener((net.neoforged.fml.event.lifecycle.InterModEnqueueEvent event) ->
                net.neoforged.fml.InterModComms.sendTo("principia_insight","material_v1", () ->
                        (java.util.function.Function<net.minecraft.world.item.ItemStack,String>) stack ->
                                switch (StackBinding.resolve(stack)) {
                                    case Binding.Exact e -> e.spec();
                                    case Binding.Candidate c -> "?" + c.material();
                                    default -> "";
                                }));
        System.getLogger("xpotato_core").log(System.Logger.Level.INFO, "xpotato_core initialized");
        NeoForge.EVENT_BUS.addListener(XpotatoCore::register);
        NeoForge.EVENT_BUS.addListener(MetalRecipes::register);
    }

    private static void register(RegisterCommandsEvent event) {
        if (net.neoforged.fml.ModList.get().isLoaded("principia_insight")) {
            var root = Commands.literal("insight");
            MetalCommands.add(root);
            event.getDispatcher().register(root);
        }
        event.getDispatcher().register(Commands.literal("xpmaterial").executes(ctx -> {
            var source = ctx.getSource();
            if (!(source.getEntity() instanceof ServerPlayer player)) {
                source.sendFailure(Component.translatable("permissions.requires.player"));
                return 0;
            }
            var result = StackBinding.resolve(player.getMainHandItem());
            String message = switch (result) {
                case Binding.Exact exact -> "spec = " + exact.spec();
                case Binding.Candidate candidate -> "candidate = " + candidate.material();
                case Binding.Status status -> status.name();
            };
            source.sendSuccess(() -> Component.literal(message), false);
            return result instanceof Binding.Exact ? 1 : 0;
        }));
    }
}
