package io.github.atla5s90789.gbamemori;

import java.util.Locale;

/** Uji penyimpanan tata letak tombol. */
public class PadLayoutTest {
    public static void main(String[] args) {
        Locale.setDefault(new Locale("id", "ID")); // koma desimal tidak boleh merusak format
        PadLayout a = new PadLayout();
        check(a.encode().isEmpty() && a.find("A") == null);
        a.edit("A").x = 0.5f;
        a.edit("A").y = 0.25f;
        a.edit("A").scale = 1.5f;
        a.edit("B").hidden = true;
        a.edit("L"); // tidak diubah, tidak perlu disimpan
        PadLayout b = PadLayout.decode(a.encode());
        check(b.find("A").x == 0.5f && b.find("A").y == 0.25f && b.find("A").scale == 1.5f && !b.find("A").hidden);
        check(b.find("B").hidden && b.find("B").x == -1 && b.find("B").scale == 1 && b.find("L") == null);
        check(b.encode().equals(a.encode()));
        b.reset("A");
        check(b.find("A") == null && b.find("B") != null);
        b.resetAll();
        check(b.encode().isEmpty());

        PadLayout c = PadLayout.decode("rusak;=1,1,1,0;A=x,1,1,0;B=1,1,1;L=NaN,0,1,0;R=5,0,1,0;START=0.1,0.2,99,0;;");
        check(c.find("A") == null && c.find("B") == null && c.find("L") == null && c.find("R") == null);
        check(c.find("START").scale == PadLayout.MAX_SCALE);
        check(PadLayout.clampScale(0.1f) == PadLayout.MIN_SCALE);
        System.out.println("UJI TATA LETAK LULUS");
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
}
