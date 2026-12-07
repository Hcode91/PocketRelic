package com.hcode91.pocketrelic;

import java.util.*;
import org.jf.dexlib2.AccessFlags;
import org.jf.dexlib2.Opcode;
import org.jf.dexlib2.builder.Label;
import org.jf.dexlib2.builder.MutableMethodImplementation;
import org.jf.dexlib2.builder.instruction.*;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.iface.instruction.Instruction;
import org.jf.dexlib2.iface.instruction.ReferenceInstruction;
import org.jf.dexlib2.iface.reference.MethodReference;
import org.jf.dexlib2.immutable.ImmutableClassDef;
import org.jf.dexlib2.immutable.ImmutableMethod;
import org.jf.dexlib2.immutable.ImmutableMethodParameter;
import org.jf.dexlib2.immutable.reference.ImmutableMethodReference;
import org.jf.dexlib2.writer.io.MemoryDataStore;
import org.jf.dexlib2.writer.pool.DexPool;

/**
 * ouya.unity-unknown-controller-to-unity: the OUYA Unity plugin's activity
 * (tv.ouya.sdk.OuyaUnityActivity) takes every controller key and stick event itself. It only
 * passes events of controllers the OUYA SDK knows (a player number) to the plugin's native
 * input; for any other controller it logs "Failed to find playerId for Controller=..." and drops
 * the event, so Unity's own Input never sees it. On a phone no controller is known to the OUYA
 * SDK, so games that read Unity's Input or InControl (Stolen Presents) see no controller at all,
 * not PocketRelic's virtual controller and not a real one.
 *
 * onKeyDown, onKeyUp and onGenericMotionEvent get a front: an event from a controller the OUYA
 * SDK knows goes to the original method as before; any other is handed to the UnityPlayer
 * (IOuyaActivity.GetUnityPlayer()), the same calls Unity's own activity makes. The event still
 * counts as handled, as before. The original methods are kept, renamed.
 */
public final class OuyaUnityForwardRule {
    public static final String ID = "ouya.unity-unknown-controller-to-unity";
    static final String ACTIVITY = "Ltv/ouya/sdk/OuyaUnityActivity;", HOLDER = "Ltv/ouya/sdk/IOuyaActivity;", PLAYER = "Lcom/unity3d/player/UnityPlayer;";
    static final String CONTROLLER = "Ltv/ouya/console/api/OuyaController;", KEY = "Landroid/view/KeyEvent;", MOTION = "Landroid/view/MotionEvent;";
    static final String PREFIX = "pocketrelicOuya_";

    public static final class Result {
        public CompatibilityEvidence.Status status = CompatibilityEvidence.Status.SKIPPED;
        public String reason = "no OUYA Unity activity";
        public final Map<String, byte[]> replacements = new LinkedHashMap<>();
        public String line() { return status + " " + ID + ": " + reason; }
    }

    private OuyaUnityForwardRule() {}

    static boolean hasMethod(Map<String, ClassDef> classes, String type, String name, List<String> params, String ret, boolean isStatic) {
        ClassDef c = classes.get(type);
        if (c == null) return false;
        for (Method m : c.getMethods())
            if (m.getName().equals(name) && m.getParameterTypes().equals(params) && m.getReturnType().equals(ret) && AccessFlags.STATIC.isSet(m.getAccessFlags()) == isStatic) return true;
        return false;
    }

    static boolean asksPlayer(Method m) {
        if (m.getImplementation() == null) return false;
        for (Instruction i : m.getImplementation().getInstructions())
            if (i instanceof ReferenceInstruction && ((ReferenceInstruction) i).getReference() instanceof MethodReference) {
                MethodReference r = (MethodReference) ((ReferenceInstruction) i).getReference();
                if (r.getDefiningClass().equals(CONTROLLER) && r.getName().equals("getPlayerNumByDeviceId")) return true;
            }
        return false;
    }

    public static Result apply(Map<String, byte[]> dex) {
        Result r = new Result();
        try {
            Map<String, ClassDef> classes = new HashMap<>();
            Map<String, DexBackedDexFile> files = new LinkedHashMap<>();
            String owner = null;
            for (Map.Entry<String, byte[]> e : dex.entrySet()) {
                DexBackedDexFile d = new DexBackedDexFile(null, e.getValue());
                files.put(e.getKey(), d);
                for (ClassDef c : d.getClasses()) { classes.put(c.getType(), c); if (c.getType().equals(ACTIVITY)) owner = e.getKey(); }
            }
            if (owner == null) return r;
            ClassDef activity = classes.get(ACTIVITY);
            for (Method m : activity.getMethods()) if (m.getName().startsWith(PREFIX)) { r.status = CompatibilityEvidence.Status.UNSUPPORTED; r.reason = "already changed"; return r; }
            if (!hasMethod(classes, HOLDER, "GetUnityPlayer", List.of(), PLAYER, true)
                || !hasMethod(classes, PLAYER, "onKeyDown", List.of("I", KEY), "Z", false) || !hasMethod(classes, PLAYER, "onKeyUp", List.of("I", KEY), "Z", false)
                || !hasMethod(classes, PLAYER, "onGenericMotionEvent", List.of(MOTION), "Z", false)) {
                r.status = CompatibilityEvidence.Status.UNSUPPORTED; r.reason = "UnityPlayer access not recognised; unchanged"; return r;
            }
            List<Method> methods = new ArrayList<>();
            int wrapped = 0;
            for (Method m : activity.getMethods()) {
                String kind = kind(m);
                if (kind != null && asksPlayer(m) && !AccessFlags.STATIC.isSet(m.getAccessFlags())) {
                    int flags = (m.getAccessFlags() & ~(AccessFlags.PUBLIC.getValue() | AccessFlags.PROTECTED.getValue())) | AccessFlags.PRIVATE.getValue() | AccessFlags.SYNTHETIC.getValue();
                    methods.add(new ImmutableMethod(ACTIVITY, PREFIX + m.getName(), m.getParameters(), m.getReturnType(), flags, m.getAnnotations(), m.getHiddenApiRestrictions(), m.getImplementation()));
                    methods.add(front(m, kind));
                    wrapped++;
                } else methods.add(m);
            }
            if (wrapped != 3) { r.status = CompatibilityEvidence.Status.UNSUPPORTED; r.reason = "key/motion handlers not recognised (" + wrapped + " of 3); unchanged"; return r; }
            ClassDef changed = new ImmutableClassDef(activity.getType(), activity.getAccessFlags(), activity.getSuperclass(), activity.getInterfaces(), activity.getSourceFile(), activity.getAnnotations(), activity.getFields(), methods);
            DexBackedDexFile d = files.get(owner);
            DexPool pool = new DexPool(d.getOpcodes());
            for (ClassDef c : d.getClasses()) pool.internClass(c.getType().equals(ACTIVITY) ? changed : c);
            MemoryDataStore out = new MemoryDataStore();
            pool.writeTo(out);
            r.replacements.put(owner, out.getData());
            r.status = CompatibilityEvidence.Status.VERIFIED;
            r.reason = "keys and sticks of controllers the OUYA SDK doesn't know (PocketRelic's virtual controller, real pads) now reach Unity instead of being dropped";
        } catch (Exception e) {
            r.replacements.clear();
            r.status = CompatibilityEvidence.Status.UNSUPPORTED;
            r.reason = "cannot inspect DEX (" + e.getMessage() + "); unchanged";
        }
        return r;
    }

