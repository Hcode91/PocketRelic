package com.hcode91.pocketrelic;

import java.util.*;
import org.jf.dexlib2.AccessFlags;
import org.jf.dexlib2.Opcode;
import org.jf.dexlib2.builder.Label;
import org.jf.dexlib2.builder.MutableMethodImplementation;
import org.jf.dexlib2.builder.instruction.*;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.immutable.ImmutableClassDef;
import org.jf.dexlib2.immutable.ImmutableMethod;
import org.jf.dexlib2.immutable.reference.ImmutableFieldReference;
import org.jf.dexlib2.immutable.reference.ImmutableMethodReference;
import org.jf.dexlib2.writer.io.MemoryDataStore;
import org.jf.dexlib2.writer.pool.DexPool;

/**
 * loot.lootnetworking-offline: LOOT Entertainment's account server (lootnetworking.com) is gone,
 * so Forsaken Planet stops at its login screen ("Try again"): every menu sits behind a login,
 * the store and the player's loadout. The game's levels, characters and gear are all in the APK.
 *
 * Applied only when the game's managed code names lootnetworking.com. Unity's Java web request
 * class, com.unity3d.player.WWW, gets a new run() that first asks the helper's LootNetworking
 * which URL to fetch: for lootnetworking.com it answers on the phone (LootServer) and returns a
 * file:// URL holding the answer, and the post body and headers are dropped (a file can't take
 * them). The original run() is kept, renamed, and does the rest. Every other request is unchanged.
 *
 * The WWW class is recognised by shape, not by its obfuscated field names: it extends Thread,
 * has native doneCallback(I) and exactly one String, one byte[] and one Map field.
 */
public final class LootNetworkingOfflineRule {
    public static final String ID = "loot.lootnetworking-offline";
    static final String WWW = "Lcom/unity3d/player/WWW;";
    static final String HELPER = "Lio/github/hcode91/pocketouya/bridge/LootNetworking;";
    static final String ORIGINAL = "pocketrelicOriginal_run";
    static final String MARKER = "lootnetworking.com";

    public static final class Result {
        public CompatibilityEvidence.Status status = CompatibilityEvidence.Status.SKIPPED;
        public String reason = "game does not use lootnetworking.com";
        public final Map<String, byte[]> replacements = new LinkedHashMap<>();
        public boolean needsBridge;
        public String line() { return status + " " + ID + ": " + reason; }
    }

    private LootNetworkingOfflineRule() {}

    /** Whether a managed assembly contains the server's name (as a UTF-16 C# string literal). */
    public static boolean namesServer(byte[] assembly) {
        byte[] wide = new byte[MARKER.length() * 2];
        for (int i = 0; i < MARKER.length(); i++) wide[2 * i] = (byte) MARKER.charAt(i);
        return ApkRebuilder.contains(assembly, wide);
    }

    public static Result apply(Map<String, byte[]> dex, boolean lootGame) {
        Result r = new Result();
        if (!lootGame) return r;
        try {
            for (Map.Entry<String, byte[]> file : dex.entrySet()) {
                DexBackedDexFile d = new DexBackedDexFile(null, file.getValue());
                ClassDef www = null;
                for (ClassDef c : d.getClasses()) if (c.getType().equals(WWW)) www = c;
                if (www == null) continue;
                String why = shape(www);
                if (why != null) { r.status = CompatibilityEvidence.Status.UNSUPPORTED; r.reason = "Unity WWW layout not recognised (" + why + "); unchanged"; return r; }
                DexPool pool = new DexPool(d.getOpcodes());
                for (ClassDef c : d.getClasses()) pool.internClass(c.getType().equals(WWW) ? rewrite(c) : c);
                MemoryDataStore out = new MemoryDataStore();
                pool.writeTo(out);
                r.replacements.put(file.getKey(), out.getData());
                r.needsBridge = true;
                r.status = CompatibilityEvidence.Status.VERIFIED;
                r.reason = "requests to lootnetworking.com (login, store, loadout, match results) are answered on the phone; progress, coins and gear are saved there. Item prices and level requirements are PocketRelic's own (LOOT's list is lost); nothing can be bought with real money";
                return r;
            }
            r.status = CompatibilityEvidence.Status.UNSUPPORTED;
            r.reason = "no Unity WWW class; unchanged";
        } catch (Exception e) {
            r.status = CompatibilityEvidence.Status.UNSUPPORTED;
            r.reason = "cannot inspect DEX (" + e.getMessage() + "); unchanged";
            r.replacements.clear(); r.needsBridge = false;
        }
        return r;
    }

