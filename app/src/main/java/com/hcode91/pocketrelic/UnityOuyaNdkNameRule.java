package com.hcode91.pocketrelic;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * unity.ouya-ndk-name: the OUYA Unity plugin reads every button and stick through C# DllImport
 * calls into "lib-ouya-ndk" (isPressed, getAxis, ...). Unity on Android turns a DllImport name N
 * into "lib" + N + ".so", so it asks for liblib-ouya-ndk.so, which does not exist. The game's
 * Java side loads the library as lib-ouya-ndk.so. On a modern Android the lookup fails ("Unable
 * to find lib-ouya-ndk"), so the game never sees any controller input: not the touch pad, and
 * not a real controller either.
 *
 * The fix changes only the library name the managed assembly asks for: its ModuleRef row is
 * pointed three bytes further into the same string, "lib-ouya-ndk" becoming "-ouya-ndk". Unity
 * then asks for lib-ouya-ndk.so, the library the activity already loaded, so the Java input
 * callbacks and the C# reads share one copy. No string bytes, code or library files change.
 * Applies only when the APK ships lib-ouya-ndk.so and no liblib-ouya-ndk.so.
 */
public final class UnityOuyaNdkNameRule {
    public static final String ID = "unity.ouya-ndk-name";
    static final String NAME = "lib-ouya-ndk", NEW_NAME = "-ouya-ndk";
    static final String MANAGED = "assets/bin/Data/Managed/";

    public static final class Result {
        public CompatibilityEvidence.Status status = CompatibilityEvidence.Status.SKIPPED;
        public String reason = "no OUYA Unity input plugin";
        public final Map<String, byte[]> replacements = new LinkedHashMap<>();
        public String line() { return status + " " + ID + ": " + reason; }
    }

    private UnityOuyaNdkNameRule() {}

    /** Whether an entry name is a managed assembly this rule looks at. */
    public static boolean candidate(String entry) {
        return entry.startsWith(MANAGED) && entry.endsWith(".dll") && entry.indexOf('/', MANAGED.length()) < 0;
    }

    /**
     * {@code assemblies}: candidate entries (name to bytes) that contain the ASCII name;
     * {@code entries}: every entry name in the APK.
     */
    public static Result apply(Map<String, byte[]> assemblies, Collection<String> entries) {
        Result r = new Result();
        if (assemblies.isEmpty()) return r;
        boolean shipped = false, prefixed = false;
        for (String e : entries) {
            if (e.matches("lib/[^/]+/lib-ouya-ndk\\.so")) shipped = true;
            if (e.matches("lib/[^/]+/liblib-ouya-ndk\\.so")) prefixed = true;
        }
        if (!shipped) { r.reason = "the plugin's lib-ouya-ndk.so is not in the APK"; return r; }
        if (prefixed) { r.reason = "liblib-ouya-ndk.so already present"; return r; }
        int rows = 0;
        List<String> failures = new ArrayList<>();
        for (Map.Entry<String, byte[]> a : assemblies.entrySet()) {
            try {
                byte[] copy = a.getValue().clone();
                int n = rename(copy);
                if (n > 0) { r.replacements.put(a.getKey(), copy); rows += n; }
            } catch (RuntimeException e) {
                failures.add(a.getKey().substring(MANAGED.length()) + " (" + e.getMessage() + ")");
            }
        }
        if (rows > 0) {
            r.status = CompatibilityEvidence.Status.VERIFIED;
            r.reason = rows + " DllImport library name(s) \"" + NAME + "\" in " + String.join(", ", names(r.replacements.keySet()))
                + " now resolve to lib-ouya-ndk.so, the library the game already loads (Unity was asking for liblib-ouya-ndk.so and so read no controller input). Only the name index changed.";
        } else if (!failures.isEmpty()) {
            r.status = CompatibilityEvidence.Status.UNSUPPORTED;
            r.reason = "assembly layout not recognised: " + String.join(", ", failures) + "; unchanged";
        } else r.reason = "no DllImport of " + NAME;
        return r;
    }

    private static List<String> names(Collection<String> keys) {
        List<String> out = new ArrayList<>();
        for (String k : keys) out.add(k.substring(MANAGED.length()));
        return out;
    }

    // --- ECMA-335 metadata, just enough to reach the ModuleRef table ---

    private static void need(boolean ok, String why) { if (!ok) throw new IllegalArgumentException(why); }

    /** Repoints every ModuleRef named "lib-ouya-ndk" at "-ouya-ndk"; returns how many rows changed. */
    static int rename(byte[] pe) { return scan(pe, null); }

    /** The ModuleRef names of an assembly, in table order (for checks). */
    static List<String> moduleRefs(byte[] pe) { List<String> out = new ArrayList<>(); scan(pe.clone(), out); return out; }

    private static int scan(byte[] pe, List<String> names) {
        ByteBuffer b = ByteBuffer.wrap(pe).order(ByteOrder.LITTLE_ENDIAN);
        need(pe.length > 0x80 && b.getShort(0) == 0x5a4d, "not a PE file");
        int nt = b.getInt(0x3c);
        need(nt > 0 && nt + 24 < pe.length && b.getInt(nt) == 0x4550, "no PE header");
        int sections = b.getShort(nt + 6) & 0xffff, optSize = b.getShort(nt + 20) & 0xffff, opt = nt + 24;
        int magic = b.getShort(opt) & 0xffff;
        need(magic == 0x10b || magic == 0x20b, "unknown optional header");
        int dirs = opt + (magic == 0x10b ? 96 : 112);
        need(dirs + 15 * 8 <= opt + optSize, "no CLI directory");
        int cliRva = b.getInt(dirs + 14 * 8);
        int secTable = opt + optSize;
        need(sections > 0 && sections < 96 && secTable + sections * 40 <= pe.length, "bad section table");
        int cli = offset(b, secTable, sections, cliRva, 72);
        int md = offset(b, secTable, sections, b.getInt(cli + 8), b.getInt(cli + 12));
        int mdSize = b.getInt(cli + 12);
        need(b.getInt(md) == 0x424a5342, "no metadata root");
        int verLen = b.getInt(md + 12);
        need(verLen >= 0 && verLen <= 256, "bad metadata version");
        int p = md + 16 + verLen;
        int streams = b.getShort(p + 2) & 0xffff;
        p += 4;
        int tables = -1, tablesSize = 0, strings = -1, stringsSize = 0;
        for (int i = 0; i < streams; i++) {
            need(p + 8 < md + mdSize, "bad stream header");
            int off = b.getInt(p), size = b.getInt(p + 4);
            int end = p + 8;
            while (pe[end] != 0) end++;
            String name = new String(pe, p + 8, end - p - 8, StandardCharsets.US_ASCII);
            need(off >= 0 && size >= 0 && (long) off + size <= mdSize, "stream outside metadata");
            if (name.equals("#~")) { tables = md + off; tablesSize = size; }
            else if (name.equals("#-")) throw new IllegalArgumentException("uncompressed tables");
            else if (name.equals("#Strings")) { strings = md + off; stringsSize = size; }
            p = (end + 4) & ~3;
        }
        need(tables >= 0 && strings >= 0, "missing #~ or #Strings");
        int heaps = pe[tables + 6] & 0xff;
        long valid = b.getLong(tables + 8);
        int[] count = new int[64];
        int q = tables + 24;
        for (int t = 0; t < 64; t++) if ((valid >>> t & 1) != 0) { count[t] = b.getInt(q); q += 4; }
        if ((heaps & 0x40) != 0) q += 4;
        int str = (heaps & 1) != 0 ? 4 : 2, guid = (heaps & 2) != 0 ? 4 : 2, blob = (heaps & 4) != 0 ? 4 : 2;
        // Row sizes of tables 0x00..0x19, in order.
        int typeDefOrRef = coded(count, 2, 0x02, 0x01, 0x1b);
        int hasConstant = coded(count, 2, 0x04, 0x08, 0x17);
        int hasCustomAttribute = coded(count, 5, 0x06, 0x04, 0x01, 0x02, 0x08, 0x09, 0x0a, 0x00, 0x0e, 0x17, 0x14, 0x11, 0x1a, 0x1b, 0x20, 0x23, 0x26, 0x27, 0x28, 0x2a, 0x2c, 0x2b);
        int hasFieldMarshal = coded(count, 1, 0x04, 0x08);
        int hasDeclSecurity = coded(count, 2, 0x02, 0x06, 0x20);
        int memberRefParent = coded(count, 3, 0x02, 0x01, 0x1a, 0x06, 0x1b);
        int hasSemantics = coded(count, 1, 0x14, 0x17);
        int methodDefOrRef = coded(count, 1, 0x06, 0x0a);
        int customAttributeType = coded(count, 3, 0x06, 0x0a);
        int resolutionScope = coded(count, 2, 0x00, 0x1a, 0x23, 0x01);
        int[] row = {
            2 + str + 3 * guid,                                        // Module
            resolutionScope + 2 * str,                                 // TypeRef
            4 + 2 * str + typeDefOrRef + idx(count, 0x04) + idx(count, 0x06), // TypeDef
            idx(count, 0x04),                                          // FieldPtr
            2 + str + blob,                                            // Field
            idx(count, 0x06),                                          // MethodPtr
            8 + str + blob + idx(count, 0x08),                         // MethodDef
            idx(count, 0x08),                                          // ParamPtr
            4 + str,                                                   // Param
            idx(count, 0x02) + typeDefOrRef,                           // InterfaceImpl
            memberRefParent + str + blob,                              // MemberRef
            2 + hasConstant + blob,                                    // Constant
            hasCustomAttribute + customAttributeType + blob,           // CustomAttribute
            hasFieldMarshal + blob,                                    // FieldMarshal
            2 + hasDeclSecurity + blob,                                // DeclSecurity
            6 + idx(count, 0x02),                                      // ClassLayout
            4 + idx(count, 0x04),                                      // FieldLayout
            blob,                                                      // StandAloneSig
            idx(count, 0x02) + idx(count, 0x14),                       // EventMap
            idx(count, 0x14),                                          // EventPtr
            2 + str + typeDefOrRef,                                    // Event
            idx(count, 0x02) + idx(count, 0x17),                       // PropertyMap
            idx(count, 0x17),                                          // PropertyPtr
            2 + str + blob,                                            // Property
            2 + idx(count, 0x06) + hasSemantics,                       // MethodSemantics
            idx(count, 0x02) + 2 * methodDefOrRef,                     // MethodImpl
        };
        for (int t = 0; t < 0x1a; t++) q += row[t] * count[t];
        need(q + (long) count[0x1a] * str <= tables + tablesSize, "ModuleRef table outside #~");
        byte[] want = NAME.getBytes(StandardCharsets.US_ASCII);
        int changed = 0;
        for (int i = 0; i < count[0x1a]; i++) {
            int at = q + i * str;
            long index = str == 4 ? b.getInt(at) & 0xffffffffL : b.getShort(at) & 0xffff;
            need(index < stringsSize, "ModuleRef name outside #Strings");
            int s = strings + (int) index;
            if (names != null) {
                int e = s;
                while (e < strings + stringsSize && pe[e] != 0) e++;
                names.add(new String(pe, s, e - s, StandardCharsets.UTF_8));
                continue;
            }
            boolean match = index + want.length < stringsSize && pe[s + want.length] == 0;
            for (int k = 0; match && k < want.length; k++) match = pe[s + k] == want[k];
            if (!match) continue;
            long moved = index + (NAME.length() - NEW_NAME.length());
            need(str == 4 || moved <= 0xffff, "string index overflow");
            if (str == 4) b.putInt(at, (int) moved); else b.putShort(at, (short) moved);
            changed++;
        }
        return changed;
    }

    private static int idx(int[] count, int table) { return count[table] > 0xffff ? 4 : 2; }

    private static int coded(int[] count, int bits, int... tables) {
        int max = 0;
        for (int t : tables) max = Math.max(max, count[t]);
        return max < (1 << (16 - bits)) ? 2 : 4;
    }

    private static int offset(ByteBuffer b, int table, int sections, int rva, int size) {
        for (int i = 0; i < sections; i++) {
            int s = table + i * 40;
            int va = b.getInt(s + 12), vsize = Math.max(b.getInt(s + 8), b.getInt(s + 16)), raw = b.getInt(s + 20), rawSize = b.getInt(s + 16);
            if (rva >= va && rva - va < vsize) {
                int off = raw + (rva - va);
                need(rva - va + size <= rawSize && off + size <= b.capacity(), "data outside section");
                return off;
            }
        }
        throw new IllegalArgumentException("RVA not in any section");
    }
}
