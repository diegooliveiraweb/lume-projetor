package br.lume.controle;

import android.app.*;
import android.content.*;
import android.hardware.ConsumerIrManager;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.net.*;

public class Control extends Activity {
  WebView web;
  volatile String ip;
  SharedPreferences prefs;
  private ConsumerIrManager emitter;
  private AlertDialog irDialog;
  private long nextSignal;
  private boolean transmitting;
  private static final int PICK_APK = 101;
  private ValueCallback<Uri[]> picker;

  public void onCreate(Bundle b) {
    super.onCreate(b);
    prefs = getSharedPreferences("device", 0);
    emitter = findEmitter();
    ip = prefs.getString("ip", "");
    getWindow().setStatusBarColor(0xff242239);
    getWindow().setNavigationBarColor(0xff10111a);
    web =
        new WebView(this) {
          // WebView adds its own long-press pulse to held controls. Leave text editing intact.
          @Override
          public boolean performHapticFeedback(int effect, int flags) {
            if (effect == HapticFeedbackConstants.LONG_PRESS) {
              HitTestResult hit = getHitTestResult();
              if (hit == null || hit.getType() != HitTestResult.EDIT_TEXT_TYPE) return false;
            }
            return super.performHapticFeedback(effect, flags);
          }
        };
    web.setBackgroundColor(0xff10111a);
    setContentView(web);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setAllowFileAccess(false);
    s.setAllowContentAccess(false);
    s.setSupportMultipleWindows(false);
    web.setWebViewClient(
        new WebViewClient() {
          public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) {
            return true;
          }

          public WebResourceResponse shouldInterceptRequest(WebView w, WebResourceRequest r) {
            String url = r.getUrl().toString(), base = base();
            try {
              if (url.equals(base) && r.isForMainFrame())
                return new WebResourceResponse(
                    "text/html", "UTF-8", getAssets().open("index.html"));
              if (url.equals(base + "logo.png"))
                return new WebResourceResponse("image/png", null, getAssets().open("logo.png"));
              if (r.getMethod().equals("POST")
                  && (url.equals(base + "pair")
                      || url.equals(base + "control")
                      || url.equals(base + "apk"))) return null;
            } catch (IOException ignored) {
            }
            return new WebResourceResponse(
                "text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
          }
        });
    web.addJavascriptInterface(
        new Object() {
          @JavascriptInterface
          public void pulse() {
            runOnUiThread(
                () -> {
                  if (web.hasWindowFocus())
                    web.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                });
          }

          @JavascriptInterface
          public void changeAddress() {
            runOnUiThread(() -> address());
          }

          @JavascriptInterface
          public boolean hasInfrared() {
            return emitter != null;
          }

          // Only open a native confirmation. Web content cannot transmit a pattern.
          @JavascriptInterface
          public void infraredPower() {
            runOnUiThread(
                () -> {
                  if (web.hasWindowFocus()) showInfrared();
                });
          }
        },
        "LumeAndroid");
    web.setWebChromeClient(
        new WebChromeClient() {
          @Override
          public boolean onShowFileChooser(
              WebView v, ValueCallback<Uri[]> callback, FileChooserParams params) {
            if (picker != null || !base().equals(v.getUrl())) return false;
            Intent choose =
                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*");
            picker = callback;
            try {
              startActivityForResult(choose, PICK_APK);
            } catch (ActivityNotFoundException | SecurityException e) {
              picker = null;
              callback.onReceiveValue(null);
              Toast.makeText(Control.this, "Não foi possível abrir os arquivos.", Toast.LENGTH_LONG)
                  .show();
            }
            return true;
          }

          public boolean onJsConfirm(WebView v, String url, String msg, JsResult r) {
            new AlertDialog.Builder(Control.this)
                .setMessage(msg)
                .setNegativeButton(
                    "Cancelar",
                    (d, i) -> {
                      dialogPulse(d, i);
                      r.cancel();
                    })
                .setPositiveButton(
                    "Esquecer",
                    (d, i) -> {
                      dialogPulse(d, i);
                      r.confirm();
                    })
                .setOnCancelListener(d -> r.cancel())
                .show();
            return true;
          }
        });
    if (ip.isEmpty()) address();
    else web.loadUrl(base());
  }

  String base() {
    return "http://" + ip + ":8742/";
  }

  private ConsumerIrManager findEmitter() {
    try {
      ConsumerIrManager ir = getSystemService(ConsumerIrManager.class);
      if (ir == null || !ir.hasIrEmitter()) return null;
      ConsumerIrManager.CarrierFrequencyRange[] ranges;
      try {
        ranges = ir.getCarrierFrequencies();
      } catch (RuntimeException noFrequencyList) {
        return ir;
      }
      if (ranges != null && ranges.length > 0) {
        for (ConsumerIrManager.CarrierFrequencyRange range : ranges)
          if (range.getMinFrequency() <= Nec.HZ && range.getMaxFrequency() >= Nec.HZ) return ir;
        return null;
      }
      return ir; // Some Android drivers do not list their supported frequencies.
    } catch (RuntimeException unsupported) {
      return null;
    }
  }

