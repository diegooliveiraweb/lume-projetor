package br.lume.projetor;

import static java.nio.charset.StandardCharsets.*;

import android.app.*;
import android.content.*;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;

public class Hub extends Service {
  static final int PORT = 8742;
  static volatile String address = "", problem = "";
  static volatile boolean showing;
  static volatile long paired;
  static final SecureRandom rand = new SecureRandom();
  static String pin = "", qr = "";
  static long expiry, locked;
  static int failures;
  final Controls controls = new Controls(this);
  final PictureBoost picture = new PictureBoost();
  volatile boolean running = true;
  volatile ServerSocket server;
  final ThreadPoolExecutor pool =
      new ThreadPoolExecutor(0, 12, 15, TimeUnit.SECONDS, new SynchronousQueue<Runnable>());
  SharedPreferences prefs;
  byte[] page, icon;

  static long now() {
    return SystemClock.elapsedRealtime();
  }

  static String token() {
    byte[] x = new byte[24];
    rand.nextBytes(x);
    return Base64.encodeToString(x, 11);
  }

  static synchronized void rotate() {
    pin = String.format(Locale.US, "%06d", rand.nextInt(1000000));
    qr = token();
    expiry = now() + 180000;
  }

  static synchronized void show(boolean on) {
    showing = on;
    if (on) rotate();
    else {
      pin = qr = "";
      expiry = 0;
    }
  }

  static synchronized String pair(SharedPreferences p, String code) {
    if (!showing || now() >= expiry || now() < locked) return "";
    if (!pin.equals(code) && !qr.equals(code)) {
      if (++failures >= 5) {
        locked = now() + 60000;
        rotate();
        failures = 0;
      }
      return "";
    }
    failures = 0;
    String t = token();
    List<String> list = new ArrayList<>(Arrays.asList(p.getString("list", "").split(",")));
    list.add(t);
    while (list.size() > 10) list.remove(0);
    p.edit().putString("list", android.text.TextUtils.join(",", list)).apply();
    rotate();
    paired = now();
    return t;
  }

  static synchronized void reset(Context c) {
    c.getSharedPreferences("lume", 0).edit().clear().apply();
    paired = 0;
    rotate();
  }

