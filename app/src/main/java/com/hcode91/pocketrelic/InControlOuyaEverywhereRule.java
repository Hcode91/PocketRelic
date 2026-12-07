package com.hcode91.pocketrelic;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * unity.incontrol-ouya-everywhere: on OUYA hardware InControl (Stolen Presents) reads the
 * controller through its OUYA Everywhere devices, which take the OUYA plugin's own input (the
 * route PocketRelic's touch pad and the OUYA SDK feed). It only adds them when
 * OuyaSDK.isRunningOnOUYASupportedHardware() is true, which on a phone it never is (the OUYA
 * system's hardware broadcast is missing), so the game saw no controller at all.
 *
 * InControl.OuyaEverywhereDeviceManager.Enable() calls that check once; the call is pointed at
 * OuyaSDK.isIAPInitComplete() instead (also static bool(), and already true there: InControl
 * waits for it before calling Enable). Only that call's 4-byte token changes; the hardware check
 * itself, and the rest of the game, are untouched.
 */
public final class InControlOuyaEverywhereRule {
    public static final String ID = "unity.incontrol-ouya-everywhere";
    static final String NAMESPACE = "InControl", TYPE = "OuyaEverywhereDeviceManager", METHOD = "Enable",
            HARDWARE = "isRunningOnOUYASupportedHardware", READY = "isIAPInitComplete";

    public static final class Result {
        public CompatibilityEvidence.Status status = CompatibilityEvidence.Status.SKIPPED;
        public String reason = "no InControl OUYA Everywhere manager";
        public final Map<String, byte[]> replacements = new LinkedHashMap<>();
        public String line() { return status + " " + ID + ": " + reason; }
    }

    private InControlOuyaEverywhereRule() {}

    public static boolean candidate(byte[] assembly) {
        return ApkRebuilder.contains(assembly, (TYPE + "\0").getBytes(StandardCharsets.US_ASCII))
            && ApkRebuilder.contains(assembly, (HARDWARE + "\0").getBytes(StandardCharsets.US_ASCII));
    }

    public static Result apply(Map<String, byte[]> assemblies) {
        Result r = new Result();
        List<String> failures = new ArrayList<>();
        for (Map.Entry<String, byte[]> a : assemblies.entrySet()) {
            if (!candidate(a.getValue())) continue;
            try {
                byte[] copy = a.getValue().clone();
                String why = patch(copy);
                if (why == null) r.replacements.put(a.getKey(), copy);
                else failures.add(why);
            } catch (RuntimeException e) {
                failures.add(e.getMessage());
            }
        }
        if (!r.replacements.isEmpty()) {
            r.status = CompatibilityEvidence.Status.VERIFIED;
            r.reason = "InControl now starts its OUYA controller devices once the OUYA plugin is ready (it waited for OUYA hardware), "
                + "so the game reads controllers the OUYA SDK has given a player number.";
        } else if (!failures.isEmpty()) {
            r.status = CompatibilityEvidence.Status.UNSUPPORTED;
            r.reason = "layout not recognised (" + String.join("; ", failures) + "); unchanged";
        }
        return r;
    }

    /** Null when patched, else why not. */
    static String patch(byte[] pe) {
        DotNetMetadata md = new DotNetMetadata(pe);
        int str = md.stringIndexSize(), refs = md.rows(DotNetMetadata.MEMBERREF);
        int nameAt = md.rowSize(DotNetMetadata.MEMBERREF) - str - md.blobIndexSize();
        int parentSize = nameAt;
        int hardware = -1, ready = -1;
        long hardwareParent = -1, readyParent = -2;
        for (int m = 1; m <= refs; m++) {
            int row = md.row(DotNetMetadata.MEMBERREF, m);
            String name = md.string(md.read(row + nameAt, str));
            if (HARDWARE.equals(name)) { if (hardware >= 0) return "two " + HARDWARE + " references"; hardware = m; hardwareParent = md.read(row, parentSize); }
            else if (READY.equals(name)) { if (ready >= 0) return "two " + READY + " references"; ready = m; readyParent = md.read(row, parentSize); }
        }
        if (hardware < 0 || ready < 0) return "OuyaSDK references missing";
        if (hardwareParent != readyParent) return "the two checks are on different classes";
        int types = md.rows(DotNetMetadata.TYPEDEF), methods = md.rows(DotNetMetadata.METHODDEF), typeRow = -1;
        for (int t = 1; t <= types; t++) {
            int at = md.row(DotNetMetadata.TYPEDEF, t);
            if (TYPE.equals(md.string(md.read(at + 4, str))) && NAMESPACE.equals(md.string(md.read(at + 4 + str, str)))) { typeRow = t; break; }
        }
        if (typeRow < 0) return "manager class missing";
        int methodIdx = md.idx(DotNetMetadata.METHODDEF), list = md.rowSize(DotNetMetadata.TYPEDEF) - methodIdx;
        long first = md.read(md.row(DotNetMetadata.TYPEDEF, typeRow) + list, methodIdx);
        long last = typeRow < types ? md.read(md.row(DotNetMetadata.TYPEDEF, typeRow + 1) + list, methodIdx) : methods + 1;
        DotNetMetadata.need(first >= 1 && last >= first && last <= methods + 1, "bad method list");
        int from = 0x0A000000 | hardware, to = 0x0A000000 | ready, patched = 0;
        for (long m = first; m < last; m++) {
            int row = md.row(DotNetMetadata.METHODDEF, (int) m);
            if (!METHOD.equals(md.string(md.read(row + 8, str)))) continue;
            int[] code = md.code(md.read(row, 4));
            int hits = 0, hit = -1;
            for (int i = code[0]; i + 5 <= code[0] + code[1]; i++)
                if ((pe[i] & 0xff) == 0x28 && md.b.getInt(i + 1) == from) { hits++; hit = i; }
            if (hits != 1) return METHOD + " has " + hits + " hardware checks";
            md.b.putInt(hit + 1, to);
            patched++;
        }
        return patched == 1 ? null : METHOD + " methods: " + patched;
    }
}