  private void showInfrared() {
    if (emitter == null || isFinishing() || isDestroyed()
        || (irDialog != null && irDialog.isShowing())) return;
    if (transmitting || SystemClock.elapsedRealtime() < nextSignal) {
      Toast.makeText(this, "Aguarde alguns segundos antes de tentar de novo.", Toast.LENGTH_SHORT)
          .show();
      return;
    }
    int saved = prefs.getInt("irProfile", 0);
    int initial = saved >= 0 && saved < Nec.POWER.length ? saved : 0;
    String[] labels = new String[Nec.POWER.length];
    for (int i = 0; i < labels.length; i++) labels[i] = "Código " + (i + 1);
    int inset = Math.round(22 * getResources().getDisplayMetrics().density);
    LinearLayout panel = new LinearLayout(this);
    panel.setOrientation(LinearLayout.VERTICAL);
    panel.setPadding(inset, inset / 2, inset, 0);
    TextView help = new TextView(this);
    help.setTextSize(16);
    help.setText("Aponte o celular para o projetor em espera. Se ele já estiver ligado, o sinal"
        + " pode abrir o menu de desligamento.\n\nSe não ligar, tente outro código.");
    panel.addView(help);
    Spinner codes = new Spinner(this, Spinner.MODE_DROPDOWN);
    codes.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
    codes.setSelection(initial);
    codes.setMinimumHeight(inset * 2);
    panel.addView(codes);
    irDialog = new AlertDialog.Builder(this)
        .setTitle("Ligar por infravermelho")
        .setView(panel)
        .setNegativeButton("Cancelar", this::dialogPulse)
        .setPositiveButton("Ligar", (d, i) -> {
          dialogPulse(d, i);
          transmitPower(codes.getSelectedItemPosition());
        })
        .create();
    irDialog.show();
  }

  private void transmitPower(int profile) {
    if (transmitting || SystemClock.elapsedRealtime() < nextSignal
        || profile < 0 || profile >= Nec.POWER.length) return;
    transmitting = true;
    nextSignal = SystemClock.elapsedRealtime() + 6000;
    new Thread(() -> {
      try {
        emitter.transmit(Nec.HZ, Nec.pattern(Nec.POWER[profile]));
        prefs.edit().putInt("irProfile", profile).apply();
        runOnUiThread(() -> signalResult("Sinal enviado. Aguarde o projetor iniciar."));
      } catch (RuntimeException error) {
        runOnUiThread(() -> signalResult("O celular não conseguiu enviar o sinal infravermelho."));
      }
    }, "Lume-IR").start();
  }

  private void signalResult(String message) {
    transmitting = false;
    if (!isFinishing() && !isDestroyed()) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
  }

  private void dialogPulse(DialogInterface dialog, int which) {
    ((AlertDialog) dialog)
        .getButton(which)
        .performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
  }

  void address() {
    EditText field = new EditText(this);
    field.setText(ip);
    field.setSelectAllOnFocus(true);
    field.setSingleLine(true);
    field.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789."));
    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle("IP do projetor")
            .setMessage("Digite só os números e pontos mostrados no Lume do projetor, sem a porta.")
            .setView(field)
            .setPositiveButton("Salvar", null)
            .setNeutralButton(emitter != null && ip.isEmpty() ? "Ligar por IR" : null, null)
            .setNegativeButton("Cancelar", this::dialogPulse)
            .create();
    dialog.setOnDismissListener(
        d -> {
          if (ip.isEmpty()) finish();
        });
    dialog.show();
    if (emitter != null && ip.isEmpty()) {
      dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        showInfrared();
      });
    }
    dialog
        .getButton(-1)
        .setOnClickListener(
            v -> {
              v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
              String addr = field.getText().toString().trim();
              try {
                if (!addr.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")
                    || !InetAddress.getByName(addr).isSiteLocalAddress()) throw new Exception();
                ip = InetAddress.getByName(addr).getHostAddress();
                prefs.edit().putString("ip", ip).apply();
                dialog.dismiss();
                web.loadUrl(base());
              } catch (Exception e) {
                field.setError("Informe um IP da rede local");
              }
            });
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request != PICK_APK || picker == null) return;
    Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
    ValueCallback<Uri[]> callback = picker;
    picker = null;
    callback.onReceiveValue(
        uri != null && "content".equals(uri.getScheme()) && base().equals(web.getUrl())
            ? new Uri[] {uri}
            : null);
  }

  public void onBackPressed() {
    web.evaluateJavascript(
        "if(!document.getElementById('transfer').hidden){leaveTransfer();true}else"
            + " if(!document.getElementById('options').hidden||!document.getElementById('keyboard').hidden){main();true}else{false}",
        v -> {
          if (!"true".equals(v)) finish();
        });
  }

  public void onResume() {
    super.onResume();
    web.onResume();
  }

  public void onPause() {
    web.onPause();
    super.onPause();
  }

  public void onDestroy() {
    if (picker != null) picker.onReceiveValue(null);
    if (irDialog != null) irDialog.dismiss();
    web.destroy();
    super.onDestroy();
  }
}
