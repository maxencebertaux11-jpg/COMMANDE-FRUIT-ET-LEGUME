package fr.commandefel.app;

import android.annotation.SuppressLint;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.getcapacitor.JSObject;
import com.getcapacitor.Logger;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Vue B to Bio de la tablette : une page web à droite de l'appli, limitée au site btobio.biocoop.fr.
 * L'appli y exécute son code de remplissage (jamais de clic sur « Commander », jamais de lecture des champs de connexion).
 * Cachée, la page reste chargée (hors de l'écran) pour que l'appli connaisse l'état de la mercuriale.
 */
@CapacitorPlugin(name = "BtoBio")
public class BtoBioPlugin extends Plugin {

    private static final String HOTE = "btobio.biocoop.fr";
    private static final String ACCUEIL = "https://btobio.biocoop.fr/be-to-bio/home/magasin";

    private static final String LARGEUR_BUREAU =
        "(function(){var m=document.querySelector('meta[name=viewport]');"
        + "if(!m){m=document.createElement('meta');m.name='viewport';document.head.appendChild(m);}"
        + "m.setAttribute('content','width=1300');})()";

    private WebView vue;
    private FrameLayout contenu;
    private boolean visible = false;
    private int gaucheDp = 560;

    @Override
    public void load() {
        Logger.info("BtoBio", "création de la vue B to Bio");
        getActivity().runOnUiThread(this::creer);
    }

    static boolean estBtoBio(Uri u) {
        return u != null && "https".equals(u.getScheme()) && HOTE.equals(u.getHost());
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void creer() {
        vue = new WebView(getContext());
        WebSettings s = vue.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        // B to Bio affiche sa version mobile (cartes) sur un écran étroit : on lui fait croire à un écran d'ordinateur
        // (1300 px de large), dézoomé pour tenir dans la vue.
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(vue, true);
        vue.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                // B to Bio renvoie parfois vers sa page de connexion en « http » : on la recharge en « https ».
                Uri u = r.getUrl();
                if (u != null && "http".equals(u.getScheme()) && HOTE.equals(u.getHost())) {
                    Logger.info("BtoBio", "passage en https " + u);
                    v.loadUrl(u.buildUpon().scheme("https").build().toString());
                    return true;
                }
                // La vue reste sur B to Bio : tout autre site est refusé.
                boolean refuse = !estBtoBio(u);
                Logger.info("BtoBio", "navigation " + (refuse ? "refusée " : "acceptée ") + r.getUrl() + " redirection=" + r.isRedirect());
                return refuse;
            }

            @Override
            public void onPageStarted(WebView v, String url, android.graphics.Bitmap icone) {
                Logger.info("BtoBio", "début " + url);
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                Logger.info("BtoBio", "fin " + url);
                v.evaluateJavascript(LARGEUR_BUREAU, null);
            }

            @Override
            public void doUpdateVisitedHistory(WebView v, String url, boolean recharge) {
                JSObject d = new JSObject();
                d.put("url", url);
                notifyListeners("navigation", d);
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                Logger.info("BtoBio", "erreur " + e.getErrorCode() + " " + e.getDescription() + " " + r.getUrl() + " principal=" + r.isForMainFrame());
                if (!r.isForMainFrame() || !estBtoBio(r.getUrl())) return;
                // B to Bio injoignable : un message clair et un bouton « Réessayer » plutôt qu'une page blanche.
                v.loadDataWithBaseURL(null, pageInjoignable(r.getUrl().toString()), "text/html", "utf-8", null);
            }
        });
        vue.setTranslationX(100000);
        contenu = getActivity().findViewById(android.R.id.content);
        contenu.addView(vue, new FrameLayout.LayoutParams(1, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END));
        contenu.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> placer());
        placer();
    }

    private boolean chargee = false;

    /** B to Bio ne se charge qu'une fois la vue à sa vraie taille : le site dessine sa page d'après la taille de l'écran au démarrage. */
    private void chargerSiPrete() {
        if (chargee || vue == null || vue.getLayoutParams().width <= 1) return;
        chargee = true;
        vue.loadUrl(ACCUEIL);
    }

    private void placer() {
        if (vue == null || contenu == null || contenu.getWidth() == 0) return;
        float densite = getContext().getResources().getDisplayMetrics().density;
        int gauche = Math.round(gaucheDp * densite);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) vue.getLayoutParams();
        WindowInsetsCompat w = ViewCompat.getRootWindowInsets(contenu);
        Insets barres = w == null ? Insets.NONE : w.getInsets(WindowInsetsCompat.Type.systemBars());
        int largeur = Math.max(1, contenu.getWidth() - gauche - barres.right);
        // Ne change la mise en page que si nécessaire (sinon chaque mise en page en relancerait une autre).
        if (lp.width != largeur || lp.topMargin != barres.top || lp.bottomMargin != barres.bottom || lp.rightMargin != barres.right) {
            lp.width = largeur;
            lp.topMargin = barres.top;
            lp.bottomMargin = barres.bottom;
            lp.rightMargin = barres.right;
            vue.setLayoutParams(lp);
        }
        // Toujours « visible » pour Android (sinon la page ne se dessine plus) : cachée, elle est simplement poussée hors de l'écran.
        vue.setVisibility(View.VISIBLE);
        vue.setTranslationX(visible ? 0 : largeur + barres.right + 1);
        chargerSiPrete();
    }

    @Override
    protected void handleOnDestroy() {
        // L'activité se ferme : la vue B to Bio part avec elle (pas de page fantôme qui resterait chargée).
        if (vue != null) {
            if (contenu != null) contenu.removeView(vue);
            vue.destroy();
            vue = null;
        }
    }

    @PluginMethod
    public void afficher(PluginCall call) {
        Boolean v = call.getBoolean("visible", false);
        Integer g = call.getInt("gauche", 560);
        getActivity().runOnUiThread(() -> {
            visible = v != null && v;
            gaucheDp = g == null ? 560 : g;
            placer();
            call.resolve();
        });
    }

    @PluginMethod
    public void charger(PluginCall call) {
        String url = call.getString("url", ACCUEIL);
        if (!estBtoBio(Uri.parse(url))) {
            call.reject("Adresse refusée : " + url);
            return;
        }
        getActivity().runOnUiThread(() -> {
            if (vue == null) { call.reject("Vue B to Bio absente."); return; }
            chargee = true;
            vue.loadUrl(url);
            call.resolve();
        });
    }

    @PluginMethod
    public void executer(PluginCall call) {
        String code = call.getString("code");
        if (code == null) {
            call.reject("Aucun code à exécuter.");
            return;
        }
        getActivity().runOnUiThread(() -> {
            if (vue == null) { call.reject("Vue B to Bio absente."); return; }
            vue.evaluateJavascript(code, valeur -> {
                JSObject r = new JSObject();
                r.put("valeur", valeur);
                call.resolve(r);
            });
        });
    }

    @PluginMethod
    public void adresse(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            JSObject r = new JSObject();
            r.put("url", vue == null ? null : vue.getUrl());
            call.resolve(r);
        });
    }

    /** Essais : où se trouve la vue B to Bio et si elle est visible. */
    @PluginMethod
    public void diagnostic(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            JSObject r = new JSObject();
            r.put("existe", vue != null);
            if (vue != null) {
                int[] pos = new int[2];
                vue.getLocationOnScreen(pos);
                r.put("visibilite", vue.getVisibility());
                r.put("decalage", vue.getTranslationX());
                r.put("affichee", vue.isShown());
                r.put("x", pos[0]);
                r.put("y", pos[1]);
                r.put("largeur", vue.getWidth());
                r.put("hauteur", vue.getHeight());
                r.put("url", vue.getUrl());
                r.put("parent", vue.getParent() == null ? null : vue.getParent().getClass().getSimpleName());
                if (contenu != null) {
                    r.put("rang", contenu.indexOfChild(vue));
                    r.put("enfants", contenu.getChildCount());
                    r.put("contenuLargeur", contenu.getWidth());
                    r.put("contenuHauteur", contenu.getHeight());
                }
            }
            call.resolve(r);
        });
    }

    static String pageInjoignable(String url) {
        String lien = estBtoBio(Uri.parse(url)) ? url : ACCUEIL;
        return "<!doctype html><html lang=\"fr\"><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\">"
            + "<title>B to Bio ne répond pas</title>"
            + "<body style=\"margin:0;font-family:sans-serif;color:#14305F;display:flex;align-items:center;justify-content:center;height:100vh;background:#F4F6F9\">"
            + "<div style=\"max-width:440px;padding:32px;background:#fff;border:1px solid #E1E6ED;border-radius:8px\">"
            + "<h1 style=\"margin:0 0 12px;font-size:20px\">B to Bio ne répond pas</h1>"
            + "<p style=\"margin:0 0 20px;line-height:1.5;color:#4B5A6E\">Le site de commande n'a pas pu s'ouvrir. Vérifiez la connexion internet "
            + "de la tablette (wifi), puis réessayez.</p>"
            + "<a href=\"" + lien.replace("\"", "%22") + "\" style=\"display:inline-block;padding:12px 20px;background:#013470;color:#fff;"
            + "border-radius:6px;text-decoration:none;font-weight:600\">Réessayer</a></div></body></html>";
    }
}
