package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.domain.Binding;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod("xpotato_core")
public final class XpotatoCore {
    public XpotatoCore() {
        NeoForge.EVENT_BUS.addListener(XpotatoCore::register);
    }

    private static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("xpmaterial").executes(ctx -> {
            var source = ctx.getSource();
            var result = StackBinding.resolve(source.getPlayerOrException().getMainHandItem());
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
