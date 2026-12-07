package com.hcode91.pocketrelic;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/**
 * Just enough of ECMA-335 to find things in a Unity game's managed assembly (a PE file with
 * .NET metadata): the #~ tables up to ModuleRef (0x1A), #Strings, #US and method bodies.
 * Every read is bounds-checked; anything unexpected throws IllegalArgumentException, which the
 * rules report as "layout not recognised" and leave the file unchanged.
 */
final class DotNetMetadata {
    static final int TYPEDEF = 0x02, METHODDEF = 0x06, MEMBERREF = 0x0A, MODULEREF = 0x1A;

    final byte[] pe;
    final ByteBuffer b;
    private final int secTable, sections;
    final int strings, stringsSize, userStrings, userStringsSize;
    private final int[] count = new int[64], tableStart = new int[0x1B], rowSize = new int[0x1B];
    private final int str, blobSize;

    static void need(boolean ok, String why) { if (!ok) throw new IllegalArgumentException(why); }

    DotNetMetadata(byte[] pe) {
        this.pe = pe;
        b = ByteBuffer.wrap(pe).order(ByteOrder.LITTLE_ENDIAN);
        need(pe.length > 0x80 && b.getShort(0) == 0x5a4d, "not a PE file");
        int nt = b.getInt(0x3c);
        need(nt > 0 && nt + 24 < pe.length && b.getInt(nt) == 0x4550, "no PE header");
        sections = b.getShort(nt + 6) & 0xffff;
        int optSize = b.getShort(nt + 20) & 0xffff, opt = nt + 24;
        int magic = b.getShort(opt) & 0xffff;
        need(magic == 0x10b || magic == 0x20b, "unknown optional header");
        int dirs = opt + (magic == 0x10b ? 96 : 112);
        need(dirs + 15 * 8 <= opt + optSize, "no CLI directory");
        secTable = opt + optSize;
        need(sections > 0 && sections < 96 && secTable + sections * 40 <= pe.length, "bad section table");
        int cli = offset(b.getInt(dirs + 14 * 8), 72);
        int mdSize = b.getInt(cli + 12);
        int md = offset(b.getInt(cli + 8), mdSize);
        need(b.getInt(md) == 0x424a5342, "no metadata root");
        int verLen = b.getInt(md + 12);
        need(verLen >= 0 && verLen <= 256, "bad metadata version");
        int p = md + 16 + verLen;
        int streams = b.getShort(p + 2) & 0xffff;
        p += 4;
        int tables = -1, tablesSize = 0, s = -1, sSize = 0, us = -1, usSize = 0;
        for (int i = 0; i < streams; i++) {
            need(p + 8 < md + mdSize, "bad stream header");
            int off = b.getInt(p), size = b.getInt(p + 4);
            int end = p + 8;
            while (end < md + mdSize && pe[end] != 0) end++;
            String name = new String(pe, p + 8, end - p - 8, StandardCharsets.US_ASCII);
            need(off >= 0 && size >= 0 && (long) off + size <= mdSize, "stream outside metadata");
            if (name.equals("#~")) { tables = md + off; tablesSize = size; }
            else if (name.equals("#-")) throw new IllegalArgumentException("uncompressed tables");
            else if (name.equals("#Strings")) { s = md + off; sSize = size; }
            else if (name.equals("#US")) { us = md + off; usSize = size; }
            p = (end + 4) & ~3;
        }
        need(tables >= 0 && s >= 0, "missing #~ or #Strings");
        strings = s; stringsSize = sSize; userStrings = us; userStringsSize = us < 0 ? 0 : usSize;
        int heaps = pe[tables + 6] & 0xff;
        long valid = b.getLong(tables + 8);
        int q = tables + 24;
        for (int t = 0; t < 64; t++) if ((valid >>> t & 1) != 0) { count[t] = b.getInt(q); need(count[t] >= 0, "bad row count"); q += 4; }
        if ((heaps & 0x40) != 0) q += 4;
        str = (heaps & 1) != 0 ? 4 : 2;
        int guid = (heaps & 2) != 0 ? 4 : 2, blob = (heaps & 4) != 0 ? 4 : 2;
        blobSize = blob;
        int typeDefOrRef = coded(2, 0x02, 0x01, 0x1b);
        int hasConstant = coded(2, 0x04, 0x08, 0x17);
        int hasCustomAttribute = coded(5, 0x06, 0x04, 0x01, 0x02, 0x08, 0x09, 0x0a, 0x00, 0x0e, 0x17, 0x14, 0x11, 0x1a, 0x1b, 0x20, 0x23, 0x26, 0x27, 0x28, 0x2a, 0x2c, 0x2b);
        int hasFieldMarshal = coded(1, 0x04, 0x08);
        int hasDeclSecurity = coded(2, 0x02, 0x06, 0x20);
        int memberRefParent = coded(3, 0x02, 0x01, 0x1a, 0x06, 0x1b);
        int hasSemantics = coded(1, 0x14, 0x17);
        int methodDefOrRef = coded(1, 0x06, 0x0a);
        int customAttributeType = coded(3, 0x06, 0x0a);
        int resolutionScope = coded(2, 0x00, 0x1a, 0x23, 0x01);
        int[] row = {
            2 + str + 3 * guid,                                        // Module
            resolutionScope + 2 * str,                                 // TypeRef
            4 + 2 * str + typeDefOrRef + idx(0x04) + idx(0x06),        // TypeDef
            idx(0x04),                                                 // FieldPtr
            2 + str + blob,                                            // Field
            idx(0x06),                                                 // MethodPtr
            8 + str + blob + idx(0x08),                                // MethodDef
            idx(0x08),                                                 // ParamPtr
            4 + str,                                                   // Param
            idx(0x02) + typeDefOrRef,                                  // InterfaceImpl
            memberRefParent + str + blob,                              // MemberRef
            2 + hasConstant + blob,                                    // Constant
            hasCustomAttribute + customAttributeType + blob,           // CustomAttribute
            hasFieldMarshal + blob,                                    // FieldMarshal
            2 + hasDeclSecurity + blob,                                // DeclSecurity
            6 + idx(0x02),                                             // ClassLayout
            4 + idx(0x04),                                             // FieldLayout
            blob,                                                      // StandAloneSig
            idx(0x02) + idx(0x14),                                     // EventMap
            idx(0x14),                                                 // EventPtr
            2 + str + typeDefOrRef,                                    // Event
            idx(0x02) + idx(0x17),                                     // PropertyMap
            idx(0x17),                                                 // PropertyPtr
            2 + str + blob,                                            // Property
            2 + idx(0x06) + hasSemantics,                              // MethodSemantics
            idx(0x02) + 2 * methodDefOrRef,                            // MethodImpl
            str,                                                       // ModuleRef
        };
        for (int t = 0; t <= MODULEREF; t++) { tableStart[t] = q; rowSize[t] = row[t]; q += row[t] * count[t]; }
        need(q <= tables + tablesSize, "tables outside #~");
        need(count[0x03] == 0 && count[0x05] == 0, "pointer tables");
    }

