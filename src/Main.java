package br.lume.projetor;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

public class Main extends Activity {
  LinearLayout row, left, right;
  TextView host, pin, info;
  ImageView qr;
  String last = "";
  Handler h = new Handler();

  int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  TextView text(LinearLayout parent, String s, int size, int color, boolean bold, int margin) {
    TextView v = new TextView(this);
    v.setText(s);
    v.setTextSize(size);
    v.setTextColor(color);
    if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
    p.topMargin = dp(margin);
    parent.addView(v, p);
    return v;
  }

  GradientDrawable bg(int color, int radius) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(dp(radius));
    return g;
  }

  public void onCreate(Bundle b) {
    super.onCreate(b);
    startForegroundService(new Intent(this, Hub.class));
    int boot = android.provider.Settings.Global.getInt(getContentResolver(), "boot_count", -1);
    SharedPreferences state = getSharedPreferences("startup", 0);
    boolean first = boot >= 0 && state.getInt("boot", -1) != boot;
    state.edit().putInt("boot", boot).apply();
    if (first && SystemClock.elapsedRealtime() < 180000L) {
      Toast.makeText(this, "Lume ativo • Abra o Lume para parear", Toast.LENGTH_SHORT).show();
      finish();
      return;
    }
    row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER);
    row.setBackgroundColor(0xff10111b);
    left = new LinearLayout(this);
    left.setOrientation(1);
    right = new LinearLayout(this);
    right.setOrientation(1);
    right.setGravity(Gravity.CENTER);
    row.addView(left, dp(610), -2);
    row.addView(right, dp(370), -2);
    text(left, "L U M E     /     AC1041-X7", 19, 0xffae9eff, true, 0);
    text(left, "Controle pelo celular", 43, Color.WHITE, true, 18);
    text(
        left,
        "Conecte o celular ao mesmo Wi-Fi e aponte\na câmera para o QR Code.",
        23,
        0xffc7c7d8,
        false,
        14);
    text(left, "Ou abra no navegador e digite o código", 19, 0xffafafc7, false, 28);
    host = text(left, "Aguardando Wi-Fi…", 26, Color.WHITE, true, 6);
    pin = text(left, "", 42, 0xffc8ff74, true, 6);
    pin.setLetterSpacing(.12f);
    info = text(left, "", 17, 0xffc7c7d8, false, 6);
    Button forget = new Button(this);
    forget.setText("Desconectar todos os celulares");
    forget.setAllCaps(false);
    forget.setTextSize(16);
    forget.setPadding(dp(18), 0, dp(18), 0);
    forget.setOnFocusChangeListener(
        (v, on) -> {
          forget.setBackground(bg(on ? 0xffc1b4ff : 0xff323346, 14));
          forget.setTextColor(on ? 0xff10111b : Color.WHITE);
        });
    forget.setOnClickListener(
        v ->
            new AlertDialog.Builder(this)
                .setTitle("Desconectar todos?")
                .setMessage("Será preciso parear os celulares de novo.")
                .setPositiveButton(
                    "Desconectar",
                    (d, w) -> {
                      Hub.reset(this);
                      Toast.makeText(this, "Celulares desconectados", Toast.LENGTH_SHORT).show();
                    })
                .setNegativeButton("Cancelar", null)
                .show());
    LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-2, dp(50));
    fp.topMargin = dp(24);
    LinearLayout buttons = new LinearLayout(this);
    Button test = new Button(this);
    test.setText("Testar teclado");
    test.setAllCaps(false);
    test.setTextSize(16);
    test.setPadding(dp(18), 0, dp(18), 0);
    test.setBackground(bg(0xff323346, 14));
    forget.setBackground(bg(0xff323346, 14));
    test.setOnFocusChangeListener(forget.getOnFocusChangeListener());
    test.setOnClickListener(
        v -> {
          EditText input = new EditText(this);
          input.setHint("Digite no Lume do celular");
          input.setSingleLine(true);
          input.setPadding(dp(24), dp(14), dp(24), dp(14));
          input.setShowSoftInputOnFocus(false);
          input.setSaveEnabled(false);
          input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
          input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
          AlertDialog demo =
              new AlertDialog.Builder(this)
                  .setTitle("Testar teclado")
                  .setMessage("Envie um texto pelo celular. Ao fechar, o texto será descartado.")
                  .setView(input)
                  .setPositiveButton("Fechar", null)
                  .create();
          // Hi keyboard exposes Enter on the numeric keypad.
          input.setOnKeyListener(
              (field, code, event) -> {
                if (code != KeyEvent.KEYCODE_NUMPAD_ENTER) return false;
                if (event.getAction() == KeyEvent.ACTION_DOWN) demo.setTitle("Enter recebido");
                return true;
              });
          input.setOnEditorActionListener(
              (field, id, event) -> {
                demo.setTitle("Enter recebido");
                return true;
              });
          demo.show();
          input.requestFocus();
        });
    LinearLayout.LayoutParams firstButton = new LinearLayout.LayoutParams(-2, dp(50));
    firstButton.topMargin = dp(24);
    firstButton.rightMargin = dp(12);
    buttons.addView(test, firstButton);
    buttons.addView(forget, fp);
    left.addView(buttons);
    qr = new ImageView(this);
    qr.setBackground(bg(Color.WHITE, 20));
    qr.setPadding(dp(14), dp(14), dp(14), dp(14));
    right.addView(qr, dp(340), dp(340));
    text(right, "Pareamento por Wi-Fi", 19, 0xffc7c7d8, true, 16);
    setContentView(row);
  }

  final Runnable tick =
      new Runnable() {
        public void run() {
          long t = Hub.now();
          String a = Hub.address;
          if (t >= Hub.expiry) Hub.rotate();
          boolean wait = t < Hub.locked;
          host.setText(
              a.isEmpty()
                  ? (Hub.problem.isEmpty() ? "Aguardando Wi-Fi…" : Hub.problem)
                  : "http://" + a);
          String secret = Hub.qr;
          pin.setText(
              a.isEmpty() || wait ? "—" : Hub.pin.substring(0, 3) + " " + Hub.pin.substring(3));
          info.setText(
              wait
                  ? "Muitas tentativas. Aguarde " + ((Hub.locked - t) / 1000 + 1) + " s."
                  : Hub.paired > 0 && t - Hub.paired < 15000
                      ? "Celular conectado! Use Início no celular para sair."
                      : "Código de uso único • expira em " + ((Hub.expiry - t) / 1000 + 1) + " s");
          qr.setVisibility(a.isEmpty() || wait ? View.INVISIBLE : View.VISIBLE);
          if (!a.isEmpty() && !last.equals(a + secret))
            try {
              BitMatrix m =
                  new QRCodeWriter()
                      .encode("http://" + a + "/#" + secret, BarcodeFormat.QR_CODE, 600, 600);
              Bitmap b = Bitmap.createBitmap(600, 600, Bitmap.Config.RGB_565);
              b.eraseColor(Color.WHITE);
              for (int y = 0; y < 600; y++)
                for (int x = 0; x < 600; x++) if (m.get(x, y)) b.setPixel(x, y, 0xff10111b);
              qr.setImageBitmap(b);
              last = a + secret;
            } catch (Exception ignored) {
            }
          h.postDelayed(this, 1100);
        }
      };

  public void onResume() {
    super.onResume();
    if (row == null) return;
    Hub.show(true);
    tick.run();
  }

  public void onPause() {
    h.removeCallbacks(tick);
    Hub.show(false);
    super.onPause();
  }
}
