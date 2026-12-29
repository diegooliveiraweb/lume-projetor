package br.lume.controle;

/** NEC frames as stored by HiSilicon, least significant bit first. */
final class Nec {
  static final int HZ = 38000;
  // KEY_POWER entries from /atv/etc/key.xml on AC1041-X7, KSD.FJ350.ZX.PT.240509.
  static final String[] POWER = {"C43B61BE", "F50A6B86", "E718FF00", "B9467D02"};

  static boolean valid(String frame) {
    if (frame == null || !frame.matches("[0-9A-Fa-f]{8}")) return false;
    int command = Integer.parseInt(frame.substring(0, 4), 16);
    return ((command >> 8) ^ (command & 255)) == 255;
  }

  static int[] pattern(String frame) {
    if (!valid(frame)) throw new IllegalArgumentException("Código NEC inválido");
    long bits = Long.parseLong(frame, 16);
    int[] pulses = new int[67];
    pulses[0] = 9000;
    pulses[1] = 4500;
    for (int i = 0; i < 32; i++) {
      pulses[2 + i * 2] = 562;
      pulses[3 + i * 2] = ((bits >> i) & 1) == 0 ? 563 : 1688;
    }
    pulses[66] = 562;
    return pulses;
  }
}
