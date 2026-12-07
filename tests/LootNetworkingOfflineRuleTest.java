package com.hcode91.pocketrelic;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.iface.instruction.*;
import org.jf.dexlib2.iface.reference.*;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.immutable.instruction.*;

/** Host tests for LootNetworkingOfflineRule against Unity 4's WWW shape. */
public final class LootNetworkingOfflineRuleTest {
    static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
    static final String WWW = LootNetworkingOfflineRule.WWW;

    static ClassDef www(boolean withMap) {
        List<Field> fields = new ArrayList<>();
        fields.add(new ImmutableField(WWW, "a", "I", 2, null, Set.of(), Set.of()));
        fields.add(new ImmutableField(WWW, "c", "Ljava/lang/String;", 2, null, Set.of(), Set.of()));
        fields.add(new ImmutableField(WWW, "d", "[B", 2, null, Set.of(), Set.of()));
        if (withMap) fields.add(new ImmutableField(WWW, "e", "Ljava/util/Map;", 2, null, Set.of(), Set.of()));
        List<Method> methods = new ArrayList<>();
        methods.add(new ImmutableMethod(WWW, "doneCallback", List.of(new ImmutableMethodParameter("I", Set.of(), null)), "V",
            AccessFlags.PRIVATE.getValue() | AccessFlags.STATIC.getValue() | AccessFlags.NATIVE.getValue(), Set.of(), Set.of(), null));
        methods.add(new ImmutableMethod(WWW, "run", List.of(), "V", AccessFlags.PUBLIC.getValue(), Set.of(), Set.of(),
            new ImmutableMethodImplementation(1, List.of(new ImmutableInstruction10x(Opcode.RETURN_VOID)), List.of(), List.of())));
        return new ImmutableClassDef(WWW, 0, "Ljava/lang/Thread;", List.of(), null, Set.of(), fields, methods);
    }

    public static void main(String[] args) throws Exception {
        // Only games whose code names lootnetworking.com.
        check(LootNetworkingOfflineRule.namesServer("x\0l\0o\0o\0t\0n\0e\0t\0w\0o\0r\0k\0i\0n\0g\0.\0c\0o\0m\0y".getBytes(StandardCharsets.ISO_8859_1)), "UTF-16 literal found");
        check(!LootNetworkingOfflineRule.namesServer("lootnetworking.com".getBytes(StandardCharsets.US_ASCII)), "ASCII alone isn't a C# literal");
        Map<String, byte[]> dex = Map.of("classes.dex", GeneralCompatibilityTest.dex(www(true)));
        check(LootNetworkingOfflineRule.apply(dex, false).replacements.isEmpty(), "other games untouched");

        LootNetworkingOfflineRule.Result r = LootNetworkingOfflineRule.apply(dex, true);
        check(r.status == CompatibilityEvidence.Status.VERIFIED && r.needsBridge, r.line());
        ClassDef c = null;
        for (ClassDef k : new DexBackedDexFile(Opcodes.forApi(23), r.replacements.get("classes.dex")).getClasses()) if (k.getType().equals(WWW)) c = k;
        Method run = null, original = null;
        for (Method m : c.getMethods()) { if (m.getName().equals("run")) run = m; if (m.getName().equals(LootNetworkingOfflineRule.ORIGINAL)) original = m; }
        check(run != null && AccessFlags.PUBLIC.isSet(run.getAccessFlags()) && original != null && AccessFlags.PRIVATE.isSet(original.getAccessFlags()), "run kept public, original private");
        List<String> calls = new ArrayList<>();
        int puts = 0;
        for (Instruction i : run.getImplementation().getInstructions()) {
            if (i instanceof ReferenceInstruction && ((ReferenceInstruction) i).getReference() instanceof MethodReference) {
                MethodReference m = (MethodReference) ((ReferenceInstruction) i).getReference();
                calls.add(m.getDefiningClass() + "->" + m.getName());
            }
            if (i.getOpcode() == Opcode.IPUT_OBJECT) puts++;
        }
        check(calls.equals(List.of(LootNetworkingOfflineRule.HELPER + "->wwwUrl", WWW + "->" + LootNetworkingOfflineRule.ORIGINAL)), "calls: " + calls);
        check(puts == 3, "URL replaced, post and headers dropped");

        // Unknown shapes and second runs are left alone.
        check(LootNetworkingOfflineRule.apply(Map.of("classes.dex", GeneralCompatibilityTest.dex(www(false))), true).status == CompatibilityEvidence.Status.UNSUPPORTED, "no header map");
        LootNetworkingOfflineRule.Result again = LootNetworkingOfflineRule.apply(r.replacements, true);
        check(again.status == CompatibilityEvidence.Status.UNSUPPORTED && again.replacements.isEmpty(), "already changed: " + again.line());
        System.out.println("LootNetworkingOfflineRuleTest passed");
    }
}
