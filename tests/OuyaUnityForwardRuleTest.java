package com.hcode91.pocketrelic;

import java.util.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.iface.instruction.*;
import org.jf.dexlib2.iface.reference.*;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.immutable.instruction.*;
import org.jf.dexlib2.immutable.reference.ImmutableMethodReference;

/** Host tests for OuyaUnityForwardRule against the OUYA Unity plugin's activity shape. */
public final class OuyaUnityForwardRuleTest {
    static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
    static final String A = OuyaUnityForwardRule.ACTIVITY, KEY = OuyaUnityForwardRule.KEY, MOTION = OuyaUnityForwardRule.MOTION;

    static ImmutableMethodParameter p(String t) { return new ImmutableMethodParameter(t, Set.of(), null); }

    /** Like the plugin: ask the player number, then return true. */
    static Method handler(String name, List<String> types, int eventReg, int regs) {
        List<ImmutableMethodParameter> ps = new ArrayList<>();
        for (String t : types) ps.add(p(t));
        String ev = types.get(types.size() - 1);
        return new ImmutableMethod(A, name, ps, "Z", AccessFlags.PUBLIC.getValue(), Set.of(), Set.of(), new ImmutableMethodImplementation(regs, List.of(
            new ImmutableInstruction35c(Opcode.INVOKE_VIRTUAL, 1, eventReg, 0, 0, 0, 0, new ImmutableMethodReference(ev, "getDeviceId", List.of(), "I")),
            new ImmutableInstruction11x(Opcode.MOVE_RESULT, 0),
            new ImmutableInstruction35c(Opcode.INVOKE_STATIC, 1, 0, 0, 0, 0, 0, new ImmutableMethodReference(OuyaUnityForwardRule.CONTROLLER, "getPlayerNumByDeviceId", List.of("I"), "I")),
            new ImmutableInstruction11n(Opcode.CONST_4, 0, 1),
            new ImmutableInstruction11x(Opcode.RETURN, 0)), List.of(), List.of()));
    }

    static Method stub(String cls, String name, List<String> types, String ret, int flags) {
        List<ImmutableMethodParameter> ps = new ArrayList<>();
        for (String t : types) ps.add(p(t));
        return new ImmutableMethod(cls, name, ps, ret, flags | AccessFlags.NATIVE.getValue(), Set.of(), Set.of(), null);
    }

    static byte[] game(boolean withPlayerAccess) throws Exception {
        ClassDef activity = new ImmutableClassDef(A, AccessFlags.PUBLIC.getValue(), "Ltv/ouya/console/api/OuyaActivity;", List.of(), null, Set.of(), List.of(), List.of(
            handler("onKeyDown", List.of("I", KEY), 2, 3), handler("onKeyUp", List.of("I", KEY), 2, 3), handler("onGenericMotionEvent", List.of(MOTION), 1, 2)));
        ClassDef player = new ImmutableClassDef(OuyaUnityForwardRule.PLAYER, AccessFlags.PUBLIC.getValue(), "Landroid/widget/FrameLayout;", List.of(), null, Set.of(), List.of(), List.of(
            stub(OuyaUnityForwardRule.PLAYER, "onKeyDown", List.of("I", KEY), "Z", AccessFlags.PUBLIC.getValue()),
            stub(OuyaUnityForwardRule.PLAYER, "onKeyUp", List.of("I", KEY), "Z", AccessFlags.PUBLIC.getValue()),
            stub(OuyaUnityForwardRule.PLAYER, "onGenericMotionEvent", List.of(MOTION), "Z", AccessFlags.PUBLIC.getValue())));
        List<Method> holderMethods = withPlayerAccess ? List.of(stub(OuyaUnityForwardRule.HOLDER, "GetUnityPlayer", List.of(), OuyaUnityForwardRule.PLAYER, AccessFlags.PUBLIC.getValue() | AccessFlags.STATIC.getValue())) : List.of();
        ClassDef holder = new ImmutableClassDef(OuyaUnityForwardRule.HOLDER, AccessFlags.PUBLIC.getValue(), "Ljava/lang/Object;", List.of(), null, Set.of(), List.of(), holderMethods);
        return GeneralCompatibilityTest.dex(activity, player, holder);
    }

    public static void main(String[] args) throws Exception {
        check(OuyaUnityForwardRule.apply(Map.of("classes.dex", GeneralCompatibilityTest.dex(new ImmutableClassDef("La;", 1, "Ljava/lang/Object;", List.of(), null, Set.of(), List.of(), List.of())))).status
            == CompatibilityEvidence.Status.SKIPPED, "other games untouched");
        OuyaUnityForwardRule.Result r = OuyaUnityForwardRule.apply(Map.of("classes.dex", game(true)));
        check(r.status == CompatibilityEvidence.Status.VERIFIED, r.line());
        ClassDef c = null;
        for (ClassDef k : new DexBackedDexFile(Opcodes.forApi(23), r.replacements.get("classes.dex")).getClasses()) if (k.getType().equals(A)) c = k;
        int fronts = 0, originals = 0;
        for (Method m : c.getMethods()) {
            if (m.getName().startsWith(OuyaUnityForwardRule.PREFIX)) { originals++; check(AccessFlags.PRIVATE.isSet(m.getAccessFlags()), "original private"); continue; }
            fronts++;
            check(AccessFlags.PUBLIC.isSet(m.getAccessFlags()), m.getName() + " still public");
            List<String> calls = new ArrayList<>();
            for (Instruction i : m.getImplementation().getInstructions())
                if (i instanceof ReferenceInstruction && ((ReferenceInstruction) i).getReference() instanceof MethodReference) {
                    MethodReference mr = (MethodReference) ((ReferenceInstruction) i).getReference();
                    calls.add(mr.getDefiningClass() + "->" + mr.getName());
                }
            check(calls.contains(OuyaUnityForwardRule.PLAYER + "->" + m.getName()) && calls.contains(A + "->" + OuyaUnityForwardRule.PREFIX + m.getName())
                && calls.contains(OuyaUnityForwardRule.HOLDER + "->GetUnityPlayer"), m.getName() + " calls: " + calls);
        }
        check(fronts == 3 && originals == 3, "three fronts, three originals");
        check(OuyaUnityForwardRule.apply(r.replacements).status == CompatibilityEvidence.Status.UNSUPPORTED, "second run refused");
        check(OuyaUnityForwardRule.apply(Map.of("classes.dex", game(false))).status == CompatibilityEvidence.Status.UNSUPPORTED, "no UnityPlayer access");
        System.out.println("OuyaUnityForwardRuleTest OK");
    }
}
