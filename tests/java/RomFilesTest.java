package io.github.atla5s90789.gbamemori;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Uji penyalinan ROM dan ZIP; berjalan di komputer tanpa Android. */
public class RomFilesTest {
    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("rom").toFile();
        File target = new File(dir, "Game.gba");
        byte[] rom = new byte[200000];
        for (int i = 0; i < rom.length; ++i) rom[i] = (byte) (i * 7);
        rom[0xB2] = (byte) 0x96;

        check("Game.gba".equals(RomFiles.gameName("Game.GBA")));
        check("Game.gba".equals(RomFiles.gameName("Game.zip")));
        check("a_b.gba".equals(RomFiles.gameName("a/b.gba")));
        check(RomFiles.gameName("foto.png") == null && RomFiles.gameName(".gba") == null);
        check(RomFiles.isZip("A.ZIP") && !RomFiles.isZip("A.gba"));

        RomFiles.install(new ByteArrayInputStream(rom), false, target);
        check(Arrays.equals(Files.readAllBytes(target.toPath()), rom));
        target.delete();

        // dari ZIP: file lain dilewati, dan lokasi di dalam ZIP diabaikan
        RomFiles.install(zip("baca.txt", new byte[10], "../../luar.GBA", rom), true, target);
        check(Arrays.equals(Files.readAllBytes(target.toPath()), rom));
        check(dir.list().length == 1);

        // kegagalan tidak merusak ROM lama dan tidak meninggalkan file sementara
        fails(new ByteArrayInputStream(new byte[100]), false, target);
        fails(new ByteArrayInputStream(new byte[1000]), false, target);
        fails(zip("baca.txt", new byte[10]), true, target);
        fails(new ByteArrayInputStream(rom), true, target); // bukan ZIP
        byte[] big = Arrays.copyOf(rom, (int) RomFiles.MAX_ROM + 1);
        fails(zip("besar.gba", big), true, target);
        check(Arrays.equals(Files.readAllBytes(target.toPath()), rom));
        check(dir.list().length == 1);

        target.delete();
        dir.delete();
        System.out.println("UJI ROM DAN ZIP LULUS");
    }

    private static ByteArrayInputStream zip(Object... entries) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(bytes)) {
            for (int i = 0; i < entries.length; i += 2) {
                out.putNextEntry(new ZipEntry((String) entries[i]));
                out.write((byte[]) entries[i + 1]);
                out.closeEntry();
            }
        }
        return new ByteArrayInputStream(bytes.toByteArray());
    }

    private static void fails(java.io.InputStream in, boolean zip, File target) {
        try {
            RomFiles.install(in, zip, target);
        } catch (IOException expected) {
            return;
        }
        throw new AssertionError("seharusnya gagal");
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
}
