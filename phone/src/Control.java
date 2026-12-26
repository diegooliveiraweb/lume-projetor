package br.lume.controle;

import android.app.*;
import android.content.*;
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

  public void onCreate(Bundle b) {
    super.onCreate(b);
    prefs = getSharedPreferences("device", 0);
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
                  && (url.equals(base + "pair") || url.equals(base + "control"))) return null;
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
        },
        "LumeAndroid");
    web.setWebChromeClient(
        new WebChromeClient() {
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
            .setNegativeButton("Cancelar", this::dialogPulse)
            .create();
    dialog.setOnDismissListener(
        d -> {
          if (ip.isEmpty()) finish();
        });
    dialog.show();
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

  public void onBackPressed() {
    web.evaluateJavascript(
        "if(!document.getElementById('options').hidden||!document.getElementById('keyboard').hidden){main();true}else{false}",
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
    web.destroy();
    super.onDestroy();
  }
}
