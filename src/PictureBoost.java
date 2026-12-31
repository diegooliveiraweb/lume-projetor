package br.lume.projetor;

import android.content.Context;
import android.os.Build;
import android.util.AtomicFile;
import java.io.*;
import java.util.concurrent.TimeUnit;

/** Reversible video adjustment through the optional HiSilicon picture API. */
final class PictureBoost {
  private static final String API = "com.hisilicon.android.tvapi.";
  private Object picture, source;
  private Class<?> pictureApi, sourceApi;
  private static final int ON = 20, OFF = 21, RESTORE = 22, MAXIMUM = 23;
  private volatile long checkedAt = -60000;
  private volatile String last = "checking";

  String status() {
    long ttl = last.equals("unavailable") ? 15000 : 60000;
    return Hub.now() - checkedAt < ttl ? last : "checking";
  }

  // Run the firmware's SDK and this APK in a short-lived ART process with the app's own UID.
  // No shell, network listener, external code, or arguments supplied by the client.
  synchronized String command(Context context, String cmd) {
    if (!"AC1041-X7".equals(Build.MODEL) || !"KSD.FJ350.ZX.PT.240509".equals(Build.DISPLAY)) {
      checkedAt = Hub.now();
      return last = "unavailable";
    }
    if ("lightStatus".equals(cmd) && !"checking".equals(status())) return last;
    String action = "lightOn".equals(cmd) ? "enable" : "lightOff".equals(cmd) ? "disable" : "read";
    Process child = null;
    String result = "unavailable";
    try {
      ProcessBuilder builder =
          new ProcessBuilder(
              "/system/bin/app_process",
              "/system/bin",
              PictureBoost.class.getName(),
              action,
              context.getFilesDir().getAbsolutePath());
      builder
          .environment()
          .put(
              "CLASSPATH",
              "/system/framework/HitvManager.jar:"
                  + "/system/framework/HiDtvShare.jar:/system/framework/HitvShare.jar:"
                  + context.getPackageCodePath());
      child = builder.start();
      if (child.waitFor(6500, TimeUnit.MILLISECONDS)) {
        switch (child.exitValue()) {
          case ON:
            result = "on";
            break;
          case OFF:
            result = "off";
            break;
          case RESTORE:
            result = "restore";
            break;
          case MAXIMUM:
            result = "maximum";
            break;
        }
      }
    } catch (IOException | RuntimeException ignored) {
      // Other remote controls remain available if the picture service cannot start.
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } finally {
      if (child != null && child.isAlive()) child.destroyForcibly();
      last = result;
      checkedAt = Hub.now();
    }
    return last;
  }

  public static void main(String[] args) {
    int status = 1;
    try {
      status = new PictureBoost().adjust(args[0], new File(args[1]));
    } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError e) {
      android.util.Log.w("LumePicture", "Imagem indisponível", e);
    }
    System.exit(status);
  }

  private void connect() throws ReflectiveOperationException {
    Class<?> manager = Class.forName(API + "HitvManager");
    Object tv = manager.getMethod("getInstance").invoke(null);
    pictureApi = Class.forName(API + "Picture");
    sourceApi = Class.forName(API + "SourceManager");
    source = manager.getMethod("getSourceManager").invoke(tv);
    picture = manager.getMethod("getPicture").invoke(tv);
  }

  private int read(String name) throws ReflectiveOperationException, IOException {
    int result = (int) pictureApi.getMethod("get" + name).invoke(picture);
    if (result < 0 || result > 100) throw new IOException();
    return result;
  }

  private String profile() throws ReflectiveOperationException, IOException {
    int input = (int) sourceApi.getMethod("getCurSourceId", int.class).invoke(source, 0);
    int mode = read("PictureMode");
    if (input < 0 || mode >= 7) throw new IOException();
    return input + "." + mode + ".";
  }

  private void write(String key, String name, int value)
      throws ReflectiveOperationException, IOException {
    if (!key.equals(profile())) throw new IOException();
    if (read(name) == value) return;
    int result = (int) pictureApi.getMethod("set" + name, int.class).invoke(picture, value);
    if (result != 0 || read(name) != value) throw new IOException();
  }

  // A saved pair also acts as a recovery record if the process stops between the two writes.
  // Restore only the values still controlled by Lume, preserving manual edits on the projector.
  private void restore(AtomicFile record, String key, int b, int c, int high, int low)
      throws ReflectiveOperationException, IOException {
    if (read("Brightness") == high) write(key, "Brightness", b);
    if (read("Contrast") == low) write(key, "Contrast", c);
    if (!key.equals(profile())) throw new IOException();
    record.delete();
  }

  private int adjust(String action, File directory)
      throws ReflectiveOperationException, IOException {
    connect();
    String key = profile();
    int currentB = read("Brightness"), currentC = read("Contrast");
    if (!key.equals(profile())) throw new IOException();
    AtomicFile record = new AtomicFile(new File(directory, "picture." + key + "original"));
    int b = currentB, c = currentC;
    int high = Math.min(100, b + 10);
    int low = c - Math.min(Math.max(c - 45, 0), (high - b) / 2);
    boolean saved;
    try (DataInputStream in = new DataInputStream(record.openRead())) {
      b = in.readUnsignedByte();
      c = in.readUnsignedByte();
      high = in.readUnsignedByte();
      low = in.readUnsignedByte();
      if (b > 100 || c > 100 || high > 100 || high <= b || low > c) throw new IOException();
      saved = true;
    } catch (FileNotFoundException missing) {
      saved = false;
    }
    if (saved && (currentB != high || currentC != low)) {
      if (currentB != high && (currentC != low || c == low)) {
        // Neither value is ours anymore, e.g. after a preset reset.
        record.delete();
        return OFF;
      }
      if (!"disable".equals(action)) return RESTORE;
    }
    if ("disable".equals(action) && saved) {
      restore(record, key, b, c, high, low);
      return OFF;
    }
    if (!"enable".equals(action) || saved) return saved ? ON : OFF;
    if (b == high) return MAXIMUM;
    FileOutputStream out = record.startWrite();
    try {
      out.write(b);
      out.write(c);
      out.write(high);
      out.write(low);
      out.getFD().sync();
      record.finishWrite(out);
    } catch (IOException failure) {
      record.failWrite(out);
      throw failure;
    }
    try {
      write(key, "Contrast", low);
      write(key, "Brightness", high);
      if (!key.equals(profile()) || read("Brightness") != high || read("Contrast") != low)
        throw new IOException();
      return ON;
    } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError e) {
      restore(record, key, b, c, high, low);
      throw e;
    }
  }
}
