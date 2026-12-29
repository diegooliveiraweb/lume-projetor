package br.lume.controle;

import java.util.Arrays;

/** Decode pulse widths back to the four KEY_POWER values from the reference device. */
public final class NecTest {
  public static void main(String[] args) {
    String[] expected = args.length == 0
        ? new String[] {"C43B61BE", "F50A6B86", "E718FF00", "B9467D02"} : args;
    if (Nec.HZ != 38000 || expected.length != 4 || !Arrays.equals(expected, Nec.POWER))
      throw new AssertionError("Frequency or remote profiles");
    for (String frame : expected) {
      int[] p = Nec.pattern(frame);
      if (p.length != 67 || p[0] != 9000 || p[1] != 4500 || p[66] != 562)
        throw new AssertionError("Frame boundaries");
      long decoded = 0;
      for (int i = 0; i < 32; i++) {
        int mark = p[2 + i * 2], space = p[3 + i * 2];
        if (mark != 562 || (space != 563 && space != 1688)) throw new AssertionError("Timing");
        if (space > 1000) decoded |= 1L << i;
      }
      if (!String.format("%08X", decoded).equals(frame)) throw new AssertionError("Bit order");
      System.out.println(frame + " OK");
    }
    if (Nec.valid("00000000") || Nec.valid("12345") || Nec.valid("zzzzzzzz") || Nec.valid(null))
      throw new AssertionError("Bad input");
  }
}
