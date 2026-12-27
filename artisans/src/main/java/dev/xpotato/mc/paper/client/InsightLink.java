package dev.xpotato.mc.paper.client;

import dev.xpotato.mc.paper.PaperMod;
import dev.xpotato.mc.paper.Vat;
import dev.xpotato.mc.neoforge.MaterialComponents;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.network.chat.Component;

import java.util.function.*;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;

final class InsightLink {
    static void send(InterModEnqueueEvent event) {
        InterModComms.sendTo("principia_insight","ink_v1", () -> (ToIntFunction<ItemStack>) PaperMod::inkScore);
        InterModComms.sendTo("principia_insight","connect_v1", () -> (BiConsumer<KeyMapping,Runnable>) ArtisansClient::connect);
        InterModComms.sendTo("principia_insight","guide_v1", () -> (Function<Boolean,Screen>) ArtisansClient::guide);
        InterModComms.sendTo("principia_insight","recipe_v1", () -> (Supplier<RecipeHolder<?>>) InsightLink::preview);
        InterModComms.sendTo("principia_insight","label_v1", () -> (Supplier<Component>) () ->
                Component.translatable("vat.xpotato_paper.process",Vat.V2.duration()/20));
    }

    // Display only. Never registered with the crafting manager.
    private static RecipeHolder<?> preview() {
        var recipe = Vat.V2;
        var paper = new ItemStack(Items.PAPER, recipe.produce());
        paper.set(MaterialComponents.SPEC.get(), recipe.output());
        var inputs = NonNullList.<Ingredient>create();
        inputs.add(Ingredient.of(Items.WATER_BUCKET));
        for (int i = 0; i < recipe.consume(); i++) inputs.add(Ingredient.of(Items.SUGAR_CANE));
        var preview = new ShapelessRecipe("", CraftingBookCategory.MISC, paper, inputs);
        return new RecipeHolder<>(ResourceLocation.parse(recipe.id()), preview);
    }
}
