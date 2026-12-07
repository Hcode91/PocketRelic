package com.hcode91.pocketrelic;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Host tests for InControlOuyaEverywhereRule on a small hand-built assembly. */
public final class InControlOuyaEverywhereRuleTest {
    static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
    static final String DLL = "assets/bin/Data/Managed/Assembly-CSharp.dll";

    /**
     * Types: <Module>, InControl.OuyaEverywhereDeviceManager (one method, {@code method}), OuyaSDK.
     * MemberRefs (parent OuyaSDK): 1 = isRunningOnOUYASupportedHardware, 2 = isIAPInitComplete
     * (left out when {@code withReady} is false). The method body is {@code checks} x "call 0A000001; pop", ret.
     */
    static byte[] assembly(int checks, boolean withReady, String method) {
        ByteArrayOutputStream s = new ByteArrayOutputStream(); s.write(0);
        int mod = s.size(); s.writeBytes("Test.dll\0".getBytes(StandardCharsets.US_ASCII));
        int module = s.size(); s.writeBytes("<Module>\0".getBytes(StandardCharsets.US_ASCII));
        int ns = s.size(); s.writeBytes("InControl\0".getBytes(StandardCharsets.US_ASCII));
        int manager = s.size(); s.writeBytes("OuyaEverywhereDeviceManager\0".getBytes(StandardCharsets.US_ASCII));
        int sdk = s.size(); s.writeBytes("OuyaSDK\0".getBytes(StandardCharsets.US_ASCII));
        int enable = s.size(); s.writeBytes((method + "\0").getBytes(StandardCharsets.US_ASCII));
        int hardware = s.size(); s.writeBytes("isRunningOnOUYASupportedHardware\0".getBytes(StandardCharsets.US_ASCII));
        int ready = s.size(); s.writeBytes("isIAPInitComplete\0".getBytes(StandardCharsets.US_ASCII));
        while (s.size() % 4 != 0) s.write(0);
        byte[] str = s.toByteArray();
        byte[] userStrings = {0, 0, 0, 0};

        int rva = 0x2000, bodies = rva + 72;
        ByteBuffer code = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN);
        int bodyRva = bodies;
        code.put((byte) (((checks * 6 + 1) << 2) | 2));
        for (int k = 0; k < checks; k++) { code.put((byte) 0x28); code.putInt(0x0A000001); code.put((byte) 0x26); }
        code.put((byte) 0x2a);
        while (code.position() % 4 != 0) code.put((byte) 0);
        byte[] bodyBytes = Arrays.copyOf(code.array(), code.position());

        int refs = withReady ? 2 : 1;
        ByteBuffer t = ByteBuffer.allocate(256).order(ByteOrder.LITTLE_ENDIAN);
        t.putInt(0); t.put((byte) 2); t.put((byte) 0); t.put((byte) 0); t.put((byte) 1);
        t.putLong(1L | (1L << 0x02) | (1L << 0x06) | (1L << 0x0A)); t.putLong(0);
        t.putInt(1); t.putInt(3); t.putInt(1); t.putInt(refs);
        t.putShort((short) 0); t.putShort((short) mod); t.putShort((short) 1); t.putShort((short) 0); t.putShort((short) 0); // Module
        int[][] types = {{module, 0, 1}, {manager, ns, 1}, {sdk, 0, 2}};
        for (int[] ty : types) { t.putInt(0); t.putShort((short) ty[0]); t.putShort((short) ty[1]); t.putShort((short) 0); t.putShort((short) 1); t.putShort((short) ty[2]); }
        t.putInt(bodyRva); t.putShort((short) 0); t.putShort((short) 0x0096); t.putShort((short) enable); t.putShort((short) 0); t.putShort((short) 1);
        int parent = 3 << 3; // MemberRefParent: TypeDef row 3 (OuyaSDK)
        t.putShort((short) parent); t.putShort((short) hardware); t.putShort((short) 0);
        if (withReady) { t.putShort((short) parent); t.putShort((short) ready); t.putShort((short) 0); }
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

    /** The call tokens in method 1's body. */
    static List<Integer> calls(byte[] pe) {
        DotNetMetadata md = new DotNetMetadata(pe);
        int[] code = md.code(md.read(md.row(DotNetMetadata.METHODDEF, 1), 4));
        List<Integer> out = new ArrayList<>();
        for (int i = code[0]; i + 5 <= code[0] + code[1]; i++) if ((pe[i] & 0xff) == 0x28) { out.add(md.b.getInt(i + 1)); i += 4; }
        return out;
    }

    public static void main(String[] args) {
        byte[] original = assembly(1, true, "Enable");
        check(InControlOuyaEverywhereRule.candidate(original), "candidate");
        InControlOuyaEverywhereRule.Result r = InControlOuyaEverywhereRule.apply(Map.of(DLL, original));
        check(r.status == CompatibilityEvidence.Status.VERIFIED, r.line());
        byte[] fixed = r.replacements.get(DLL);
        check(calls(fixed).equals(List.of(0x0A000002)), "Enable now asks isIAPInitComplete");
        check(calls(original).equals(List.of(0x0A000001)), "input not modified");
        int diff = 0; for (int i = 0; i < original.length; i++) if (original[i] != fixed[i]) diff++;
        check(diff >= 1 && diff <= 4, "only the token changes (" + diff + ")");

        check(InControlOuyaEverywhereRule.apply(Map.of(DLL, assembly(1, false, "Enable"))).status == CompatibilityEvidence.Status.UNSUPPORTED, "no isIAPInitComplete reference");
        check(InControlOuyaEverywhereRule.apply(Map.of(DLL, assembly(2, true, "Enable"))).status == CompatibilityEvidence.Status.UNSUPPORTED, "two checks");
        check(InControlOuyaEverywhereRule.apply(Map.of(DLL, assembly(1, true, "Update"))).status == CompatibilityEvidence.Status.UNSUPPORTED, "no Enable method");
        check(InControlOuyaEverywhereRule.apply(Map.of(DLL, fixed)).status == CompatibilityEvidence.Status.UNSUPPORTED, "already changed");
        check(InControlOuyaEverywhereRule.apply(Map.of()).status == CompatibilityEvidence.Status.SKIPPED, "nothing to do");
        System.out.println("InControlOuyaEverywhereRuleTest passed");
    }
}
