package com.ivanbarajas.premiumdashboard;

import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;

public class RecommendationsActivity extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private LinearLayout recommendationsList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_recommendations);

        toolbar = findViewById(R.id.recommendationsToolbar);
        recommendationsList = findViewById(R.id.recommendationsList);
        toolbar.setNavigationOnClickListener(v -> finish());
        configureInsets();
        renderContent();
    }

    private void configureInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.recommendationsRoot), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            ViewGroup.LayoutParams toolbarParams = toolbar.getLayoutParams();
            toolbarParams.height = dp(64) + bars.top;
            toolbar.setLayoutParams(toolbarParams);
            toolbar.setPadding(toolbar.getPaddingLeft(), bars.top, toolbar.getPaddingRight(), 0);
            findViewById(R.id.recommendationsScroll).setPadding(
                    findViewById(R.id.recommendationsScroll).getPaddingLeft(),
                    findViewById(R.id.recommendationsScroll).getPaddingTop(),
                    findViewById(R.id.recommendationsScroll).getPaddingRight(),
                    dp(18) + bars.bottom
            );
            return insets;
        });
    }

    private void renderContent() {
        TextView contactText = findViewById(R.id.contactText);
        contactText.setText("Ivan Barajas Hurtado\nTelefono: 303072025\nivanbarajashurtadogmail.com");

        addRecommendation("GPS obligatorio", "Registrar coordenadas, precision, hora del dispositivo y hora del servidor en cada marcacion.");
        addRecommendation("Detector anti fake GPS", "Bloquear ubicaciones simuladas, validar proveedor de ubicacion y cruzar senales del dispositivo.");
        addRecommendation("Live camera dinamica", "Pedir acciones aleatorias como pestanear, girar la cabeza o sonreir antes de validar el rostro.");
        addRecommendation("Deteccion anti replay", "Detectar intentos desde videos, pantallas, fotos impresas o soportes que no sean una persona en vivo.");
        addRecommendation("Imagen contextual del entorno", "Guardar evidencia del entorno o punto de servicio para confirmar que la persona esta en sitio.");
        addRecommendation("Validacion en multiples pasos", "Combinar rostro, GPS, horario, puesto asignado, dispositivo autorizado y reglas de riesgo.");
        addRecommendation("Control por IP y red", "Registrar IP publica, red local y cambios sospechosos de conectividad durante la marcacion.");
        addRecommendation("NFC o QR de punto", "Exigir lectura NFC/QR fisico en el puesto para confirmar presencia en el lugar correcto.");
        addRecommendation("Auditoria y trazabilidad", "Guardar intentos fallidos, metodo usado, score facial, version de app y eventos de seguridad.");
        addRecommendation("Sincronizacion segura", "Trabajar offline con SQLite, pero sincronizar a servidor con HTTPS, tokens, cifrado y control de duplicados.");
    }

    private void addRecommendation(String title, String detail) {
        TextView item = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 0, dp(10));
        item.setLayoutParams(params);
        item.setBackgroundResource(R.drawable.bg_input);
        item.setText(title + "\n" + detail);
        item.setTextColor(getColor(R.color.text_main));
        item.setTextSize(14);
        item.setLineSpacing(dp(2), 1f);
        recommendationsList.addView(item);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
