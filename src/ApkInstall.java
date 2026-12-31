package br.lume.projetor;

import android.app.PendingIntent;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageInstaller.Session;
import android.content.pm.PackageInstaller.SessionParams;
import android.os.*;
import java.io.*;

/** One streamed APK at a time. Only Android's package installer can approve installation. */
public final class ApkInstall extends BroadcastReceiver {
  static final int MAX = 512 * 1024 * 1024;
  private static final long TIMEOUT = 5 * 60_000L;
  private static boolean uploading;
  private static final Handler timer = new Handler(Looper.getMainLooper());
  private static int active = -1;
  private static String ticket = "", state = "";

  static synchronized int check(Context context, int size) {
    if (size < 1 || size > MAX) return 413;
    if (active != -1 || uploading) return 409;
    if (context.getCacheDir().getUsableSpace() < size + 64L * 1024 * 1024) return 507;
    return 200;
  }

  static synchronized String status(String id) {
    return !id.isEmpty() && id.equals(ticket) ? state : "expired";
  }

  static final class Reply {
    final int code;
    final String text;

    Reply(int code, String text) {
      this.code = code;
      this.text = text;
    }
  }

  static synchronized void cleanup(Context context) {
    if (uploading || active != -1) return;
    try {
      PackageInstaller pi = context.getPackageManager().getPackageInstaller();
      for (PackageInstaller.SessionInfo info : pi.getMySessions()) {
        abandon(pi, info.getSessionId());
      }
    } catch (RuntimeException ignored) {
      // Keep the remote available even when this firmware disables the installer.
    }
  }

  static Reply receive(Hub hub, String auth, int size, InputStream in) {
    PackageInstaller pi = hub.getPackageManager().getPackageInstaller();
    synchronized (ApkInstall.class) {
      int result = check(hub, size);
      if (result != 200) return new Reply(result, "");
      uploading = true;
    }
    int session = -1;
    boolean committed = false;
    try {
      DataInputStream data = new DataInputStream(in);
      if (size < 4 || data.readInt() != 0x504b0304) return new Reply(422, "");
      SessionParams params = new SessionParams(SessionParams.MODE_FULL_INSTALL);
      params.setSize(size);
      session = pi.createSession(params);
      final int id = session;
      final String key = Hub.token();
      try (Session install = pi.openSession(id)) {
        try (OutputStream out = install.openWrite("base.apk", 0, size)) {
          out.write(new byte[] {80, 75, 3, 4});
          byte[] buffer = new byte[64 * 1024];
          long deadline = Hub.now() + 15 * 60_000L;
          for (int left = size - 4; left > 0; ) {
            if (!hub.running || Hub.now() > deadline) return new Reply(408, "");
            int n = data.read(buffer, 0, Math.min(buffer.length, left));
            if (n < 0) throw new EOFException();
            out.write(buffer, 0, n);
            left -= n;
          }
          install.fsync(out);
        }
        if (!hub.authorized(auth)) return new Reply(401, "");
        Intent callback = new Intent(hub, ApkInstall.class).setAction("br.lume.install." + id);
        int flags = PendingIntent.FLAG_CANCEL_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
        PendingIntent target = PendingIntent.getBroadcast(hub, id, callback, flags);
        synchronized (ApkInstall.class) {
          ticket = key;
          state = "checking";
          active = id;
        }
        install.commit(target.getIntentSender());
        committed = true;
        timer.postDelayed(() -> expire(pi, id), TIMEOUT);
        return new Reply(200, key);
      }
    } catch (SecurityException denied) {
      return new Reply(403, "");
    } catch (java.net.SocketException
        | java.net.SocketTimeoutException
        | EOFException interrupted) {
      return new Reply(408, "");
    } catch (IOException failure) {
      return new Reply(
          hub.getCacheDir().getUsableSpace() < size + 64L * 1024 * 1024 ? 507 : 503, "");
    } catch (RuntimeException failure) {
      return new Reply(503, "");
    } finally {
      if (!committed && session >= 0) {
        synchronized (ApkInstall.class) {
          if (active == session) active = -1;
        }
        abandon(pi, session);
      }
      synchronized (ApkInstall.class) {
        uploading = false;
      }
    }
  }

  static void abandon(PackageInstaller pi, int id) {
    try {
      pi.abandonSession(id);
    } catch (RuntimeException ignored) {
      // The system may have already finished the session.
    }
  }

  private static synchronized void expire(PackageInstaller pi, int id) {
    if (active != id) return;
    state = "expired";
    active = -1;
    abandon(pi, id);
  }

  @Override
  public void onReceive(Context context, Intent intent) {
    int id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1);
    synchronized (ApkInstall.class) {
      if (id < 0 || active != id || !("br.lume.install." + id).equals(intent.getAction())) return;
      int status =
          intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
      switch (status) {
        case PackageInstaller.STATUS_PENDING_USER_ACTION:
          Intent prompt = intent.getParcelableExtra(Intent.EXTRA_INTENT);
          try {
            if (prompt == null) throw new ActivityNotFoundException();
            context.startActivity(prompt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            state = "confirm";
            return;
          } catch (ActivityNotFoundException | SecurityException e) {
            state = "blocked";
            abandon(context.getPackageManager().getPackageInstaller(), id);
          }
          break;
        case PackageInstaller.STATUS_SUCCESS:
          state = "installed";
          break;
        case PackageInstaller.STATUS_FAILURE_ABORTED:
          state = "canceled";
          break;
        case PackageInstaller.STATUS_FAILURE_BLOCKED:
          state = "blocked";
          break;
        case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
          state = "incompatible";
          break;
        case PackageInstaller.STATUS_FAILURE_INVALID:
          state = "invalid";
          break;
        case PackageInstaller.STATUS_FAILURE_CONFLICT:
          state = "conflict";
          break;
        case PackageInstaller.STATUS_FAILURE_STORAGE:
          state = "storage";
          break;
        default:
          state = "failed";
      }
      active = -1;
    }
  }
}
