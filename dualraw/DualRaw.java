// SPDX-License-Identifier: Apache-2.0
package lab.kirincamera.dualraw;

import android.Manifest;
import android.app.Activity;
import android.graphics.ImageFormat;
import android.hardware.camera2.*;
import android.hardware.camera2.params.*;
import android.media.Image;
import android.media.ImageReader;
import android.os.*;
import android.view.Surface;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

// CLT-AL00 only. The two original successful trials used this exact stream order.
public class DualRaw extends Activity {
  private TextView report;
  private CheckBox save;
  private Button run;
  private Trial active;

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    LinearLayout panel = new LinearLayout(this);
    panel.setOrientation(LinearLayout.VERTICAL);
    panel.setPadding(40, 60, 40, 40);
    panel.setBackgroundColor(0xff10201f);
    TextView title = new TextView(this);
    title.setText("Kirin / Dual RAW\nCLT-AL00 · 40 MP + 20 MP");
    title.setTextSize(22);
    title.setTextColor(0xffadf7cf);
    panel.addView(title);
    save = new CheckBox(this);
    save.setText("Save RAW to app folder (~114 MiB) / 保存原片");
    save.setSaveEnabled(false);
    panel.addView(save);
    run = new Button(this);
    run.setText("Test one pair / 单次拍摄");
    panel.addView(run);
    report = new TextView(this);
    report.setText("Camera service may restart. Close other "
                   + "cameras.\n可能导致相机服务重启。请关闭其他相机应用。");
    report.setTextSize(16);
    panel.addView(report);
    setContentView(panel);
    run.setOnClickListener(v -> {
      if (active != null)
        return;
      if (checkSelfPermission(Manifest.permission.CAMERA) != 0) {
        requestPermissions(new String[] {Manifest.permission.CAMERA}, 1);
        return;
      }
      active = new Trial(save.isChecked());
      run.setEnabled(false);
      save.setEnabled(false);
      report.setText("Testing / 测试中");
      active.start();
    });
  }
  @Override
  protected void onPause() {
    if (active != null)
      active.cancel();
    super.onPause();
  }

  private class Trial extends CameraDevice.StateCallback {
    private final boolean persist;
    private final HandlerThread thread = new HandlerThread("camera");
    private Handler h;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private final ImageReader[] readers = new ImageReader[3];
    private final long[] times = new long[2];
    private final String[] names = {"mono.raw", "color.raw"};
    private final int[] widths = {5120, 7296};
    private final int[] heights = {3840, 5472};
    private File work;
    private boolean done, draining, capturing;
    private volatile boolean cancelled;
    private int frames;
    private Float focus;
    private Long sensor, physical;
    Trial(boolean savePair) {
      persist = savePair;
    }
    void start() {
      thread.start();
      h = new Handler(thread.getLooper());
      h.postDelayed(() -> finish("Timeout / 超时"), 15000);
      h.post(this::open);
    }
    void cancel() {
      cancelled = true;
      h.post(() -> finish("Stopped / 已停止"));
    }
    void open() {
      try {
        CameraManager manager = getSystemService(CameraManager.class);
        CameraCharacteristics c = manager.getCameraCharacteristics("0");
        if (!c.getPhysicalCameraIds().containsAll(Arrays.asList("2", "3"))
            || !Boolean.TRUE.equals(c.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE))
            || !Boolean.TRUE.equals(c.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE))) {
          finish("Unsupported camera / 不支持");
          return;
        }
        if (persist) {
          File root = getExternalFilesDir(null);
          if (root == null) {
            finish("Storage unavailable / 存储不可用");
            return;
          }
          if (root.getUsableSpace() < 160L * 1024 * 1024 || new File(root, "pair").exists()) {
            finish("Export and clear previous pair or free space / 请先导出并清理");
            return;
          }
          File staging = new File(root, "pending");
          if (!staging.mkdir()) {
            finish("Pending files exist / 请清理残留文件");
            return;
          }
          work = staging;
        }
        readers[0] = ImageReader.newInstance(5120, 3840, ImageFormat.RAW_SENSOR, 2);
        readers[1] = ImageReader.newInstance(7296, 5472, ImageFormat.RAW_SENSOR, 2, 0L);
        readers[2] = ImageReader.newInstance(640, 480, ImageFormat.YUV_420_888, 3);
        if (!cancelled)
          manager.openCamera("0", this, h);
      } catch (Exception e) {
        failure(e);
      }
    }
    @Override
    public void onDisconnected(CameraDevice d) {
      d.close();
      finish("Disconnected");
    }
    @Override
    public void onError(CameraDevice d, int error) {
      d.close();
      finish("Camera error " + error);
    }
    @Override
    public void onOpened(CameraDevice d) {
      if (done || cancelled) {
        d.close();
        return;
      }
      camera = d;
      try {
        List<OutputConfiguration> outputs = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
          int index = i;
          readers[i].setOnImageAvailableListener(r -> read(index, r), h);
          OutputConfiguration output = new OutputConfiguration(readers[i].getSurface());
          if (i == 0)
            output.setPhysicalCameraId("3");
          outputs.add(output);
        }
        d.createCaptureSession(new SessionConfiguration(SessionConfiguration.SESSION_REGULAR,
            outputs, h::post, new CameraCaptureSession.StateCallback() {
              @Override
              public void onConfigureFailed(CameraCaptureSession s) {
                finish("Unsupported streams");
              }
              @Override
              public void onConfigured(CameraCaptureSession s) {
                if (done || cancelled) {
                  s.close();
                  return;
                }
                session = s;
                try {
                  s.setRepeatingRequest(request(false), callback, h);
                } catch (Exception e) {
                  failure(e);
                }
              }
              @Override
              public void onReady(CameraCaptureSession s) {
                if (!done && draining) {
                  draining = false;
                  h.postDelayed(() -> {
                    if (done || cancelled)
                      return;
                    try {
                      capturing = true;
                      s.capture(request(true), callback, h);
                    } catch (Exception e) {
                      failure(e);
                    }
                  }, 200);
                }
              }
            }));
      } catch (Exception e) {
        failure(e);
      }
    }
    CaptureRequest request(boolean shot) throws CameraAccessException {
      CaptureRequest.Builder b = camera.createCaptureRequest(
          shot ? CameraDevice.TEMPLATE_STILL_CAPTURE : CameraDevice.TEMPLATE_PREVIEW);
      b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
      b.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON);
      b.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF);
      b.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO);
      b.set(
          new CaptureRequest.Key<Byte>("com.huawei.capture.metadata.professionalMode", Byte.class),
          (byte) 1);
      if (shot) {
        b.addTarget(readers[1].getSurface());
        b.addTarget(readers[0].getSurface());
        b.set(CaptureRequest.CONTROL_AE_LOCK, true);
        b.set(CaptureRequest.CONTROL_AWB_LOCK, true);
        if (focus != null) {
          b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF);
          b.set(CaptureRequest.LENS_FOCUS_DISTANCE, focus);
        }
      } else
        b.addTarget(readers[2].getSurface());
      b.setTag(shot);
      return b.build();
    }

    private final CameraCaptureSession.CaptureCallback callback =
        new CameraCaptureSession.CaptureCallback() {
          @Override
          public void onCaptureCompleted(
              CameraCaptureSession s, CaptureRequest q, TotalCaptureResult result) {
            if (done || cancelled)
              return;
            try {
              if (!Boolean.TRUE.equals(q.getTag())) {
                if (++frames == 15) {
                  focus = result.get(CaptureResult.LENS_FOCUS_DISTANCE);
                  draining = true;
                  s.stopRepeating();
                }
                return;
              }
              sensor = result.get(CaptureResult.SENSOR_TIMESTAMP);
              CaptureResult mono = result.getPhysicalCameraResults().get("3");
              physical = mono == null ? null : mono.get(CaptureResult.SENSOR_TIMESTAMP);
              if (sensor == null || physical == null) {
                finish("Missing capture timestamps");
                return;
              }
              check();
            } catch (Exception e) {
              failure(e);
            }
          }
          @Override
          public void onCaptureFailed(CameraCaptureSession s, CaptureRequest q, CaptureFailure f) {
            if (Boolean.TRUE.equals(q.getTag()))
              finish("Capture failed");
          }
          @Override
          public void onCaptureBufferLost(
              CameraCaptureSession s, CaptureRequest q, Surface surf, long frame) {
            if (Boolean.TRUE.equals(q.getTag()))
              finish("RAW buffer lost");
          }
        };
    void read(int i, ImageReader reader) {
      if (done || cancelled)
        return;
      try (Image image = reader.acquireNextImage()) {
        if (image == null || i == 2 || !capturing || times[i] != 0)
          return;
        Image.Plane plane = image.getPlanes()[0];
        ByteBuffer data = plane.getBuffer();
        if (image.getFormat() != ImageFormat.RAW_SENSOR || image.getWidth() != widths[i]
            || image.getHeight() != heights[i] || plane.getRowStride() != 2 * widths[i]
            || data.remaining() != 2 * widths[i] * heights[i] || image.getTimestamp() <= 0) {
          finish("Unexpected RAW layout");
          return;
        }
        times[i] = image.getTimestamp();
        if (persist)
          try (FileOutputStream out = new FileOutputStream(new File(work, names[i]))) {
            while (data.hasRemaining()) out.getChannel().write(data);
          }
      } catch (Exception e) {
        failure(e);
        return;
      }
      check();
    }
    void check() {
      if (done || cancelled || sensor == null || physical == null || times[0] == 0 || times[1] == 0)
        return;
      if (!sensor.equals(physical) || sensor != times[0] || sensor != times[1]) {
        finish("Timestamps differ / 时间戳不一致");
        return;
      }
      if (persist) {
        File target = new File(work.getParentFile(), "pair");
        if (target.exists() || !work.renameTo(target)) {
          finish("Save failed");
          return;
        }
        work = null;
      }
      finish("Four timestamps match / 四路时间戳一致\n"
          + (persist ? "Saved / 已保存" : "No files / 未存图"));
    }
    void failure(Exception e) {
      finish(e.getClass().getSimpleName());
    }
    void finish(String msg) {
      if (done)
        return;
      done = true;
      if (session != null)
        session.close();
      if (camera != null)
        camera.close();
      for (ImageReader r : readers)
        if (r != null)
          r.close();
      if (work != null) {
        for (String name : names) new File(work, name).delete();
        work.delete();
      }
      thread.quitSafely();
      runOnUiThread(() -> {
        if (active != this)
          return;
        active = null;
        report.setText(msg);
        run.setEnabled(true);
        save.setEnabled(true);
      });
    }
  }
}