    static Field field(ClassDef c, String type) {
        Field found = null;
        for (Field f : c.getInstanceFields()) if (f.getType().equals(type)) { if (found != null) return null; found = f; }
        return found;
    }

    /** Null if the class has the expected shape, else why not. */
    static String shape(ClassDef c) {
        if (!"Ljava/lang/Thread;".equals(c.getSuperclass())) return "not a Thread";
        if (field(c, "Ljava/lang/String;") == null || field(c, "[B") == null || field(c, "Ljava/util/Map;") == null) return "URL/post/header fields";
        boolean callback = false, run = false;
        for (Method m : c.getMethods()) {
            if (m.getName().equals(ORIGINAL)) return "already changed";
            if (m.getName().equals("doneCallback") && m.getParameterTypes().equals(List.of("I")) && AccessFlags.NATIVE.isSet(m.getAccessFlags())) callback = true;
            if (m.getName().equals("run") && m.getParameterTypes().isEmpty() && m.getReturnType().equals("V") && m.getImplementation() != null
                && AccessFlags.PUBLIC.isSet(m.getAccessFlags()) && !AccessFlags.STATIC.isSet(m.getAccessFlags())) run = true;
        }
        if (!callback) return "no native doneCallback";
        if (!run) return "no run()";
        return null;
    }

    static ClassDef rewrite(ClassDef c) {
        Field url = field(c, "Ljava/lang/String;"), post = field(c, "[B"), headers = field(c, "Ljava/util/Map;");
        List<Method> methods = new ArrayList<>();
        for (Method m : c.getMethods()) {
            if (m.getName().equals("run") && m.getParameterTypes().isEmpty() && m.getReturnType().equals("V")) {
                int flags = (m.getAccessFlags() & ~(AccessFlags.PUBLIC.getValue() | AccessFlags.PROTECTED.getValue())) | AccessFlags.PRIVATE.getValue() | AccessFlags.SYNTHETIC.getValue();
                methods.add(new ImmutableMethod(c.getType(), ORIGINAL, m.getParameters(), "V", flags, m.getAnnotations(), m.getHiddenApiRestrictions(), m.getImplementation()));
            } else methods.add(m);
        }
        // v0 = url, v1 = post / null, v2 = answer, v3 = this
        MutableMethodImplementation code = new MutableMethodImplementation(4);
        code.addInstruction(new BuilderInstruction22c(Opcode.IGET_OBJECT, 0, 3, ref(url)));
        code.addInstruction(new BuilderInstruction22c(Opcode.IGET_OBJECT, 1, 3, ref(post)));
        code.addInstruction(new BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 1, 0, 0, 0,
            new ImmutableMethodReference(HELPER, "wwwUrl", List.of("Ljava/lang/String;", "[B"), "Ljava/lang/String;")));
        code.addInstruction(new BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 2));
        code.addInstruction(new BuilderInstruction10x(Opcode.NOP)); // becomes if-eq v2, v0 -> original
        code.addInstruction(new BuilderInstruction22c(Opcode.IPUT_OBJECT, 2, 3, ref(url)));
        code.addInstruction(new BuilderInstruction11n(Opcode.CONST_4, 1, 0));
        code.addInstruction(new BuilderInstruction22c(Opcode.IPUT_OBJECT, 1, 3, ref(post)));
        code.addInstruction(new BuilderInstruction22c(Opcode.IPUT_OBJECT, 1, 3, ref(headers)));
        code.addInstruction(new BuilderInstruction35c(Opcode.INVOKE_DIRECT, 1, 3, 0, 0, 0, 0, new ImmutableMethodReference(c.getType(), ORIGINAL, List.of(), "V")));
        code.addInstruction(new BuilderInstruction10x(Opcode.RETURN_VOID));
        Label original = code.newLabelForIndex(9);
        code.replaceInstruction(4, new BuilderInstruction22t(Opcode.IF_EQ, 2, 0, original));
        methods.add(new ImmutableMethod(c.getType(), "run", List.of(), "V", AccessFlags.PUBLIC.getValue(), Set.of(), Set.of(), code));
        return new ImmutableClassDef(c.getType(), c.getAccessFlags(), c.getSuperclass(), c.getInterfaces(), c.getSourceFile(), c.getAnnotations(), c.getFields(), methods);
    }

    private static ImmutableFieldReference ref(Field f) { return new ImmutableFieldReference(f.getDefiningClass(), f.getName(), f.getType()); }

}