    int rows(int table) { return count[table]; }
    int rowSize(int table) { return rowSize[table]; }
    int stringIndexSize() { return str; }
    int blobIndexSize() { return blobSize; }
    /** File offset of row {@code n} (1-based) of a table. */
    int row(int table, int n) { need(n >= 1 && n <= count[table], "row out of range"); return tableStart[table] + (n - 1) * rowSize[table]; }
    int idx(int table) { return count[table] > 0xffff ? 4 : 2; }
    long read(int at, int size) { return size == 4 ? b.getInt(at) & 0xffffffffL : b.getShort(at) & 0xffff; }

    private int coded(int bits, int... tables) {
        int max = 0;
        for (int t : tables) max = Math.max(max, count[t]);
        return max < (1 << (16 - bits)) ? 2 : 4;
    }

    String string(long index) {
        need(index >= 0 && index < stringsSize, "string outside #Strings");
        int s = strings + (int) index, e = s;
        while (e < strings + stringsSize && pe[e] != 0) e++;
        need(e < strings + stringsSize, "unterminated string");
        return new String(pe, s, e - s, StandardCharsets.UTF_8);
    }

    /** The ldstr token (0x70xxxxxx) of a #US string, or -1. */
    int userString(String value) {
        if (userStrings < 0) return -1;
        int i = 1;
        while (i < userStringsSize) {
            int at = userStrings + i, len = pe[at] & 0xff, head = 1;
            if ((len & 0x80) == 0) { /* one byte */ }
            else if ((len & 0xc0) == 0x80) { len = ((len & 0x3f) << 8) | (pe[at + 1] & 0xff); head = 2; }
            else { len = ((len & 0x1f) << 24) | ((pe[at + 1] & 0xff) << 16) | ((pe[at + 2] & 0xff) << 8) | (pe[at + 3] & 0xff); head = 4; }
            if (len == 0) { i += head; continue; }
            need(i + head + len <= userStringsSize, "#US entry outside heap");
            if (len == value.length() * 2 + 1) {
                boolean same = true;
                for (int k = 0; same && k < value.length(); k++)
                    same = pe[at + head + 2 * k] == (byte) value.charAt(k) && pe[at + head + 2 * k + 1] == (byte) (value.charAt(k) >> 8);
                if (same) return 0x70000000 | i;
            }
            i += head + len;
        }
        return -1;
    }

    /** File offset of a method body's code and its length, as {start, length}. */
    int[] code(long rva) {
        need(rva > 0, "no body");
        int at = offset((int) rva, 1);
        int first = pe[at] & 0xff;
        if ((first & 3) == 2) return new int[]{at + 1, first >> 2};
        need((first & 3) == 3, "unknown method header");
        int size = (b.getShort(at) >> 12 & 0xf) * 4, length = b.getInt(at + 4);
        need(size == 12 && length >= 0, "unknown fat header");
        offset((int) rva, size + length);
        return new int[]{at + size, length};
    }

    int offset(int rva, int size) {
        for (int i = 0; i < sections; i++) {
            int s = secTable + i * 40;
            int va = b.getInt(s + 12), vsize = Math.max(b.getInt(s + 8), b.getInt(s + 16)), raw = b.getInt(s + 20), rawSize = b.getInt(s + 16);
            if (rva >= va && rva - va < vsize) {
                int off = raw + (rva - va);
                need(size >= 0 && rva - va + (long) size <= rawSize && off + (long) size <= pe.length, "data outside section");
                return off;
            }
        }
        throw new IllegalArgumentException("RVA not in any section");
    }
}
