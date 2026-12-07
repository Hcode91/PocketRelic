package com.hcode91.pocketrelic;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Host tests for UnityOuyaNdkNameRule (./gradlew :app:testHost). */
public final class UnityOuyaNdkNameRuleTest {
    static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }

    /**
     * A minimal PE32 .NET assembly: one section holding the CLI header and metadata, with a
     * Module row, one TypeRef row and one ModuleRef row per name.
     */
    static byte[] assembly(String... moduleRefs) {
        // #Strings heap: offset 0 is the empty string.
        java.io.ByteArrayOutputStream strings = new java.io.ByteArrayOutputStream();
        strings.write(0);
        int moduleName = strings.size(); strings.writeBytes("Test.dll\0".getBytes(StandardCharsets.US_ASCII));
        int typeName = strings.size(); strings.writeBytes("Object\0".getBytes(StandardCharsets.US_ASCII));
        int[] refs = new int[moduleRefs.length];
        for (int i = 0; i < moduleRefs.length; i++) { refs[i] = strings.size(); strings.writeBytes((moduleRefs[i] + "\0").getBytes(StandardCharsets.US_ASCII)); }
        while (strings.size() % 4 != 0) strings.write(0);
        byte[] str = strings.toByteArray();

        // #~ stream: Module (0x00), TypeRef (0x01), ModuleRef (0x1A); all indexes 2 bytes.
        ByteBuffer t = ByteBuffer.allocate(256).order(ByteOrder.LITTLE_ENDIAN);
        t.putInt(0); t.put((byte) 2); t.put((byte) 0); t.put((byte) 0); t.put((byte) 1);
        t.putLong((1L) | (1L << 1) | (1L << 0x1a)); t.putLong(0);
        t.putInt(1); t.putInt(1); t.putInt(moduleRefs.length);
        t.putShort((short) 0); t.putShort((short) moduleName); t.putShort((short) 1); t.putShort((short) 0); t.putShort((short) 0); // Module
        t.putShort((short) 0); t.putShort((short) typeName); t.putShort((short) 0);                                                    // TypeRef
        for (int r : refs) t.putShort((short) r);                                                                                     // ModuleRef
        while (t.position() % 4 != 0) t.put((byte) 0);
        byte[] tables = Arrays.copyOf(t.array(), t.position());

        // Metadata root with #~, #Strings, #GUID.
        String version = "v2.0.50727\0\0";
        int headerSize = 16 + version.length() + 4 + (8 + 4) + (8 + 12) + (8 + 8);
        ByteBuffer m = ByteBuffer.allocate(headerSize + tables.length + str.length + 16).order(ByteOrder.LITTLE_ENDIAN);
        m.putInt(0x424a5342); m.putShort((short) 1); m.putShort((short) 1); m.putInt(0); m.putInt(version.length());
        m.put(version.getBytes(StandardCharsets.US_ASCII)); m.putShort((short) 0); m.putShort((short) 3);
        m.putInt(headerSize); m.putInt(tables.length); m.put("#~\0\0".getBytes(StandardCharsets.US_ASCII));
        m.putInt(headerSize + tables.length); m.putInt(str.length); m.put("#Strings\0\0\0\0".getBytes(StandardCharsets.US_ASCII));
        m.putInt(headerSize + tables.length + str.length); m.putInt(16); m.put("#GUID\0\0\0".getBytes(StandardCharsets.US_ASCII));
        check(m.position() == headerSize, "metadata header size");
        m.put(tables); m.put(str); m.put(new byte[16]);
        byte[] metadata = m.array();

        // PE: headers in the first 0x200 bytes, one section at RVA 0x2000 / file 0x200.
        int sectionRva = 0x2000, raw = 0x200, cliSize = 72;
        int sectionSize = cliSize + metadata.length;
        int rawSize = (sectionSize + 0x1ff) & ~0x1ff;
        ByteBuffer p = ByteBuffer.allocate(raw + rawSize).order(ByteOrder.LITTLE_ENDIAN);
        p.putShort(0, (short) 0x5a4d); p.putInt(0x3c, 0x80);
        p.putInt(0x80, 0x4550); p.putShort(0x84, (short) 0x14c); p.putShort(0x86, (short) 1); p.putShort(0x94, (short) 224); p.putShort(0x96, (short) 0x2102);
        int opt = 0x98; p.putShort(opt, (short) 0x10b); p.putInt(opt + 92, 16);
        int dirs = opt + 96; p.putInt(dirs + 14 * 8, sectionRva); p.putInt(dirs + 14 * 8 + 4, cliSize);
        int sec = opt + 224; p.put(sec, (byte) '.'); p.putInt(sec + 8, sectionSize); p.putInt(sec + 12, sectionRva); p.putInt(sec + 16, rawSize); p.putInt(sec + 20, raw);
        p.putInt(raw, cliSize); p.putShort(raw + 4, (short) 2); p.putShort(raw + 6, (short) 5);
        p.putInt(raw + 8, sectionRva + cliSize); p.putInt(raw + 12, metadata.length);
        p.position(raw + cliSize); p.put(metadata);
        return p.array();
    }

    static final String DLL = "assets/bin/Data/Managed/Assembly-CSharp-firstpass.dll";

    public static void main(String[] args) {
        check(UnityOuyaNdkNameRule.moduleRefs(assembly("lib-ouya-ndk", "libc")).equals(List.of("lib-ouya-ndk", "libc")), "metadata reader");
        check(UnityOuyaNdkNameRule.candidate(DLL) && !UnityOuyaNdkNameRule.candidate("assets/bin/Data/Managed/x/y.dll") && !UnityOuyaNdkNameRule.candidate("lib/x.dll"), "candidate entries");
        List<String> apk = List.of("lib/armeabi-v7a/lib-ouya-ndk.so", "lib/armeabi-v7a/libunity.so", DLL);

        // The plugin assembly: only its ModuleRef index moves, onto "-ouya-ndk".
        byte[] original = assembly("libc", "lib-ouya-ndk");
        UnityOuyaNdkNameRule.Result r = UnityOuyaNdkNameRule.apply(Map.of(DLL, original), apk);
        check(r.status == CompatibilityEvidence.Status.VERIFIED, r.line());
        byte[] fixed = r.replacements.get(DLL);
        check(UnityOuyaNdkNameRule.moduleRefs(fixed).equals(List.of("libc", "-ouya-ndk")), "renamed: " + UnityOuyaNdkNameRule.moduleRefs(fixed));
        int diff = 0; for (int i = 0; i < original.length; i++) if (original[i] != fixed[i]) diff++;
        check(fixed.length == original.length && diff == 1, "one index byte changes (" + diff + ")");
        check(UnityOuyaNdkNameRule.moduleRefs(original).get(1).equals("lib-ouya-ndk"), "input not modified");

        // Not applicable: no library in the APK, the prefixed name already there, or no DllImport.
        check(UnityOuyaNdkNameRule.apply(Map.of(DLL, original), List.of(DLL)).replacements.isEmpty(), "no lib-ouya-ndk.so");
        check(UnityOuyaNdkNameRule.apply(Map.of(DLL, original), List.of("lib/armeabi-v7a/lib-ouya-ndk.so", "lib/armeabi-v7a/liblib-ouya-ndk.so")).replacements.isEmpty(), "liblib present");
        UnityOuyaNdkNameRule.Result none = UnityOuyaNdkNameRule.apply(Map.of(DLL, assembly("lib-ouya-ndk-extra")), apk);
        check(none.status == CompatibilityEvidence.Status.SKIPPED && none.replacements.isEmpty(), "longer name is not the plugin: " + none.line());
        check(UnityOuyaNdkNameRule.apply(Map.of(), apk).status == CompatibilityEvidence.Status.SKIPPED, "no assemblies");

        // Something that is not an assembly is reported, not changed.
        UnityOuyaNdkNameRule.Result bad = UnityOuyaNdkNameRule.apply(Map.of(DLL, "MZ lib-ouya-ndk".getBytes(StandardCharsets.US_ASCII)), apk);
        check(bad.status == CompatibilityEvidence.Status.UNSUPPORTED && bad.replacements.isEmpty(), bad.line());
        System.out.println("UnityOuyaNdkNameRuleTest passed");
    }
}
