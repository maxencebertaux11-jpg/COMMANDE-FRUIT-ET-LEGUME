package fr.commandefel.app;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Vue B to Bio native (à droite de l'appli à l'étape 3).
        registerPlugin(BtoBioPlugin.class);
        // Dictée du stock (reconnaissance vocale d'Android).
        registerPlugin(DicteePlugin.class);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        pleinEcran();
    }

    /** Plein écran : barres d'état et de navigation cachées ; un glissement depuis le bord les fait réapparaître un instant. */
    private void pleinEcran() {
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        c.hide(WindowInsetsCompat.Type.systemBars());
    }

    @Override
    public void onWindowFocusChanged(boolean aLeFocus) {
        super.onWindowFocusChanged(aLeFocus);
        // Après un clavier, une alerte ou un retour dans l'appli, Android peut réafficher les barres : on les recache.
        if (aLeFocus) pleinEcran();
    }
}
