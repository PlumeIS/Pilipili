package cn.plumc.fkbilibili.core;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class Reflect {
    private Reflect() {}
    public static Object field(Object object, String name) throws ReflectiveOperationException {
        return fieldOf(object.getClass(), name).get(object);
    }
    public static void set(Object object, String name, Object value) throws ReflectiveOperationException {
        fieldOf(object.getClass(), name).set(object, value);
    }
    public static Field fieldOf(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; }
            catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }
    public static Object call(Object object, String name) throws ReflectiveOperationException {
        Method method = object.getClass().getMethod(name);
        method.setAccessible(true);
        return method.invoke(object);
    }
}