  static String wifi() {
    try {
      for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
        if (!ni.isUp() || !(ni.getName().startsWith("wlan") || ni.getName().startsWith("eth")))
          continue;
        for (InetAddress a : Collections.list(ni.getInetAddresses()))
          if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
      }
    } catch (Exception ignored) {
    }
    return "";
  }

  byte[] asset(String file) throws IOException {
    try (InputStream in = getAssets().open(file)) {
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      byte[] a = new byte[8192];
      int n;
      while ((n = in.read(a)) > 0) b.write(a, 0, n);
      return b.toByteArray();
    }
  }

  public IBinder onBind(Intent i) {
    return null;
  }

  public void onCreate() {
    super.onCreate();
    prefs = getSharedPreferences("lume", 0);
    NotificationManager nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(
        new NotificationChannel("wifi", "Controle Wi-Fi", NotificationManager.IMPORTANCE_LOW));
    startForeground(
        1,
        new Notification.Builder(this, "wifi")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("Lume • Controle Wi-Fi")
            .setContentText("Abra para parear o celular")
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0, new Intent(this, Main.class), PendingIntent.FLAG_IMMUTABLE))
            .build());
    new Thread(
            () -> {
              ApkInstall.cleanup(this);
              while (running) {
                try {
                  if (page == null) {
                    page = asset("index.html");
                    icon = asset("logo.png");
                  }
                  controls.connect();
                  String ip = wifi();
                  if (ip.isEmpty()) {
                    SystemClock.sleep(1800);
                    continue;
                  }
                  try (ServerSocket s = new ServerSocket()) {
                    server = s;
                    s.setReuseAddress(true);
                    s.bind(new InetSocketAddress(ip, PORT), 10);
                    s.setSoTimeout(2200);
                    address = ip + ":" + PORT;
                    problem = "";
                    while (running && ip.equals(wifi())) {
                      try {
                        Socket sock = s.accept();
                        try {
                          pool.execute(() -> serve(sock));
                        } catch (RejectedExecutionException full) {
                          sock.close();
                        }
                      } catch (SocketTimeoutException idle) {
                      }
                    }
                  }
                } catch (Exception e) {
                  problem = "Falha ao iniciar o controle";
                  android.util.Log.e("Lume", "Inicialização", e);
                } finally {
                  address = "";
                }
                SystemClock.sleep(1500);
              }
            },
            "Lume")
        .start();
  }

  public int onStartCommand(Intent i, int f, int id) {
    return START_STICKY;
  }

  public void onDestroy() {
    running = false;
    try {
      server.close();
    } catch (Exception ignored) {
    }
    pool.shutdownNow();
    controls.close();
    super.onDestroy();
  }

  static String line(InputStream in) throws IOException {
    StringBuilder s = new StringBuilder();
    int c;
    while ((c = in.read()) >= 0) {
      if (c == 10) return s.toString();
      if (c != 13) s.append((char) c);
      if (s.length() > 3000) throw new IOException();
    }
    throw new EOFException();
  }

  private long lastCleanup = -4000;

  private synchronized long cleanRam() {
    ActivityManager am = getSystemService(ActivityManager.class);
    if (now() - lastCleanup >= 4000) {
      PackageManager pm = getPackageManager();
      Set<String> keep = new HashSet<>(Arrays.asList(getPackageName(), "br.lume.home"));
      Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
      for (ResolveInfo launcher : pm.queryIntentActivities(home, 0))
        keep.add(launcher.activityInfo.packageName);
      String ime = android.provider.Settings.Secure.getString(
          getContentResolver(), android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
      if (ime != null) keep.add(ime.split("/", 2)[0]);

      // Android checks process priority at the instant of the request. Never force-stop.
      for (ApplicationInfo app : pm.getInstalledApplications(0)) {
        if ((app.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            || keep.contains(app.packageName)) continue;
        am.killBackgroundProcesses(app.packageName);
      }
      lastCleanup = now();
      SystemClock.sleep(350);
    }
    // This is available memory after cleanup, not an estimate of bytes reclaimed.
    ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
    am.getMemoryInfo(info);
    return info.availMem / (1024 * 1024);
  }

  private long lastPowerMenu = -2000;

  private synchronized int openPowerMenu() {
    if (now() - lastPowerMenu < 2000) return 200;
    // An explicit component with no POWER_OFF action only opens the menu.
    // Kystar treats a repeated POWER_OFF action as confirmation in onNewIntent.
    Intent menu =
        new Intent()
            .setClassName(
                "com.kystar.projector.settings",
                "com.kystar.projector.settings.ui.PowerOffActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    try {
      controls.run("arrows");
      startActivity(menu);
      lastPowerMenu = now();
      return 200;
    } catch (ActivityNotFoundException | SecurityException e) {
      return 404;
    } catch (IOException e) {
      controls.close();
      return 503;
    }
  }

  boolean authorized(String auth) {
    return auth.length() == 32
        && Arrays.asList(prefs.getString("list", "").split(",")).contains(auth);
  }

  void serve(Socket sock) {
    try (Socket s = sock) {
      if (!s.getInetAddress().isSiteLocalAddress()) return;
      s.setTcpNoDelay(true);
      s.setSoTimeout(12000);
      InputStream in = new BufferedInputStream(s.getInputStream());
      OutputStream out = new BufferedOutputStream(s.getOutputStream());
      while (running && address.equals(s.getLocalAddress().getHostAddress() + ":" + PORT)) {
        String[] first = line(in).split(" ");
        if (first.length != 3) return;
        int length = -1;
        String auth = "", host = "", origin = "";
        boolean close = false;
        for (int n = 0; ; n++) {
          String h = line(in);
          if (h.isEmpty()) break;
          if (n >= 48) return;
          int j = h.indexOf(':');
          if (j < 1) return;
          String key = h.substring(0, j).toLowerCase(Locale.ROOT), v = h.substring(j + 1).trim();
          if (key.equals("content-length")) {
            if (length != -1 || !v.matches("[0-9]{1,9}")) return;
            length = Integer.parseInt(v);
          }
          if (key.equals("transfer-encoding")) return;
          if (key.equals("x-lume")) auth = v;
          if (key.equals("host")) host = v;
          if (key.equals("origin")) origin = v;
          if (key.equals("connection") && v.equalsIgnoreCase("close")) close = true;
        }
        if (!host.equals(address) || (!origin.isEmpty() && !origin.equals("http://" + host)))
          return;
        if (first[0].equals("POST") && first[1].equals("/apk")) {
          // Authenticate before reading the body. Never buffer an APK on the Java heap.
          ApkInstall.Reply reply;
          if (!authorized(auth)) reply = new ApkInstall.Reply(401, "");
          else {
            s.setSoTimeout(30000);
            reply = ApkInstall.receive(this, auth, length, in);
          }
          respond(out, reply.code, "text/plain", reply.text.getBytes(US_ASCII), true);
          return;
        }
        if (length < 0) length = 0;
        if (length > 1024) return;
        byte[] b = new byte[length];
        new DataInputStream(in).readFully(b);
        String body = new String(b, UTF_8);
        String path = first[1], type = "text/plain";
        int code = 200;
        byte[] result = new byte[0];
        if (first[0].equals("GET") && path.equals("/")) {
          type = "text/html; charset=utf-8";
          result = page;
        } else if (first[0].equals("GET") && path.equals("/lume.apk")) {
          type = "application/vnd.android.package-archive";
          result = asset("lume.apk");
        } else if (first[0].equals("GET") && path.equals("/logo.png")) {
          type = "image/png";
          result = icon;
        } else if (first[0].equals("POST") && path.equals("/pair") && auth.equals("pair")) {
          result = pair(prefs, body).getBytes(US_ASCII);
          if (result.length == 0) code = 403;
        } else if (first[0].equals("POST") && path.equals("/control")) {
          if (!authorized(auth)) code = 401;
          else if ("ping".equals(body)) result = picture.status().getBytes(US_ASCII);
          else if ("lightStatus".equals(body) || "lightOn".equals(body) || "lightOff".equals(body)) {
            String state = picture.command(this, body);
            if ("unavailable".equals(state)) code = 503;
            result = state.getBytes(US_ASCII);
          } else if (body.matches("apkCheck [0-9]{1,9}")) {
            code = ApkInstall.check(this, Integer.parseInt(body.substring(9)));
            if (code == 200) result = "ready".getBytes(US_ASCII);
          } else if (body.startsWith("apkStatus ")) {
            result = ApkInstall.status(body.substring(10)).getBytes(US_ASCII);
          } else if ("powerMenu".equals(body)) code = openPowerMenu();
          else if ("cleanRam".equals(body)) {
            try {
              result = Long.toString(cleanRam()).getBytes(US_ASCII);
            } catch (RuntimeException unavailable) {
              code = 503;
            }
          } else if (body.startsWith("text ")
              || body.startsWith("paste ")
              || body.startsWith("submitText ")
              || body.startsWith("submitPaste ")) {
            boolean paste = body.startsWith("paste ") || body.startsWith("submitPaste ");
            boolean submit = body.startsWith("submit");
            try {
              if (!controls.type(
                  getSystemService(ClipboardManager.class),
                  body.substring(body.indexOf(' ') + 1),
                  paste,
                  submit)) code = 400;
            } catch (IOException | RuntimeException failure) {
              controls.close();
              code = 503;
            }
          } else if ("settings".equals(body) || "bluetooth".equals(body)) {
            try {
              Intent screen =
                  "bluetooth".equals(body)
                      ? new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
                          .setPackage("com.kystar.projector.settings")
                      : new Intent()
                          .setClassName(
                              "com.kystar.projector.settings",
                              "com.kystar.projector.settings.MainSettingsActivity");
              startActivity(screen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException | SecurityException e) {
              code = 404;
            }
          } else
            try {
              if (!controls.run(body)) code = 400;
            } catch (IOException e) {
              controls.close();
              code = 503;
            }
        } else code = 404;
        respond(out, code, type, result, close);
        if (close) return;
      }
    } catch (Exception ignored) {
    }
  }

  private static void respond(OutputStream out, int code, String type, byte[] result, boolean close)
      throws IOException {
    out.write(
        ("HTTP/1.1 "
                + code
                + (code == 200 ? " OK" : " Error")
                + "\r\nContent-Type: "
                + type
                + "\r\nConnection: "
                + (close ? "close" : "keep-alive")
                + "\r\n"
                + "Cache-Control: no-store\r\n"
                + "Referrer-Policy: no-referrer\r\n"
                + "Content-Security-Policy: default-src 'self'; script-src 'unsafe-inline';"
                + " style-src 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'\r\n"
                + "Content-Length: "
                + result.length
                + "\r\n\r\n")
            .getBytes(US_ASCII));
    out.write(result);
    out.flush();
  }
}
