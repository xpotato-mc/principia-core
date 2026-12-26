package dev.xpotato.mc.neoforge.client;

import com.google.common.collect.Iterators;
import dev.xpotato.mc.domain.Binding;
import dev.xpotato.mc.domain.PageScan;
import dev.xpotato.mc.neoforge.StackBinding;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;

/** All query state belongs to the open screen. Never iterate recipes during rendering. */
final class RecipeBrowser extends Screen {
    private static final int ROWS = 5;
    private final IdentityHashMap<RecipeHolder<?>, PrincipiaClient.Process> extra = new IdentityHashMap<>();
    private final List<RecipeHolder<?>> first = new ArrayList<>();
    private PageScan<RecipeHolder<?>> scan;
    private EditBox box;
    private Button prev, next, guide, uses;
    private final Button[] rows = new Button[ROWS];
    private final ItemStack[] icons = new ItemStack[ROWS];
    private String query = "";
    private boolean reverse;
    private ItemStack held;
    private int version, selected, delay;
    private int x, y;
    private Component page;
    private String materialLabel, stationLabel, recipeId, shortId;
    private List<Ingredient> slots = List.of();
    private int columns;
    private PrincipiaClient.Process process;

    private static Component tr(String key, Object... args) {
        return Component.translatable("principia.search." + key, args);
    }
    RecipeBrowser() { super(tr("title")); }
    @Override public boolean isPauseScreen() { return false; }

    private Button button(int left, int top, int w, Component label, Runnable action) {
        return addRenderableWidget(Button.builder(label, b -> action.run()).bounds(x + left, y + top, w, 18).build());
    }

    @Override protected void init() {
        x = width / 2 - 151;
        y = height / 2 - 87;
        box = addRenderableWidget(new EditBox(font, x + 3, y + 4, 171, 17, title));
        box.setMaxLength(128);
        box.setHint(title);
        box.setValue(query);
        box.setResponder(value -> { query = value; reset(); delay = 2; });
        uses = button(179, 4, 99, tr("all"), () -> { reverse = !reverse; reset(); });
        button(281, 4, 18, Component.literal("×"), this::onClose);
        for (int i = 0; i < ROWS; i++) {
            int row = i;
            rows[i] = button(21, 28 + 20 * i, 136, Component.empty(), () -> select(row));
        }
        prev = button(2, 132, 38, Component.literal("<"), () -> { scan.previous(); refresh(0); });
        next = button(119, 132, 38, Component.literal(">"), () -> { scan.next(); refresh(0); });
        guide = button(166, 132, 133, tr("guide"), () -> minecraft.setScreen(process.guide().get()));
        button(166, 154, 133, hudLabel(), () -> {
            var setting = PrincipiaClient.mobHud;
            setting.set(!setting.get());
            setting.save();
            rebuildWidgets();
        });
        reset();
        setInitialFocus(box);
    }

    private Component hudLabel() { return tr(PrincipiaClient.mobHud.get() ? "hud_on" : "hud_off"); }

    private void reset() {
        version = PrincipiaClient.revision;
        delay = 0;
        held = minecraft.player.getMainHandItem().copy();
        uses.active = !held.isEmpty();
        if (!uses.active) reverse = false;
        uses.setMessage(tr(reverse ? "uses" : "all"));
        var binding = StackBinding.resolve(held);
        Component material = binding instanceof Binding.Exact e ? tr("spec", e.spec())
                : binding instanceof Binding.Candidate c ? tr("candidate", c.material())
                : held.isEmpty() ? tr("empty") : tr("held", held.getHoverName());
        materialLabel = font.plainSubstrByWidth(material.getString(), 155);
        first.clear();
        extra.clear();
        for (var provider : PrincipiaClient.processes) {
            var entry = provider.get();
            first.add(entry.preview());
            extra.put(entry.preview(), entry);
        }
        String needle = query.strip().toLowerCase(Locale.ROOT);
        var recipes = minecraft.level.getRecipeManager().getRecipes();
        scan = new PageScan<>(Iterators.concat(first.iterator(), recipes.iterator()),
                holder -> matches(holder, needle), ROWS);
        refresh(0);
    }

    private boolean matches(RecipeHolder<?> holder, String needle) {
        var recipe = holder.value();
        if (recipe.isSpecial()) return false;
        var result = recipe.getResultItem(minecraft.level.registryAccess());
        if (result.isEmpty()) return false;
        if (!needle.isEmpty() && !holder.id().toString().contains(needle)
                && !BuiltInRegistries.ITEM.getKey(result.getItem()).toString().contains(needle)
                && !result.getHoverName().getString().toLowerCase(Locale.ROOT).contains(needle)) {
            var nativeEntry = extra.get(holder);
            if (nativeEntry == null || !(nativeEntry.name().getString().toLowerCase(Locale.ROOT).contains(needle)
                    || StackBinding.resolve(result) instanceof Binding.Exact exact && exact.spec().contains(needle)))
                return false;
        }
        if (!reverse) return true;
        if (extra.containsKey(holder) && !held.getComponentsPatch().isEmpty()) return false;
        for (var ingredient : recipe.getIngredients()) if (ingredient.test(held)) return true;
        return false;
    }

