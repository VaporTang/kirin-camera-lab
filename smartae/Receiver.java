// SPDX-License-Identifier: Apache-2.0
package lab.kirincamera.smartae;
import android.content.*;
import java.io.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
public class Receiver extends BroadcastReceiver {
  static final AtomicBoolean running = new AtomicBoolean();
  static SharedPreferences prefs(Context c) {
    return c.createDeviceProtectedStorageContext().getSharedPreferences("state", 0);
  }
  public void onReceive(Context c, Intent intent) {
    String a = intent.getAction();
    if (!(Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(a)))
      return;
    if (!prefs(c).getBoolean("enabled", false))
      return;
    PendingResult pending = goAsync();
    new Thread(() -> {
      try {
        apply(c, a);
      } finally {
        pending.finish();
      }
    }).start();
  }
  static String apply(Context c, String reason) {
    if (!running.compareAndSet(false, true))
      return "正在应用";
    String result;
    Process p = null;
    try {
      p = new ProcessBuilder("/system/xbin/su", "-c", "sh").redirectErrorStream(true).start();
      try (InputStream in = c.getAssets().open("apply.sh");
           OutputStream out = p.getOutputStream()) {
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
      }
      if (!p.waitFor(22, TimeUnit.SECONDS))
        throw new IOException("等待 Root 或相机超时");
      BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
      StringBuilder s = new StringBuilder();
      String line;
      while ((line = r.readLine()) != null) s.append(line).append("\n");
      boolean ok = p.exitValue() == 0 && s.toString().contains("disabled");
      result = (ok ? "已应用" : "未完成") + "\n" + s;
      if (ok && reason.equals("手动"))
        prefs(c).edit().putBoolean("enabled", true).commit();
    } catch (Exception e) {
      result = "未完成 " + e.getClass().getSimpleName();
    } finally {
      if (p != null)
        p.destroy();
      running.set(false);
    }
    String info = reason.replace("android.intent.action.", "") + "\n" + result;

    prefs(c).edit().putString("last", info).commit();
    return info;
  }
}
