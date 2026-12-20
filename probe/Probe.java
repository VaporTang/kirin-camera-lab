// SPDX-License-Identifier: Apache-2.0
package lab.kirincamera.probe;
import static android.hardware.camera2.CameraCharacteristics.*;

import android.app.Activity;
import android.graphics.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.*;
import android.media.*;
import android.os.*;
import android.util.*;
import android.view.*;
import android.widget.*;
import java.nio.ByteBuffer;
import java.util.*;

public class Probe extends Activity {
  CameraManager cm;
  Handler h = new Handler(Looper.getMainLooper());
  TextView log;
  ScrollView scroll;
  Trial active;
  boolean cooling;
  int dp(int x) {
    return Math.round(x * getResources().getDisplayMetrics().density);
  }
  void note(String s) {
    log.append(s + "\n");
    scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
  }
  TextView label(String s, int size, int color) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(color);
    t.setPadding(0, dp(5), 0, dp(5));
    return t;
  }
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    cm = getSystemService(CameraManager.class);
    LinearLayout page = new LinearLayout(this);
    page.setOrientation(1);
    page.setPadding(dp(16), dp(12), dp(16), dp(10));
    page.setBackgroundColor(0xff10201f);
    page.addView(label("Kirin  /  Camera2", 24, 0xffadf7cf));
    page.addView(label("P20 Pro · 10 s · No photos saved / 不存图", 14, 0xffd5e4df));
    String[] options = {"Default / 默认", "multiCameraMask = 6", "multiCameraManualMask = 6",
        "colorMode = 1", "colorMode = 2"};
    String[] names = {"后置 YUV", "前置 YUV", "后置 10M", "后置 40M", "前置 24M", "主摄 2",
        "黑白候选 3", "长焦 4", "RAW 3", "停止", "直连 2", "直连 3", "直连 4", "直连 RAW 3"};
    if (!Locale.getDefault().getLanguage().equals("zh"))
      names = new String[] {"Rear YUV", "Front YUV", "Rear 10M", "Rear 40M", "Front 24M", "Main 2",
          "Mono 3", "Tele 4", "RAW 3", "Stop", "Direct 2", "Direct 3", "Direct 4", "Direct RAW 3"};
    ScrollView actions = new ScrollView(this);
    LinearLayout controls = new LinearLayout(this);
    controls.setOrientation(LinearLayout.VERTICAL);
    actions.addView(controls);
    page.addView(actions, new LinearLayout.LayoutParams(-1, 0, 2));
    for (int i = 0; i < names.length; i += 2) {
      LinearLayout row = new LinearLayout(this);
      for (int j = i; j < i + 2; j++) {
        final int k = j;
        Button b = new Button(this);
        b.setText(names[j]);
        b.setAllCaps(false);
        if (k == 2)
          b.setOnLongClickListener(v -> {
            if (active != null || cooling)
              return true;
            if (checkSelfPermission("android.permission.CAMERA") != 0) {
              requestPermissions(new String[] {"android.permission.CAMERA"}, 1);
              return true;
            }
            new android.app.AlertDialog.Builder(this)
                .setTitle("10 MP · Vendor Tag")
                .setItems(options,
                    (dialog, which) -> {
                      if (active != null || cooling || isFinishing() || isDestroyed())
                        return;
                      active = new Trial(2);
                      active.option = which;
                      note("Request only / 仅请求: " + options[which]);
                      active.start();
                    })
                .show();
            return true;
          });
        b.setOnClickListener(v -> {
          if (k == 9) {
            if (active != null)
              active.end("停止");
            return;
          }
          if (active != null)
            return;
          if (cooling) {
            note("等待相机服务恢复后再测");
            return;
          }
          if (checkSelfPermission("android.permission.CAMERA") != 0) {
            requestPermissions(new String[] {"android.permission.CAMERA"}, 1);
            return;
          }
          active = new Trial(k);
          active.start();
        });
        row.addView(b, new LinearLayout.LayoutParams(0, dp(43), 1));
      }
      controls.addView(row);
    }
    scroll = new ScrollView(this);
    log = label("", 13, 0xffb7ebd7);
    log.setTextIsSelectable(true);
    scroll.addView(log);
    page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    setContentView(page);
    try {
      note("Hold Rear 10M for tags / 长按后置 10M 测试标签");
      note("IDs " + Arrays.toString(cm.getCameraIdList()));
      for (String id : cm.getCameraIdList()) {
        try {
          CameraCharacteristics c = cm.getCameraCharacteristics(id);
          note(id + "  " + c.get(SENSOR_INFO_PIXEL_ARRAY_SIZE) + "  "
              + Arrays.toString(c.get(LENS_INFO_AVAILABLE_FOCAL_LENGTHS)) + " mm  "
              + c.getPhysicalCameraIds());
          for (CaptureRequest.Key<?> key : c.getAvailableCaptureRequestKeys()) {
            if (key.getName().startsWith("com.huawei."))
              note("request • " + key.getName());
          }
          note(id + " caps=" + Arrays.toString(c.get(REQUEST_AVAILABLE_CAPABILITIES))
              + " AF=" + Arrays.toString(c.get(CONTROL_AF_AVAILABLE_MODES))
              + " AE=" + Arrays.toString(c.get(CONTROL_AE_AVAILABLE_MODES)) + " keysManual="
              + c.getAvailableCaptureRequestKeys().contains(CaptureRequest.SENSOR_EXPOSURE_TIME));
        } catch (Exception e) {
          note(id + " " + e.getClass().getSimpleName());
        }
      }
    } catch (Exception e) {
      note(e.getClass().getSimpleName());
    }
  }
  protected void onPause() {
    if (active != null)
      active.end("离开前台");
    super.onPause();
  }
  String[] cameraIds() {
    try {
      return cm.getCameraIdList();
    } catch (Exception e) {
      return new String[0];
    }
  }
  class Trial {
    int k, count, option;
    String id, physical;
    ImageReader reader;
    CameraDevice device;
    boolean got, result;
    int format;
    Runnable timeout = () -> end("超时");
    Trial(int n) {
      k = n;
      id = k == 1 || k == 4 ? "1" : "0";
      if (k >= 10) {
        id = new String[] {"2", "3", "4", "3"}[k - 10];
        return;
      }
      physical = k >= 5 ? new String[] {"2", "3", "4", "3"}[k - 5] : null;
    }
    void end(String msg) {
      if (active != this)
        return;
      active = null;
      h.removeCallbacks(timeout);
      note("#" + k + " " + msg);
      if (device != null)
        device.close();
      if (reader != null)
        reader.close();
      getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      cooling = true;
      h.postDelayed(() -> {
        try {
          if (!Arrays.asList(cm.getCameraIdList()).contains(id))
            note("警告 · 相机已离线，单帧结果不代表稳定可用");
          else
            note("2 秒后 ID 仍可见");
        } catch (Exception e) {
          note("相机服务异常 " + e.getClass().getSimpleName());
        }
      }, 2000);
      h.postDelayed(() -> {
        cooling = false;
        note("Ready / 可以重新测试");
      }, 8000);
    }
    void start() {
      if (!Arrays.asList(cameraIds()).contains(id)) {
        end("Camera ID unavailable");
        return;
      }
      getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      h.postDelayed(timeout, 10000);
      try {
        format = k < 2 ? 35 : (k == 8 || k == 13) ? 32 : 256;
        Size[] sizes = cm.getCameraCharacteristics(physical == null ? id : physical)
                           .get(SCALER_STREAM_CONFIGURATION_MAP)
                           .getOutputSizes(format);
        Size best = null;
        if (sizes != null)
          for (Size s : sizes) {
            if (k < 2 && (s.getWidth() != 640 || s.getHeight() != 480))
              continue;
            if (k == 2 && s.getWidth() > 3648)
              continue;
            if (best == null || s.getWidth() * s.getHeight() > best.getWidth() * best.getHeight())
              best = s;
          }
        if (best == null) {
          end("未声明该尺寸或格式");
          return;
        }
        note("#" + k + " ID " + id + (physical == null ? "" : " → " + physical) + " " + best
            + " fmt=" + format);
        reader = ImageReader.newInstance(best.getWidth(), best.getHeight(), format, 3);
        reader.setOnImageAvailableListener(this::image, h);
        cm.openCamera(id, new CameraDevice.StateCallback() {
          public void onOpened(CameraDevice d) {
            if (active != Trial.this) {
              d.close();
              return;
            }
            device = d;
            configure();
          }
          public void onDisconnected(CameraDevice d) {
            d.close();
            end("断开");
          }
          public void onError(CameraDevice d, int error) {
            d.close();
            end("设备错误 " + error);
          }
        }, h);
      } catch (Exception e) {
        end(e.getClass().getSimpleName());
      }
    }
    void configure() {
      try {
        OutputConfiguration out = new OutputConfiguration(reader.getSurface());
        if (physical != null) {
          if (!cm.getCameraCharacteristics(id).getPhysicalCameraIds().contains(physical)) {
            end("Physical ID unavailable");
            return;
          }
          out.setPhysicalCameraId(physical);
        }
        device.createCaptureSession(new SessionConfiguration(0, Collections.singletonList(out),
            getMainExecutor(), new CameraCaptureSession.StateCallback() {
              public void onConfigureFailed(CameraCaptureSession s) {
                end("配置失败");
              }
              public void onConfigured(CameraCaptureSession s) {
                if (active != Trial.this) {
                  s.close();
                  return;
                }
                try {
                  CaptureRequest.Builder b = device.createCaptureRequest(k < 2 ? 1 : 2);
                  b.addTarget(reader.getSurface());
                  b.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON);
                  if (option != 0) {
                    String name = option == 1 ? "multiCameraMask"
                        : option == 2         ? "multiCameraManualMask"
                                              : "colorMode";
                    byte value = (byte) (option < 3 ? 6 : option - 2);
                    b.set(new CaptureRequest.Key<Byte>(
                              "com.huawei.capture.metadata." + name, Byte.class),
                        value);
                  }
                  CameraCaptureSession.CaptureCallback cb =
                      new CameraCaptureSession.CaptureCallback() {
                        public void onCaptureCompleted(
                            CameraCaptureSession s, CaptureRequest q, TotalCaptureResult r) {
                          if (active != Trial.this || result)
                            return;
                          result = true;
                          note("ISO " + r.get(CaptureResult.SENSOR_SENSITIVITY) + " · ns "
                              + r.get(CaptureResult.SENSOR_EXPOSURE_TIME) + " · physical "
                              + r.getPhysicalCameraResults().keySet());
                          if (got)
                            end("Image + metadata / 已收到图像和参数");
                        }
                        public void onCaptureFailed(
                            CameraCaptureSession s, CaptureRequest q, CaptureFailure f) {
                          end("请求失败 " + f.getReason());
                        }
                      };
                  if (k < 2)
                    s.setRepeatingRequest(b.build(), cb, h);
                  else
                    s.capture(b.build(), cb, h);
                } catch (Exception e) {
                  end(e.getClass().getSimpleName());
                }
              }
            }));
      } catch (Exception e) {
        end(e.getClass().getSimpleName());
      }
    }
    void image(ImageReader src) {
      if (active != this)
        return;
      try (Image im = src.acquireNextImage()) {
        if (im == null || got)
          return;
        ByteBuffer buf = im.getPlanes()[0].getBuffer();
        int len = buf.remaining();
        if (len == 0)
          throw new IllegalStateException("空帧");
        if (format == 256) {
          byte[] data = new byte[len];
          buf.get(data);
          BitmapFactory.Options opt = new BitmapFactory.Options();
          opt.inSampleSize = 8;
          Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, len, opt);
          if (bmp == null)
            throw new IllegalStateException("JPEG 解码失败");
          note("JPEG 解码 " + bmp.getWidth() + "×" + bmp.getHeight() + " (1/8)");
          bmp.recycle();
        }
        if (++count < (k < 2 ? 8 : 1))
          return;
        note(im.getWidth() + "×" + im.getHeight() + " · " + count + " 帧 · plane0 " + len + " B");
        got = true;
      } catch (Exception e) {
        end(e.getClass().getSimpleName());
        return;
      }
      if (got && result)
        end("Image + metadata / 已收到图像和参数");
    }
  }
}
