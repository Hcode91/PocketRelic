package com.hcode91.pocketrelic;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Host tests for InControlOuyaProfileRule on a small hand-built assembly. */
public final class InControlOuyaProfileRuleTest {
    static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
    static final String DLL = "assets/bin/Data/Managed/Assembly-CSharp.dll";

    /** #US blob for a string. */
    static void us(ByteArrayOutputStream out, String s) {
        out.write(s.length() * 2 + 1);
        for (char c : s.toCharArray()) { out.write(c & 0xff); out.write(c >> 8); }
        out.write(0);
    }

    /**
     * Types: <Module>, InControl.OuyaLinuxProfile (.ctor), InControl.OtherLinuxProfile (.ctor).
     * Each .ctor body is "ldstr <linuxCount x 'Linux'>; ret". {@code withAndroid}: #US has "Android".
     */
    static byte[] assembly(int linuxCount, boolean withAndroid, String typeName) {
        ByteArrayOutputStream s = new ByteArrayOutputStream(); s.write(0);
        int mod = s.size(); s.writeBytes("Test.dll\0".getBytes(StandardCharsets.US_ASCII));
        int module = s.size(); s.writeBytes("<Module>\0".getBytes(StandardCharsets.US_ASCII));
        int ns = s.size(); s.writeBytes("InControl\0".getBytes(StandardCharsets.US_ASCII));
        int ouya = s.size(); s.writeBytes((typeName + "\0").getBytes(StandardCharsets.US_ASCII));
        int other = s.size(); s.writeBytes("OtherLinuxProfile\0".getBytes(StandardCharsets.US_ASCII));
        int ctor = s.size(); s.writeBytes(".ctor\0".getBytes(StandardCharsets.US_ASCII));
        while (s.size() % 4 != 0) s.write(0);
        byte[] str = s.toByteArray();

        ByteArrayOutputStream u = new ByteArrayOutputStream(); u.write(0);
        int linux = u.size(); us(u, "Linux");
        int android = u.size(); if (withAndroid) us(u, "Android");
        while (u.size() % 4 != 0) u.write(0);
        byte[] userStrings = u.toByteArray();

        // Method bodies (tiny headers), right after the 72-byte CLI header.
        int rva = 0x2000, bodies = rva + 72;
        ByteBuffer code = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN);
        int[] bodyRva = new int[2];
        for (int m = 0; m < 2; m++) {
            bodyRva[m] = bodies + code.position();
            code.put((byte) (((linuxCount * 5 + 1) << 2) | 2));
            for (int k = 0; k < linuxCount; k++) { code.put((byte) 0x72); code.putInt(0x70000000 | linux); }
            code.put((byte) 0x2a);
        }
        while (code.position() % 4 != 0) code.put((byte) 0);
        byte[] bodyBytes = Arrays.copyOf(code.array(), code.position());

        ByteBuffer t = ByteBuffer.allocate(256).order(ByteOrder.LITTLE_ENDIAN);
        t.putInt(0); t.put((byte) 2); t.put((byte) 0); t.put((byte) 0); t.put((byte) 1);
        t.putLong(1L | (1L << 0x02) | (1L << 0x06)); t.putLong(0);
        t.putInt(1); t.putInt(3); t.putInt(2);
        t.putShort((short) 0); t.putShort((short) mod); t.putShort((short) 1); t.putShort((short) 0); t.putShort((short) 0); // Module
        int[][] types = {{module, 0, 1}, {ouya, ns, 1}, {other, ns, 2}};
        for (int[] ty : types) { t.putInt(0); t.putShort((short) ty[0]); t.putShort((short) ty[1]); t.putShort((short) 0); t.putShort((short) 1); t.putShort((short) ty[2]); }
        for (int m = 0; m < 2; m++) { t.putInt(bodyRva[m]); t.putShort((short) 0); t.putShort((short) 0x1886); t.putShort((short) ctor); t.putShort((short) 0); t.putShort((short) 1); }
        while (t.position() % 4 != 0) t.put((byte) 0);
        byte[] tables = Arrays.copyOf(t.array(), t.position());

        String version = "v2.0.50727\0\0";
        int headerSize = 16 + version.length() + 4 + (8 + 4) + (8 + 12) + (8 + 4) + (8 + 8);
        ByteBuffer m = ByteBuffer.allocate(headerSize + tables.length + str.length + userStrings.length + 16).order(ByteOrder.LITTLE_ENDIAN);
        m.putInt(0x424a5342); m.putShort((short) 1); m.putShort((short) 1); m.putInt(0); m.putInt(version.length());
        m.put(version.getBytes(StandardCharsets.US_ASCII)); m.putShort((short) 0); m.putShort((short) 4);
        int off = headerSize;
        m.putInt(off); m.putInt(tables.length); m.put("#~\0\0".getBytes(StandardCharsets.US_ASCII)); off += tables.length;
        m.putInt(off); m.putInt(str.length); m.put("#Strings\0\0\0\0".getBytes(StandardCharsets.US_ASCII)); off += str.length;
        m.putInt(off); m.putInt(userStrings.length); m.put("#US\0".getBytes(StandardCharsets.US_ASCII)); off += userStrings.length;
        m.putInt(off); m.putInt(16); m.put("#GUID\0\0\0".getBytes(StandardCharsets.US_ASCII));
        check(m.position() == headerSize, "metadata header size");
        m.put(tables); m.put(str); m.put(userStrings); m.put(new byte[16]);
        byte[] metadata = m.array();