    /** "down", "up", "motion" or null. */
    static String kind(Method m) {
        if (!m.getReturnType().equals("Z")) return null;
        if (m.getName().equals("onKeyDown") && m.getParameterTypes().equals(List.of("I", KEY))) return "down";
        if (m.getName().equals("onKeyUp") && m.getParameterTypes().equals(List.of("I", KEY))) return "up";
        if (m.getName().equals("onGenericMotionEvent") && m.getParameterTypes().equals(List.of(MOTION))) return "motion";
        return null;
    }

    /**
     * if (OuyaController.getPlayerNumByDeviceId(event.getDeviceId()) < 0 && (p = GetUnityPlayer()) != null)
     *     { p.onKeyDown(key, event); return true; }
     * return original(...);
     */
    static Method front(Method m, String kind) {
        boolean motion = kind.equals("motion");
        int params = motion ? 1 : 2, regs = 2 + 1 + params; // v0, v1, this, params
        int self = 2, a = 3, b = 4; // p0, p1, p2
        int event = motion ? a : b;
        String eventType = motion ? MOTION : KEY;
        MutableMethodImplementation code = new MutableMethodImplementation(regs);
        code.addInstruction(new BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, event, 0, 0, 0, 0, new ImmutableMethodReference(eventType, "getDeviceId", List.of(), "I")));
        code.addInstruction(new BuilderInstruction11x(Opcode.MOVE_RESULT, 0));
        code.addInstruction(new BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 0, 0, 0, 0, 0, new ImmutableMethodReference(CONTROLLER, "getPlayerNumByDeviceId", List.of("I"), "I")));
        code.addInstruction(new BuilderInstruction11x(Opcode.MOVE_RESULT, 0));
        code.addInstruction(new BuilderInstruction10x(Opcode.NOP)); // 4: if-gez v0 -> original
        code.addInstruction(new BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0, new ImmutableMethodReference(HOLDER, "GetUnityPlayer", List.of(), PLAYER)));
        code.addInstruction(new BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1));
        code.addInstruction(new BuilderInstruction10x(Opcode.NOP)); // 7: if-eqz v1 -> original
        String target = motion ? "onGenericMotionEvent" : kind.equals("down") ? "onKeyDown" : "onKeyUp";
        List<String> types = motion ? List.of(MOTION) : List.of("I", KEY);
        code.addInstruction(motion ? new BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, 1, a, 0, 0, 0, new ImmutableMethodReference(PLAYER, target, types, "Z"))
            : new BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 3, 1, a, b, 0, 0, new ImmutableMethodReference(PLAYER, target, types, "Z")));
        code.addInstruction(new BuilderInstruction11n(Opcode.CONST_4, 0, 1));
        code.addInstruction(new BuilderInstruction11x(Opcode.RETURN, 0));
        int original = 11;
        code.addInstruction(motion ? new BuilderInstruction35c(Opcode.INVOKE_DIRECT, 2, self, a, 0, 0, 0, new ImmutableMethodReference(ACTIVITY, PREFIX + m.getName(), types, "Z"))
            : new BuilderInstruction35c(Opcode.INVOKE_DIRECT, 3, self, a, b, 0, 0, new ImmutableMethodReference(ACTIVITY, PREFIX + m.getName(), types, "Z")));
        code.addInstruction(new BuilderInstruction11x(Opcode.MOVE_RESULT, 0));
        code.addInstruction(new BuilderInstruction11x(Opcode.RETURN, 0));
        Label orig = code.newLabelForIndex(original);
        code.replaceInstruction(4, new BuilderInstruction21t(Opcode.IF_GEZ, 0, orig));
        code.replaceInstruction(7, new BuilderInstruction21t(Opcode.IF_EQZ, 1, orig));
        List<ImmutableMethodParameter> ps = new ArrayList<>();
        for (MethodParameter p : m.getParameters()) ps.add(ImmutableMethodParameter.of(p));
        return new ImmutableMethod(ACTIVITY, m.getName(), ps, "Z", m.getAccessFlags(), Set.of(), Set.of(), code);
    }
}
