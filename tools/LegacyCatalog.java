import dev.xpotato.mc.domain.Binding;
import dev.xpotato.mc.materials.ReferenceCatalog;

class LegacyCatalog {
    public static void main(String[] args) {
        var binding = Binding.DEFAULT;
        if (ReferenceCatalog.catalog().revision() != 3) throw new AssertionError("expected old library");
        var copper = binding.resolve("minecraft:copper_ingot", false, tag -> false);
        if (!Binding.describe("minecraft:copper_ingot", copper).contains("8960 kg/m3"))
            throw new AssertionError("missing copper");
        for (String item : new String[]{"strata:sugi_log", "xpotato_core:tin_ore"})
            if (!Binding.describe(item, Binding.Status.UNREGISTERED).equals("UNREGISTERED"))
                throw new AssertionError(item);
        System.out.println("Core linked against Material Lib 0.2.0");
    }
}