        int raw = 0x200, sectionSize = 72 + bodyBytes.length + metadata.length, rawSize = (sectionSize + 0x1ff) & ~0x1ff;
        ByteBuffer p = ByteBuffer.allocate(raw + rawSize).order(ByteOrder.LITTLE_ENDIAN);
        p.putShort(0, (short) 0x5a4d); p.putInt(0x3c, 0x80);
        p.putInt(0x80, 0x4550); p.putShort(0x84, (short) 0x14c); p.putShort(0x86, (short) 1); p.putShort(0x94, (short) 224); p.putShort(0x96, (short) 0x2102);
        int opt = 0x98; p.putShort(opt, (short) 0x10b); p.putInt(opt + 92, 16);
        int dirs = opt + 96; p.putInt(dirs + 14 * 8, rva); p.putInt(dirs + 14 * 8 + 4, 72);
        int sec = opt + 224; p.put(sec, (byte) '.'); p.putInt(sec + 8, sectionSize); p.putInt(sec + 12, rva); p.putInt(sec + 16, rawSize); p.putInt(sec + 20, raw);
        p.putInt(raw, 72); p.putShort(raw + 4, (short) 2); p.putShort(raw + 6, (short) 5);
        p.putInt(raw + 8, rva + 72 + bodyBytes.length); p.putInt(raw + 12, metadata.length);
        p.position(raw + 72); p.put(bodyBytes); p.put(metadata);
        return p.array();
    }

    /** The ldstr tokens in a type's .ctor body, read back with the same metadata reader. */
    static List<Integer> ldstrs(byte[] pe, int methodRow) {
        DotNetMetadata md = new DotNetMetadata(pe);
        int[] code = md.code(md.read(md.row(DotNetMetadata.METHODDEF, methodRow), 4));
        List<Integer> out = new ArrayList<>();
        for (int i = code[0]; i + 5 <= code[0] + code[1]; i++) if ((pe[i] & 0xff) == 0x72) { out.add(md.b.getInt(i + 1)); i += 4; }
        return out;
    }

    public static void main(String[] args) {
        byte[] original = assembly(1, true, "OuyaLinuxProfile");
        DotNetMetadata md = new DotNetMetadata(original);
        int linux = md.userString("Linux"), android = md.userString("Android");
        check(linux == 0x70000001 && android == 0x7000000d && md.userString("Windows") == -1, "#US lookup");
        check(InControlOuyaProfileRule.candidate(original) && !InControlOuyaProfileRule.candidate(assembly(1, true, "OuyaWinProfile")), "candidate");

        InControlOuyaProfileRule.Result r = InControlOuyaProfileRule.apply(Map.of(DLL, original));
        check(r.status == CompatibilityEvidence.Status.VERIFIED, r.line());
        byte[] fixed = r.replacements.get(DLL);
        check(ldstrs(fixed, 1).equals(List.of(android)), "OUYA profile now Android");
        check(ldstrs(fixed, 2).equals(List.of(linux)), "other Linux profiles untouched");
        int diff = 0; for (int i = 0; i < original.length; i++) if (original[i] != fixed[i]) diff++;
        check(diff >= 1 && diff <= 4, "only the token changes (" + diff + ")");
        check(ldstrs(original, 1).equals(List.of(linux)), "input not modified");

        // Not changed when it can't be done safely.
        check(InControlOuyaProfileRule.apply(Map.of(DLL, assembly(1, false, "OuyaLinuxProfile"))).status == CompatibilityEvidence.Status.UNSUPPORTED, "no Android string");
        check(InControlOuyaProfileRule.apply(Map.of(DLL, assembly(2, true, "OuyaLinuxProfile"))).status == CompatibilityEvidence.Status.UNSUPPORTED, "two platform strings");
        check(InControlOuyaProfileRule.apply(Map.of(DLL, fixed)).status == CompatibilityEvidence.Status.UNSUPPORTED, "already changed");
        check(InControlOuyaProfileRule.apply(Map.of(DLL, "MZ OuyaLinuxProfile\0".getBytes(StandardCharsets.US_ASCII))).replacements.isEmpty(), "not an assembly");
        check(InControlOuyaProfileRule.apply(Map.of()).status == CompatibilityEvidence.Status.SKIPPED, "nothing to do");
        System.out.println("InControlOuyaProfileRuleTest passed");
    }
}
