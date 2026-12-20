// SPDX-License-Identifier: Apache-2.0
package lab.kirincamera.smartae;
import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
public class Fix extends Activity {
  TextView status;
  void refresh() {
    status.setText((Receiver.prefs(this).getBoolean("enabled", false) ? "开机自动应用已开启"
                                                                      : "开机自动应用已关闭")
        + "\n\n上次执行\n" + Receiver.prefs(this).getString("last", "尚未运行"));
  }
  public void onCreate(Bundle b) {
    super.onCreate(b);
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(1);
    l.setPadding(56, 70, 56, 36);
    l.setBackgroundColor(0xff10201f);
    TextView t = new TextView(this);
    t.setText("Kirin  /  SmartAE\n");
    t.setTextSize(25);
    t.setTextColor(0xffadf7cf);
    l.addView(t);
    TextView desc = new TextView(this);
    desc.setText("CLT-AL00 · Root required. Close cameras first. Disable and reboot to undo.\n华为 "
                 + "P20 Pro · CLT-AL00\n仅用 Root 临时关闭 SmartAE "
                 + "并重启相机服务。请先退出相机。关闭自动应用后重启手机即可复原。\n");
    desc.setTextSize(16);
    l.addView(desc);
    Button on = new Button(this);
    on.setText("Apply + enable at boot / 应用并启用自启");
    l.addView(on);
    Button off = new Button(this);
    off.setText("Disable at boot / 关闭自启");
    l.addView(off);
    status = new TextView(this);
    status.setTextSize(16);
    status.setTextColor(0xffadf7cf);
    l.addView(status);
    on.setOnClickListener(v -> {
      on.setEnabled(false);
      off.setEnabled(false);
      status.setText("正在检查 Root 和相机配置…");
      new Thread(() -> {
        Receiver.apply(this, "手动");
        runOnUiThread(() -> {
          refresh();
          on.setEnabled(true);
          off.setEnabled(true);
        });
      }).start();
    });
    off.setOnClickListener(v -> {
      Receiver.prefs(this).edit().putBoolean("enabled", false).commit();
      refresh();
    });
    setContentView(l);
    refresh();
  }
}
