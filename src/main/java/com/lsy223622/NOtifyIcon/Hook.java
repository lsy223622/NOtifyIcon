package com.lsy223622.NOtifyIcon;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

public final class Hook extends XposedModule {
  private static final String ROOT = "com.android.systemui.statusbar.notification.";
  private final Map<Object, Rule> metadata = Collections.synchronizedMap(new WeakHashMap<>());
  private volatile NotificationListenerService source;
  private volatile Set<String> hidden = Collections.emptySet();
  private final AtomicLong revision = new AtomicLong();
  private Object invalidation;
  private Method setValue;
  private SharedPreferences preferences;
  private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p, k) -> reload();
  private boolean primary;

  @Override
  public void onModuleLoaded(ModuleLoadedParam p) {
    primary =
        "com.android.systemui".equals(p.getProcessName()) && android.os.Process.myUid() == 1000;
  }

  private static Field field(Class<?> c, String name) throws Exception {
    Field f = c.getDeclaredField(name);
    f.setAccessible(true);
    return f;
  }

  private void reload() {
    try {
      hidden = new HashSet<>(preferences.getStringSet("items", Collections.emptySet()));
      // The second flow holds an optional AOD key. A normal status bar never
      // supplies one. A revision without '|' cannot match a notification key.
      setValue.invoke(invalidation, "NOtifyIcon:" + revision.incrementAndGet());
      log(Log.INFO, "NOtifyIcon", "rules=" + hidden.size());
    } catch (Exception e) {
      log(Log.ERROR, "NOtifyIcon", "refresh", e);
    }
  }

  private final BroadcastReceiver query =
      new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
          if (!isOrderedBroadcast()) return;
          NotificationListenerService service = source;
          if (service == null) return;
          try {
            StatusBarNotification[] list = service.getActiveNotifications((String[]) null);
            if (list == null) return;
            var ranking = service.getCurrentRanking();
            Bundle result = new Bundle();
            Bundle icons = new Bundle();
            String[] known = intent.getStringArrayExtra("cached");
            Set<String> cached = known == null ? Collections.emptySet() : new HashSet<>(Arrays.asList(known));
            for (StatusBarNotification s : list) {
              Rule r = ruleFor(s);
              if (r == null) continue;
              if (result.size() >= 200) break;
              String name = r.pkg;
              try {
                var pm = context.getPackageManager();
                var info = pm.getApplicationInfo(r.pkg, 0);
                name = pm.getApplicationLabel(info).toString();
                // Limit bitmap IPC to six 96px thumbnails per refresh.
                if (icons.size() < 6 && !cached.contains(r.pkg) && !icons.containsKey(r.pkg)) {
                  try {
                    Drawable icon = info.loadIcon(pm);
                    Bitmap image = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
                    icon.setBounds(0, 0, 96, 96);
                    icon.draw(new Canvas(image));
                    icons.putParcelable(r.pkg, image);
                  } catch (RuntimeException ignored) {
                    // A missing drawable must not drop the notification row.
                  }
                }
              } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
              }
              var rank = new NotificationListenerService.Ranking();
              String label = r.channel;
              if (ranking != null
                  && ranking.getRanking(s.getKey(), rank)
                  && rank.getChannel() != null) label = String.valueOf(rank.getChannel().getName());
              result.putStringArray(r.encode(), new String[] {trim(name), trim(label)});
            }
            Bundle response = new Bundle();
            response.putBundle("rows", result);
            response.putBundle("icons", icons);
            setResult(Activity.RESULT_OK, null, response);
          } catch (RuntimeException e) {
            log(Log.WARN, "NOtifyIcon", "list", e);
          }
        }
      };

  private static String trim(String value) {
    return value.substring(0, Math.min(128, value.length()));
  }

  private static Rule ruleFor(StatusBarNotification s) {
    if (s == null || !android.os.Process.myUserHandle().equals(s.getUser())) return null;
    Notification n = s.getNotification();
    if (!Rule.eligible(n.flags) || n.getChannelId() == null) return null;
    return new Rule(s.getPackageName(), n.getChannelId(), Integer.toString(s.getId()));
  }

  @Override
  public void onPackageReady(PackageReadyParam p) {
    if (!primary || !"com.android.systemui".equals(p.getPackageName())) return;
    try {
      ClassLoader cl = p.getClassLoader();
      Class<?> entry = cl.loadClass(ROOT + "collection.NotificationEntry");
      Method build =
          cl.loadClass(ROOT + "domain.interactor.ActiveNotificationsStoreBuilder")
              .getDeclaredMethod("toModel", entry);
      Field sbn = field(entry, "mSbn");
      String icons = ROOT + "icon.domain.interactor.";
      Class<?> interactor = cl.loadClass(icons + "NotificationIconsInteractor");
      Method factory =
          interactor.getDeclaredMethod(
              "filteredNotifSet$default", interactor, boolean.class, boolean.class, int.class);
      Field inputs = field(factory.getReturnType(), "$flows$inlined");
      Class<?> flow = cl.loadClass(icons + "NotificationIconsInteractor$filteredNotifSet$1");
      Method emit = flow.getDeclaredMethod("invokeSuspend", Object.class);
      Field ambient = field(flow, "$showAmbient"),
          dismissed = field(flow, "$showDismissed"),
          replied = field(flow, "$showRepliedMessages"),
          pulsing = field(flow, "$showPulsing");
      Field store = field(flow, "L$0"), individuals = field(store.getType(), "individuals");
      Field key = field(cl.loadClass(icons + "ActiveNotificationIconModel"), "notifKey");
      Method create =
          cl.loadClass("com.android.systemui.application.impl.SystemUIApplicationImpl")
              .getDeclaredMethod("onCreate");
      Method mutable =
          cl.loadClass("kotlinx.coroutines.flow.StateFlowKt")
              .getDeclaredMethod("MutableStateFlow", Object.class);
      mutable.setAccessible(true);
      invalidation = mutable.invoke(null, "NOtifyIcon:0");
      setValue = invalidation.getClass().getDeclaredMethod("setValue", Object.class);
      setValue.setAccessible(true);
      preferences = getRemotePreferences("rules");
      preferences.registerOnSharedPreferenceChangeListener(listener);
      reload();
      Method connected =
          cl.loadClass(ROOT + "MiuiNotificationListener").getDeclaredMethod("onListenerConnected");
      hook(connected)
          .intercept(
              chain -> {
                Object result = chain.proceed();
                source = (NotificationListenerService) chain.getThisObject();
                return result;
              });
      hook(create)
          .intercept(
              chain -> {
                Object result = chain.proceed();
                Application app = (Application) chain.getThisObject();
                HandlerThread thread = new HandlerThread("NOtifyIcon-query");
                thread.start();
                app.registerReceiver(
                    query,
                    new IntentFilter(Rule.ACTION),
                    Rule.PERMISSION,
                    new Handler(thread.getLooper()),
                    Context.RECEIVER_EXPORTED);
                return result;
              });
      hook(build)
          .intercept(
              chain -> {
                Object result = chain.proceed();
                StatusBarNotification s = (StatusBarNotification) sbn.get(chain.getArg(0));
                if (result != null) {
                  Rule r = ruleFor(s);
                  if (r != null) metadata.put(result, r);
                  else metadata.remove(result);
                }
                return result;
              });
      hook(factory)
          .intercept(
              chain -> {
                Object result = chain.proceed();
                // HyperOS 4 uses mask 48 for status bar, 2 for AOD, 63 for shelf.
                if (Integer.valueOf(48).equals(chain.getArg(3))) {
                  Object[] sources = (Object[]) inputs.get(result);
                  if (sources.length == 3) sources[1] = invalidation;
                }
                return result;
              });
      hook(emit)
          .intercept(
              chain -> {
                Object result = chain.proceed(), f = chain.getThisObject();
                if (!(result instanceof Set)
                    || !Rule.statusBar(
                        ambient.getBoolean(f),
                        dismissed.getBoolean(f),
                        replied.getBoolean(f),
                        pulsing.getBoolean(f))) return result;
                Map<?, ?> all = (Map<?, ?>) individuals.get(store.get(f));
                Set<String> rules = hidden;
                Set<?> original = (Set<?>) result;
                Set<Object> copy = null;
                for (Object icon : original) {
                  Rule r = metadata.get(all.get(key.get(icon)));
                  if (r != null && rules.contains(r.encode())) {
                    if (copy == null) copy = new LinkedHashSet<>(original);
                    copy.remove(icon);
                  }
                }
                return copy == null ? result : copy;
              });
      log(Log.INFO, "NOtifyIcon", "ready");
    } catch (Throwable e) {
      log(Log.ERROR, "NOtifyIcon", "setup", e);
    }
  }
}
