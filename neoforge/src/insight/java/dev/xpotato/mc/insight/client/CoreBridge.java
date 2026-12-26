package dev.xpotato.mc.insight.client;

import dev.xpotato.mc.domain.Binding;
import dev.xpotato.mc.neoforge.StackBinding;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;

final class CoreBridge {
    static String exact(ItemStack stack) {
        return StackBinding.resolve(stack) instanceof Binding.Exact e ? e.spec() : "";
    }
    static Component label(ItemStack stack, Component fallback) {
        return switch (StackBinding.resolve(stack)) {
            case Binding.Exact e -> Component.translatable("principia.search.spec", e.spec());
            case Binding.Candidate c -> Component.translatable("principia.search.candidate", c.material());
            default -> fallback;
        };
    }
}
