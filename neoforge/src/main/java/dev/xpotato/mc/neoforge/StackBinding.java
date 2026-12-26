package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.domain.Binding;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class StackBinding {
    private StackBinding() {}

    private static final Map<String, TagKey<Item>> KEYS = Binding.DEFAULT.tags().keySet().stream()
            .collect(Collectors.toUnmodifiableMap(Function.identity(),
                    id -> TagKey.create(Registries.ITEM, ResourceLocation.parse(id))));

    public static Binding.Result resolve(ItemStack stack) {
        if (stack.isEmpty()) return Binding.Status.EMPTY;
        String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        var patch = stack.getComponentsPatch();
        if (!patch.isEmpty()) {
            var spec = patch.get(MaterialComponents.SPEC.get());
            if (spec != null && spec.isPresent()) return Binding.stored(item, spec.get(), patch.size() != 1);
            return Binding.Status.UNSUPPORTED_STATE;
        }
        return Binding.DEFAULT.resolve(item, false,
                id -> stack.is(KEYS.get(id)));
    }
}
