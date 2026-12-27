package example;

import dev.xpotato.mc.materials.Catalog;
import java.util.Collections;
import java.util.Map;

public final class Consumer {
    public static void main(String[] args) throws Exception {
        var catalog = new Catalog(1,Map.of("example:wood",new Catalog.Spec("wood",Map.of())));
        if (catalog.lookup("example:wood","unknown").isPresent()) throw new AssertionError();
        var refs = dev.xpotato.mc.materials.ReferenceCatalog.catalog();
        if (refs.lookup("mat:cu_reference", "mat:density").isEmpty()) throw new AssertionError("Reference data");
        if (refs.lookup("mat:zn_reference", "mat:density").isEmpty()) throw new AssertionError("Missing catalog revision 2");
        var loader = Consumer.class.getClassLoader();
        if (Collections.list(loader.getResources("dev/xpotato/mc/materials/Catalog.class")).size()!=1)
            throw new AssertionError("Missing or duplicated Materials Lib");
        if ((loader.getResource("dev/xpotato/mc/neoforge/XpotatoCore.class")!=null)!=args[0].equals("core"))
            throw new AssertionError("Unexpected Core dependency");
        for (String type : new String[]{"paper/Vat","insight/Insight"})
            if (loader.getResource("dev/xpotato/mc/"+type+".class")!=null) throw new AssertionError(type);
        System.out.println("External consumer OK " + args[0]);
    }
}