    @Override public void tick() {
        if (minecraft.level == null || minecraft.player == null) { onClose(); return; }
        if (version != PrincipiaClient.revision
                || !ItemStack.isSameItemSameComponents(held, minecraft.player.getMainHandItem())) reset();
        if (delay > 0) { delay--; return; }
        int count = scan.count();
        if (scan.step(256, 1_500_000L) > 0 && (count != scan.count() || !scan.pending())) refresh(selected);
    }

    private void refresh(int row) {
        prev.active = scan.page() > 0;
        next.active = scan.hasNext();
        page = scan.pending() ? tr("busy") : scan.count() == 0 ? tr("none") : tr("page", scan.page() + 1);
        for (int i = 0; i < ROWS; i++) {
            rows[i].visible = i < scan.count();
            icons[i] = ItemStack.EMPTY;
            if (!rows[i].visible) continue;
            var holder = scan.at(i);
            icons[i] = holder.value().getResultItem(minecraft.level.registryAccess());
            var label = extra.containsKey(holder) ? extra.get(holder).name() : icons[i].getHoverName();
            rows[i].setMessage(Component.literal(font.plainSubstrByWidth(label.getString(), 126)));
        }
        select(row);
    }

    private void select(int row) {
        selected = row;
        process = null;
        guide.visible = false;
        slots = List.of();
        if (row >= scan.count()) return;
        var holder = scan.at(row);
        var recipe = holder.value();
        process = extra.get(holder);
        guide.visible = process != null;
        var type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        Component station = process != null ? process.name() : Component.literal(type == null ? "?" : type.toString());
        stationLabel = font.plainSubstrByWidth(station.getString(), 132);
        recipeId = holder.id().toString();
        shortId = font.plainSubstrByWidth(recipeId, 132);
        columns = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        slots = recipe.getIngredients();
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partialTick) {
        g.fill(x - 4, y - 2, x + 306, y + 176, 0xf0161b22);
        g.fill(x + 160, y + 26, x + 161, y + 171, 0xff435360);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partialTick) {
        super.render(g, mx, my, partialTick);
        ItemStack hover = ItemStack.EMPTY;
        g.drawCenteredString(font, page, x + 79, y + 137, 0xffffff);
        g.drawString(font, materialLabel, x + 2, y + 159, 0xb2dedb);
        for (int i = 0; i < scan.count(); i++) {
            int top = y + 29 + i * 20;
            if (i == selected) g.fill(x, top - 1, x + 2, top + 17, 0xffffcc77);
            g.renderItem(icons[i], x + 3, top);
            if (mx >= x && mx < x + 157 && my >= top && my < top + 16) hover = icons[i];
        }
        if (scan.count() > 0) {
            int left = x + 169;
            g.drawString(font, stationLabel, left, y + 31, 0xffdc98);
            boolean fits = columns > 0 && columns <= 3 && slots.size() <= columns * 3;
            if (!fits || slots.isEmpty()) g.drawWordWrap(font, tr("custom"), left, y + 55, 65, 0xffffff);
            else for (int i = 0; i < slots.size(); i++) {
                int sx = left + i % columns * 19, sy = y + 48 + i / columns * 19;
                g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xff36414d);
                var options = slots.get(i).getItems();
                if (options.length == 0) continue;
                var item = options[(int) ((minecraft.level.getGameTime() / 30) % options.length)];
                g.renderItem(item, sx, sy);
                if (mx >= sx && mx < sx + 16 && my >= sy && my < sy + 16) hover = item;
            }
            g.drawString(font, "→", left + 72, y + 71, 0xffffff);
            var output = icons[selected];
            g.renderItem(output, left + 98, y + 66);
            g.renderItemDecorations(font, output, left + 98, y + 66);
            if (mx >= left + 98 && mx < left + 114 && my >= y + 66 && my < y + 82) hover = output;
            g.drawString(font, shortId, left, y + 111, 0xaac1d3);
            if (mx >= left && mx < left + 132 && my >= y + 110 && my < y + 122)
                g.renderTooltip(font, Component.literal(recipeId), mx, my);
        }
        if (!hover.isEmpty()) g.renderTooltip(font, hover, mx, my);
    }
}
