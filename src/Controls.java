package br.lume.projetor;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.os.SystemClock;
import java.io.*;
import java.nio.*;
import java.util.*;

final class Controls {
  private FileOutputStream keys, mouse;
  private static final Map<String, Integer> codes = new HashMap<>();

  static {
    String[] names = {
      "up",
      "left",
      "right",
      "down",
      "ok",
      "back",
      "home",
      "menu",
      "play",
      "louder",
      "quieter",
      "mute",
      "settings",
      "delete",
      "space",
      "enter"
    };
    int[] k = {103, 105, 106, 108, 28, 158, 102, 139, 164, 115, 114, 113, 141, 14, 57, 96};
    for (int i = 0; i < k.length; i++) codes.put(names[i], k[i]);
  }

  private FileOutputStream find(String n) throws IOException {
    for (int i = 0; i < 16; i++) {
      File f = new File("/sys/class/input/event" + i + "/device/name");
      if (!f.exists()) continue;
      try (BufferedReader b = new BufferedReader(new FileReader(f))) {
        if (n.equals(b.readLine())) return new FileOutputStream("/dev/input/event" + i);
      }
    }
    throw new IOException("Dispositivo não encontrado");
  }

  synchronized void connect() throws IOException {
    if (keys == null) keys = find("Hi keyboard");
    if (mouse == null) mouse = find("Hi mouse");
  }

  // Linux input_event, ABI ARM de 32 bits. Apenas saída, sem captura de teclas.
  private void events(FileOutputStream f, int... a) throws IOException {
    ByteBuffer b = ByteBuffer.allocate(16 * a.length / 3).order(ByteOrder.LITTLE_ENDIAN);
    for (int i = 0; i < a.length; i += 3)
      b.putLong(0).putShort((short) a[i]).putShort((short) a[i + 1]).putInt(a[i + 2]);
    f.write(b.array());
  }

  private void press(int code) throws IOException {
    events(keys, 1, code, 1, 0, 0, 0, 1, code, 0, 0, 0, 0);
  }

  // Use the virtual keyboard for plain text, including apps that reject paste.
  private static final String PLAIN =
      "1234567890-=qwertyuiop[]asdfghjkl;'" + (char) 96 + "\\zxcvbnm,./ ";
  private static final String SHIFT = "!@#$%^&*()_+QWERTYUIOP{}ASDFGHJKL:\"~|ZXCVBNM<>? ";
  private static final int[] LETTERS = {
    2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 30, 31,
    32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 57
  };

  private void chord(int modifier, int code) throws IOException {
    events(
        keys, 1, modifier, 1, 0, 0, 0, 1, code, 1, 0, 0, 0, 1, code, 0, 0, 0, 0, 1, modifier, 0, 0,
        0, 0);
  }

  // For Unicode, paste into the focused editor without switching the user's IME.
  // Never send clipboard contents over the network or restore over a newer copy.
  private void paste(ClipboardManager clipboard, String text) throws IOException {
    ClipData previous = clipboard.getPrimaryClip();
    String label = "Lume-" + UUID.randomUUID();
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text));
    try {
      chord(29, 47);
      SystemClock.sleep(400);
    } finally {
      ClipDescription desc = clipboard.getPrimaryClipDescription();
      if (desc != null && label.equals(desc.getLabel())) {
        if (previous == null) clipboard.clearPrimaryClip();
        else clipboard.setPrimaryClip(previous);
      }
    }
  }

  synchronized boolean type(ClipboardManager clipboard, String text, boolean forcePaste)
      throws IOException {
    if (text.isEmpty() || text.length() > 256) return false;
    boolean unicode = false;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (Character.isISOControl(c) || c == 0x2028 || c == 0x2029) return false;
      if (c > 126) unicode = true;
    }
    connect();
    if (unicode || forcePaste) {
      paste(clipboard, text);
    } else {
      for (int i = 0; i < text.length(); i++) {
        char c = text.charAt(i);
        int index = PLAIN.indexOf(c);
        if (index >= 0) press(LETTERS[index]);
        else chord(42, LETTERS[SHIFT.indexOf(c)]);
        SystemClock.sleep(6);
      }
    }
    return true;
  }

  synchronized boolean run(String data) throws IOException {
    connect();
    if ("ping".equals(data)) return true;
    if (codes.containsKey(data) || "click".equals(data)) {
      boolean m = data.equals("click");
      int k = m ? 272 : codes.get(data);
      events(m ? mouse : keys, 1, k, 1, 0, 0, 0, 1, k, 0, 0, 0, 0);
      return true;
    }
    if (data.matches("move -?[0-9]{1,3} -?[0-9]{1,3}")) {
      String[] v = data.split(" ");
      events(mouse, 2, 0, Integer.parseInt(v[1]), 2, 1, Integer.parseInt(v[2]), 0, 0, 0);
      return true;
    }
    if (data.matches("wheel -?[1-5]")) {
      events(mouse, 2, 8, Integer.parseInt(data.substring(6)), 0, 0, 0);
      return true;
    }
    return false;
  }

  synchronized void close() {
    try {
      if (keys != null) keys.close();
      if (mouse != null) mouse.close();
    } catch (Exception ignored) {
    }
    keys = null;
    mouse = null;
  }
}
