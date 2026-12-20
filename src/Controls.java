package br.lume.projetor;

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
      "settings"
    };
    int[] k = {103, 105, 106, 108, 28, 158, 102, 139, 164, 115, 114, 113, 141};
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
