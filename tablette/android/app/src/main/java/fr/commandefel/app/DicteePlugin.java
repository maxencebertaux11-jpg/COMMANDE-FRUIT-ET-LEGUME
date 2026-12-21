package fr.commandefel.app;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.util.ArrayList;

/**
 * Dictée du stock : reconnaissance vocale d'Android (gratuite), en français.
 * Une phrase à la fois : l'appli relance l'écoute après chaque phrase tant que la dictée est ouverte.
 * Le son n'est jamais enregistré ni envoyé par l'appli ; seul le texte reconnu lui revient.
 */
@CapacitorPlugin(
    name = "Dictee",
    permissions = { @Permission(alias = "micro", strings = { Manifest.permission.RECORD_AUDIO }) }
)
public class DicteePlugin extends Plugin {

    private SpeechRecognizer reconnaissance;

    @PluginMethod
    public void demarrer(PluginCall call) {
        if (getPermissionState("micro") != PermissionState.GRANTED) {
            requestPermissionForAlias("micro", call, "apresPermission");
            return;
        }
        lancer(call);
    }

    @PermissionCallback
    private void apresPermission(PluginCall call) {
        if (getPermissionState("micro") == PermissionState.GRANTED) lancer(call);
        else call.reject("Autorisez le micro pour dicter (Paramètres de la tablette › Applications › Picom › Autorisations).");
    }

    private void lancer(PluginCall call) {
        if (!SpeechRecognizer.isRecognitionAvailable(getContext())) {
            call.reject("Pas de reconnaissance vocale sur cette tablette (installez ou activez l'appli Google).");
            return;
        }
        getActivity().runOnUiThread(() -> {
            try {
                if (reconnaissance == null) {
                    reconnaissance = SpeechRecognizer.createSpeechRecognizer(getContext());
                    reconnaissance.setRecognitionListener(new Ecoute());
                }
                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR");
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fr-FR");
                intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
                intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
                // Sans internet : utiliser le français téléchargé sur la tablette (reconnaissance hors connexion).
                if (call.getBoolean("horsLigne", false)) intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
                // Laisser le temps de compter entre deux produits.
                intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500);
                intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500);
                reconnaissance.startListening(intent);
                call.resolve();
            } catch (Exception e) {
                call.reject("Le micro ne démarre pas : " + e.getMessage());
            }
        });
    }

    @PluginMethod
    public void arreter(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            if (reconnaissance != null) {
                reconnaissance.cancel();
                reconnaissance.destroy();
                reconnaissance = null;
            }
            call.resolve();
        });
    }

    @Override
    protected void handleOnDestroy() {
        if (reconnaissance != null) reconnaissance.destroy();
        reconnaissance = null;
    }

    private static String premier(Bundle b) {
        if (b == null) return null;
        ArrayList<String> l = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return l == null || l.isEmpty() ? null : l.get(0);
    }

    private class Ecoute implements RecognitionListener {
        @Override public void onReadyForSpeech(Bundle p) {}
        @Override public void onBeginningOfSpeech() {}
        @Override public void onRmsChanged(float v) {}
        @Override public void onBufferReceived(byte[] b) {}
        @Override public void onEndOfSpeech() {}
        @Override public void onEvent(int t, Bundle p) {}

        @Override
        public void onPartialResults(Bundle b) {
            String t = premier(b);
            if (t == null) return;
            JSObject d = new JSObject();
            d.put("texte", t);
            notifyListeners("partiel", d);
        }

        @Override
        public void onResults(Bundle b) {
            JSObject d = new JSObject();
            String t = premier(b);
            d.put("texte", t == null ? "" : t);
            notifyListeners("phrase", d);
        }

        @Override
        public void onError(int code) {
            JSObject d = new JSObject();
            d.put("code", code);
            notifyListeners("erreur", d);
        }
    }
}
