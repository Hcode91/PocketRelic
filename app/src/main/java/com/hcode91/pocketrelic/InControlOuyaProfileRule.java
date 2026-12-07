package com.hcode91.pocketrelic;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * unity.incontrol-ouya-profile: Unity games built on the InControl input library (Stolen
 * Presents) read the controller through InputManager.ActiveDevice, not the OUYA plugin. Off OUYA
 * hardware InControl never starts its OUYA device manager, so it only knows controllers by
 * name. Its "OUYA Game Controller" profile (InControl.OuyaLinuxProfile) maps exactly the raw
 * OUYA button order Unity sees on Android (O = button 0, U = 1, Y = 2, A = 3, bumpers 4/5, d-pad
 * 8-11, left stick on axes 0/1), but it is marked Linux-only, so on a phone the controller is an
 * "Unknown Device" whose buttons reach nothing the game reads.
 *
 * The fix changes the one platform string in that profile's constructor: its ldstr of "Linux"
 * becomes an ldstr of the "Android" string the assembly already has (InControl's Android
 * profiles use it). Both are 4-byte tokens, so only those 4 bytes change. Other Linux profiles
 * share the "Linux" literal and are left as they were. PocketRelic's Shizuku virtual controller
 * is named "OUYA Game Controller" and sends that button order, so it now drives the game; a
 * real OUYA controller does too.
 */
public final class InControlOuyaProfileRule {
    public static final String ID = "unity.incontrol-ouya-profile";
    static final String NAMESPACE = "InControl", TYPE = "OuyaLinuxProfile";

    public static final class Result {
        public CompatibilityEvidence.Status status = CompatibilityEvidence.Status.SKIPPED;
        public String reason = "no InControl OUYA profile";
        public final Map<String, byte[]> replacements = new LinkedHashMap<>();
        public String line() { return status + " " + ID + ": " + reason; }
    }

    private InControlOuyaProfileRule() {}

    /** Quick check before parsing: the assembly names the profile class. */
    public static boolean candidate(byte[] assembly) {
        return ApkRebuilder.contains(assembly, (TYPE + "\0").getBytes(StandardCharsets.US_ASCII));
    }

    public static Result apply(Map<String, byte[]> assemblies) {
        Result r = new Result();
        List<String> failures = new ArrayList<>();
        for (Map.Entry<String, byte[]> a : assemblies.entrySet()) {
            if (!candidate(a.getValue())) continue;
            try {
                byte[] copy = a.getValue().clone();
                String why = patch(copy);
                if (why == null) {
                    r.replacements.put(a.getKey(), copy);
                } else failures.add(why);
            } catch (RuntimeException e) {
                failures.add(e.getMessage());
            }
        }
        if (!r.replacements.isEmpty()) {
            r.status = CompatibilityEvidence.Status.VERIFIED;
            r.reason = "InControl's \"OUYA Game Controller\" profile now works on Android (it was Linux-only), so the game reads that controller. "
                + "Use the input mode \"Virtual controller (Shizuku)\" for the touch pad: the game's controls come through InControl, not the OUYA plugin.";
        } else if (!failures.isEmpty()) {
            r.status = CompatibilityEvidence.Status.UNSUPPORTED;
            r.reason = "profile layout not recognised (" + String.join("; ", failures) + "); unchanged";
        }
        return r;
    }

    /** Null when patched, else why not. */
    static String patch(byte[] pe) {
        DotNetMetadata md = new DotNetMetadata(pe);
        int linux = md.userString("Linux"), android = md.userString("Android");
        if (linux < 0 || android < 0) return "platform strings missing";
        int str = md.stringIndexSize(), types = md.rows(DotNetMetadata.TYPEDEF), methods = md.rows(DotNetMetadata.METHODDEF);
        int typeRow = -1;
        for (int t = 1; t <= types; t++) {
            int at = md.row(DotNetMetadata.TYPEDEF, t); // flags(4) name namespace extends fieldList methodList
            if (TYPE.equals(md.string(md.read(at + 4, str))) && NAMESPACE.equals(md.string(md.read(at + 4 + str, str)))) { typeRow = t; break; }
        }
        if (typeRow < 0) return "profile class missing";
        int methodIdx = md.idx(DotNetMetadata.METHODDEF), list = md.rowSize(DotNetMetadata.TYPEDEF) - methodIdx;
        long first = md.read(md.row(DotNetMetadata.TYPEDEF, typeRow) + list, methodIdx);
        long last = typeRow < types ? md.read(md.row(DotNetMetadata.TYPEDEF, typeRow + 1) + list, methodIdx) : methods + 1;
        DotNetMetadata.need(first >= 1 && last >= first && last <= methods + 1, "bad method list");
        int patched = 0;
        for (long m = first; m < last; m++) {
            int row = md.row(DotNetMetadata.METHODDEF, (int) m);
            if (!".ctor".equals(md.string(md.read(row + 8, str)))) continue;
            int[] code = md.code(md.read(row, 4));
            int hits = 0, hit = -1;
            for (int i = code[0]; i + 5 <= code[0] + code[1]; i++)
                if ((pe[i] & 0xff) == 0x72 && md.b.getInt(i + 1) == linux) { hits++; hit = i; }
            if (hits != 1) return "constructor has " + hits + " \"Linux\" strings";
            md.b.putInt(hit + 1, android);
            patched++;
        }
        return patched == 1 ? null : "constructors: " + patched;
    }
}
