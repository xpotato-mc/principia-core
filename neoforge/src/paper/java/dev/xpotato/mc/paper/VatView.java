package dev.xpotato.mc.paper;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Public display data only. Never restore or advance a batch from this snapshot. */
public record VatView(int stage, int elapsed, boolean paused) {
    public static final VatView WAITING = new VatView(-2, 0, false);
    public static final VatView INVALID = new VatView(-1, 0, false);

    public int duration() { return Vat.V1.duration(); }
    public int seconds() { return (duration() - elapsed + 19) / 20; }

    CompoundTag encode() {
        var tag = new CompoundTag();
        tag.putInt("stage", stage);
        tag.putInt("elapsed", elapsed);
        tag.putBoolean("paused", paused);
        return tag;
    }

    public static VatView decode(CompoundTag tag) {
        if (!tag.contains("stage", Tag.TAG_INT) || !tag.contains("elapsed", Tag.TAG_INT)
                || !tag.contains("paused", Tag.TAG_BYTE)) return INVALID;
        int s = tag.getInt("stage");
        int t = tag.getInt("elapsed");
        if (t < 0 || t > Vat.V1.duration()) return INVALID;
        boolean valid = switch (s) {
            case 0, 1 -> t == 0 && !tag.getBoolean("paused");
            case 2 -> t < Vat.V1.firstTicks();
            case 3 -> t >= Vat.V1.firstTicks() && t < Vat.V1.duration();
            case 4 -> t == Vat.V1.duration() && !tag.getBoolean("paused");
            default -> false;
        };
        return valid ? new VatView(s, t, tag.getBoolean("paused")) : INVALID;
    }
}
