package de.esolutions.hmi.widgets.audi.base;
import java.lang.reflect.*;
import java.util.*;
/** Puts the drawing classes of the themes in the place of the MMI's own ones while the MMI runs: small changes to one object, never to a field nobody knows. Kept free of any widget class. */
public final class OwnHook {
    private OwnHook() { }
    /** the field of that name in the object's class or one above it */
    public static Field field(Class c, String name) throws NoSuchFieldException {
        for (; c != null; c = c.getSuperclass()) try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; } catch (NoSuchFieldException e) { }
        throw new NoSuchFieldException(name);
    }
    public static Object get(Object o, String name) throws Exception { return field(o.getClass(), name).get(o); }
    public static Object call(Object o, Class c, String name) throws Exception { Method m = c.getDeclaredMethod(name, new Class[0]); m.setAccessible(true); return m.invoke(o, new Object[0]); }
    /** all that the old object holds, also what the page set in it, goes to the new one, whose class extends the old one's */
    public static void copy(Object from, Object to) throws Exception {
        for (Class c = from.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            Field[] all = c.getDeclaredFields();
            for (int i = 0; i < all.length; i++) {
                Field f = all[i]; if (Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true); Object a = f.get(from), b = f.get(to);
                if (a == b || a != null && a.equals(b)) continue;
                if (!Modifier.isFinal(f.getModifiers())) { f.set(to, a); continue; }
                if (a instanceof Map && b instanceof Map) { ((Map) b).clear(); ((Map) b).putAll((Map) a); }
                else if (a instanceof Collection && b instanceof Collection) { ((Collection) b).clear(); ((Collection) b).addAll((Collection) a); }
                else if (a != null && b != null && a.getClass().isArray() && a.getClass() == b.getClass() && Array.getLength(a) == Array.getLength(b)) System.arraycopy(a, 0, b, 0, Array.getLength(a));
                // other fixed helpers (a cache of its own) are made anew by the constructor
            }
        }
    }
}
