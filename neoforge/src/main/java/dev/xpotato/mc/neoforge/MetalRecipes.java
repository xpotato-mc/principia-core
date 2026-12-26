package dev.xpotato.mc.neoforge;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import dev.xpotato.mc.domain.MetalRecipe;
import java.io.*;
import java.util.*;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/** Server data. Minecraft installs a fresh RecipeManager only after the whole reload succeeds. */
public final class MetalRecipes extends SimplePreparableReloadListener<Map<ResourceLocation, MetalRecipe>> {
    private static final FileToIdConverter FILES = FileToIdConverter.json("xpotato_core/metal");
    private static final Map<RecipeManager, Map<ResourceLocation, MetalRecipe>> BOOKS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private final RecipeManager owner;

    private MetalRecipes(RecipeManager owner) { this.owner = owner; }

    static void register(AddReloadListenerEvent event) {
        event.addListener(new MetalRecipes(event.getServerResources().getRecipeManager()));
    }

    public static Optional<MetalRecipe> find(MinecraftServer server, ResourceLocation id) {
        return Optional.ofNullable(BOOKS.getOrDefault(server.getRecipeManager(), Map.of()).get(id));
    }

    public static Collection<MetalRecipe> definitions(MinecraftServer server) {
        return BOOKS.getOrDefault(server.getRecipeManager(), Map.of()).values();
    }

    @Override protected Map<ResourceLocation, MetalRecipe> prepare(ResourceManager resources, ProfilerFiller profiler) {
        var result = new HashMap<ResourceLocation, MetalRecipe>();
        FILES.listMatchingResources(resources).forEach((path, resource) -> {
            var id = FILES.fileToId(path);
            try (var reader = resource.openAsReader()) {
                result.put(id, parse(id.toString(), reader));
            } catch (IOException | RuntimeException ex) {
                throw new IllegalArgumentException("Invalid metal recipe " + path, ex);
            }
        });
        return Collections.unmodifiableMap(new TreeMap<>(result));
    }

    @Override protected void apply(Map<ResourceLocation, MetalRecipe> recipes, ResourceManager resources,
                                   ProfilerFiller profiler) {
        BOOKS.put(owner, recipes);
    }

    private static final Set<String> NAMES = Set.of("machine", "metal", "input", "product", "scrap");
    private static final Set<String> NUMBERS = Set.of("revision", "min_tier", "input_mu", "product_mu",
            "product_size_mu", "scrap_mu", "scrap_size_mu", "loss_mu");

    static MetalRecipe parse(String id, Reader reader) throws IOException {
        var json = new JsonReader(reader);
        var names = new HashMap<String, String>();
        var numbers = new HashMap<String, Integer>();
        json.beginObject();
        while (json.hasNext()) {
            String k = json.nextName();
            if (NAMES.contains(k) && json.peek() == JsonToken.STRING && !names.containsKey(k)) {
                names.put(k, json.nextString());
            } else if (NUMBERS.contains(k) && json.peek() == JsonToken.NUMBER && !numbers.containsKey(k)) {
                numbers.put(k, Integer.parseInt(json.nextString()));
            } else throw new IllegalArgumentException("Unexpected, duplicate or mistyped field " + k);
        }
        json.endObject();
        if (json.peek() != JsonToken.END_DOCUMENT || !names.keySet().equals(NAMES)
                || !numbers.keySet().equals(NUMBERS)) throw new IllegalArgumentException("Incomplete recipe " + id);
        return new MetalRecipe(id, numbers.get("revision"), names.get("machine"), numbers.get("min_tier"),
                names.get("metal"), names.get("input"), numbers.get("input_mu"), names.get("product"),
                numbers.get("product_mu"), numbers.get("product_size_mu"), names.get("scrap"),
                numbers.get("scrap_mu"), numbers.get("scrap_size_mu"), numbers.get("loss_mu"));
    }
}
