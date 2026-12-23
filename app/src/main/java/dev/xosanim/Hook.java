package dev.xosanim;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import android.animation.ValueAnimator;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "XOSAnim: ";

    // class name followed by method names, checked against the 16.3.0.130 launcher dex
    private static final String[][] TARGETS = {
        {"com.android.launcher3.TrQuickstepTransitionManager", "composeOtherAnimator", "createContentAnimator", "createTrWallpaperOpenAnimations", "createWallpaperOpenRunner"},
        {"com.android.launcher3.QuickstepTransitionManager", "composeIconLaunchAnimator", "composeWidgetLaunchAnimator", "composeRecentsLaunchAnimator"},
        {"com.android.launcher3.config.WindowAnimParam", "getSpringConfig"},
        {"com.android.launcher3.animation.TrWindowAnimRunner", "initShowLauncher", "showLauncher", "setIconTransition"},
        {"com.android.quickstep.BaseLauncherSwipeUpHandler", "applyWindowAnimConfig", "createTrWindowAnimationToHome", "createTrWindowAnimationsToHome"}
    };

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.transsion.launcher3".equals(lpparam.packageName)) return;
        springHook(lpparam.classLoader);
        blurHook(lpparam.classLoader);
        for (String[] target : TARGETS) {
            try {
                Class<?> cls = XposedHelpers.findClass(target[0], lpparam.classLoader);
                for (int i = 1; i < target.length; i++) hook(cls, target[i]);
            } catch (Throwable t) {
                XposedBridge.log(TAG + "class failed " + target[0] + " " + t);
            }
        }
    }

    private final XSharedPreferences cfg = new XSharedPreferences("dev.xosanim", "cfg");
    private WeakReference<Object> launcher = new WeakReference<>(null);
    private ValueAnimator blurAnim;
    private float radius;

    private void blurHook(ClassLoader loader) {
        try {
            Class<?> main = XposedHelpers.findClass("com.android.launcher3.Launcher", loader);
            XC_MethodHook track = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    launcher = new WeakReference<>(param.thisObject);
                    // never leave the home screen stuck blurred
                    if (radius > 0) blur(0);
                }
            };
            XposedBridge.hookAllMethods(main, "onResume", track);
            XposedBridge.hookAllMethods(main, "onStop", track);

            Class<?> open = XposedHelpers.findClass("com.android.launcher3.QuickstepTransitionManager", loader);
            XposedBridge.hookAllMethods(open, "composeIconLaunchAnimator", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    blur(strength());
                }
            });

            Class<?> spring = XposedHelpers.findClass("com.android.launcher3.animation.TrRectFSpringAnim", loader);
            XposedBridge.hookAllConstructors(spring, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.args.length < 2 || !(param.args[0] instanceof RectF)
                            || !(param.args[1] instanceof RectF)) return;
                    RectF from = (RectF) param.args[0];
                    RectF to = (RectF) param.args[1];
                    // window shrinking means we are going back to the home screen
                    if (to.width() < from.width() && strength() > 0) {
                        radius = strength();
                        blur(0);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "blur hook failed " + t);
        }
    }

    private float strength() {
        cfg.reload();
        return cfg.getBoolean("on", false) ? cfg.getInt("blur", 0) : 0;
    }

    private void blur(float target) {
        final Object home = launcher.get();
        if (home == null) return;
        new Handler(Looper.getMainLooper()).post(() -> {
            if (blurAnim != null) blurAnim.cancel();
            blurAnim = ValueAnimator.ofFloat(radius, target);
            blurAnim.setDuration(350);
            blurAnim.addUpdateListener(a -> {
                radius = (float) a.getAnimatedValue();
                apply(home, "getWorkspace");
                apply(home, "getHotseat");
            });
            blurAnim.start();
            // safety net if the launch is cancelled
            if (target > 0) new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (radius > 0) blur(0);
            }, 1500);
        });
    }

    private void apply(Object home, String getter) {
        try {
            View view = (View) XposedHelpers.callMethod(home, getter);
            view.setRenderEffect(radius < 1 ? null
                    : RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP));
        } catch (Throwable t) {
            XposedBridge.log(TAG + "blur failed " + t);
        }
    }

    private void springHook(ClassLoader loader) {
        try {
            Class<?> cls = XposedHelpers.findClass("com.android.launcher3.animation.TrRectFSpringAnim", loader);
            final XSharedPreferences prefs = new XSharedPreferences("dev.xosanim", "cfg");
            XposedBridge.hookAllMethods(cls, "start", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        prefs.reload();
                        if (!prefs.getBoolean("on", false)) return;
                        if (XposedHelpers.getAdditionalInstanceField(param.thisObject, "xa") != null) return;
                        XposedHelpers.setAdditionalInstanceField(param.thisObject, "xa", true);
                        float speed = prefs.getInt("speed", 100) / 100f;
                        float damping = prefs.getInt("damping", 100) / 100f;
                        int changed = 0;
                        for (Field f : param.thisObject.getClass().getDeclaredFields()) {
                            if (f.getType() != float.class) continue;
                            boolean stiff = f.getName().endsWith("Stiffness");
                            if (!stiff && !f.getName().endsWith("DampingRatio")) continue;
                            f.setAccessible(true);
                            float v = f.getFloat(param.thisObject);
                            if (v <= 0) continue;
                            // spring duration follows 1/sqrt(stiffness), so speed is squared
                            float out = stiff ? v * speed * speed : Math.max(0.2f, Math.min(1f, v * damping));
                            f.setFloat(param.thisObject, out);
                            changed++;
                        }
                        XposedBridge.log(TAG + "spring changed fields=" + changed);
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "spring failed " + t);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "spring hook failed " + t);
        }
    }

    private void hook(Class<?> cls, String method) {
        final String name = cls.getSimpleName() + "." + method;
        try {
            int count = XposedBridge.hookAllMethods(cls, method, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    XposedBridge.log(TAG + name + " args=" + param.args.length);
                }
            }).size();
            XposedBridge.log(TAG + "hooked " + name + " x" + count);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "hook failed " + name + " " + t);
        }
    }
}
