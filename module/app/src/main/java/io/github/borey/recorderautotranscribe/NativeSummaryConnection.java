package io.github.borey.recorderautotranscribe;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/** Keeps the native summary service callback connected for the current SDK generation. */
final class NativeSummaryConnection {
    private NativeSummaryConnection() { }

    static void connect(ClassLoader loader) throws Exception {
        Class<?> handler = Class.forName(
                "com.coloros.accessibilityassistant.aikit.sdk.SummaryKitSdkHandler", true, loader);
        Class<?> callbackType = Class.forName("xn.k", false, loader);
        callbackType.getMethod("invoke", Object.class);
        Object callback = Proxy.newProxyInstance(loader, new Class<?>[]{callbackType},
                new InvocationHandler() {
                    @Override public Object invoke(Object proxy, Method method, Object[] args) {
                        return dispatch(proxy, method, args);
                    }
                });
        Method execute = handler.getDeclaredMethod("executeWithService", String.class, callbackType);
        execute.setAccessible(true);
        execute.invoke(handler.getField("INSTANCE").get(null), "record", callback);
    }

    private static Object dispatch(Object proxy, Method method, Object[] args) {
        if (method.getDeclaringClass() == Object.class) {
            if ("equals".equals(method.getName())) {
                return args != null && args.length == 1 && proxy == args[0];
            }
            if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
            if ("toString".equals(method.getName())) return "RecorderAutoSummaryConnection";
        }
        if ("invoke".equals(method.getName())) return null;
        throw new UnsupportedOperationException(method.getName());
    }
}
