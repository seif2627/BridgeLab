package cxwb.bridgelab.client.ui;

import org.apache.logging.log4j.Logger;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Prepares OneConfig's renderer classloader before BridgeLab UI is displayed.
 */
final class BridgeLabUiBootstrap {

    private static boolean prepared;

    private BridgeLabUiBootstrap() {
    }

    static boolean prepareRenderer(Logger logger) {
        if (prepared) {
            return true;
        }
        try {
            Class<?> lwjglManagerClass = Class.forName("cc.polyfrost.oneconfig.renderer.LwjglManager");
            Object lwjglManager = lwjglManagerClass.getField("INSTANCE").get(null);
            if (lwjglManager == null) {
                return true;
            }

            ClassLoader loader = lwjglManager instanceof ClassLoader
                ? (ClassLoader) lwjglManager
                : lwjglManager.getClass().getClassLoader();
            if (loader == null) {
                return true;
            }

            Method definePackage = ClassLoader.class.getDeclaredMethod("definePackage",
                String.class, String.class, String.class, String.class,
                String.class, String.class, String.class, java.net.URL.class);
            definePackage.setAccessible(true);

            definePackageIfMissing(loader, definePackage, "org.lwjgl");
            definePackageIfMissing(loader, definePackage, "org.lwjgl.system");
            definePackageIfMissing(loader, definePackage, "org.lwjgl.nanovg");
            definePackageIfMissing(loader, definePackage, "org.lwjgl.actually3");
            definePackageIfMissing(loader, definePackage, "org.lwjgl.stb");
            definePackageIfMissing(loader, definePackage, "org.lwjgl.util.tinyfd");

            Class.forName("org.lwjgl.Version", true, loader);
            lwjglManagerClass.getMethod("getNanoVGHelper").invoke(lwjglManager);
            lwjglManagerClass.getMethod("getScissorHelper").invoke(lwjglManager);
            prepared = true;
            return true;
        } catch (Throwable throwable) {
            if (logger != null) {
                logger.error("[BRIDGELAB_UI] Renderer bootstrap failed", throwable);
            }
            return false;
        }
    }

    private static void definePackageIfMissing(ClassLoader loader, Method definePackage, String packageName)
        throws IllegalAccessException, InvocationTargetException {
        try {
            definePackage.invoke(loader, packageName, null, null, null, null, null, null, null);
        } catch (InvocationTargetException ex) {
            Throwable cause = ex.getCause();
            if (!(cause instanceof IllegalArgumentException)) {
                throw ex;
            }
        }
    }
}
