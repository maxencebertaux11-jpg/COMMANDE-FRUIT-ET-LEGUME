package fr.commandefel.app;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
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
    }
}
