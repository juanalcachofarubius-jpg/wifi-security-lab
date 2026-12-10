package com.example.wifisecuritylab;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int REQUEST_WIFI_PERMISSIONS = 41;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private WifiManager wifiManager;
    private TextView networkStatus;
    private TextView networkList;
    private TextView bruteResult;
    private EditText targetInput;
    private Spinner charsetSpinner;
    private Button testButton;

    private final String[] charsetLabels = {
            "Números (0-9) · hasta 4 caracteres",
            "Minúsculas (a-z) · hasta 4 caracteres",
            "Números + minúsculas · hasta 4 caracteres",
            "Mayúsculas + minúsculas + números + símbolos · hasta 3 caracteres"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        wifiManager = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        buildInterface();
    }

    private void buildInterface() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(20), dp(18), dp(28));
        page.setBackgroundColor(Color.rgb(13, 19, 30));
        scroll.addView(page);
        setContentView(scroll);

        TextView title = text("WiFi Security Lab", 27, Color.WHITE, true);
        page.addView(title);
        TextView subtitle = text("Escáner de redes y laboratorio académico local", 14, Color.rgb(184, 197, 214), false);
        addView(page, subtitle, 0, 8);

        addSection(page, "1. Escáner de redes WiFi");
        TextView note = text("Consulta redes cercanas visibles para Android. No obtiene ni intenta adivinar sus contraseñas.", 13, Color.rgb(184, 197, 214), false);
        addView(page, note, 0, 8);

        Button scanButton = button("Solicitar permisos y escanear");
        page.addView(scanButton);
        scanButton.setOnClickListener(v -> requestWifiPermissions());

        Button settingsButton = button("Abrir ajustes WiFi");
        addView(page, settingsButton, 0, 8);
        settingsButton.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)));

        networkStatus = text("Todavía no se realizó un escaneo.", 13, Color.rgb(255, 211, 120), false);
        addView(page, networkStatus, 0, 12);
        networkList = text("Las redes detectadas aparecerán aquí.", 13, Color.WHITE, false);
        networkList.setPadding(dp(12), dp(12), dp(12), dp(12));
        networkList.setBackgroundColor(Color.rgb(27, 38, 54));
        addView(page, networkList, 0, 8);

        addSection(page, "2. Laboratorio de fuerza bruta local");
        TextView localNote = text("Esta demostración compara combinaciones con una contraseña de prueba introducida aquí. No se conecta a ninguna red WiFi.", 13, Color.rgb(184, 197, 214), false);
        addView(page, localNote, 0, 8);

        targetInput = new EditText(this);
        targetInput.setSingleLine(true);
        targetInput.setTextColor(Color.WHITE);
        targetInput.setHintTextColor(Color.rgb(160, 172, 190));
        targetInput.setHint("Contraseña de prueba (ej.: 42a)");
        targetInput.setTextSize(15);
        targetInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        targetInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(90, 160, 230)));
        addView(page, targetInput, 0, 8);

        charsetSpinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, charsetLabels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        charsetSpinner.setAdapter(adapter);
        addView(page, charsetSpinner, 0, 8);

        testButton = button("Ejecutar prueba local");
        addView(page, testButton, 0, 10);
        testButton.setOnClickListener(v -> runLocalBruteForce());

        bruteResult = text("Esperando una prueba local.", 14, Color.rgb(184, 235, 198), false);
        bruteResult.setPadding(dp(12), dp(12), dp(12), dp(12));
        bruteResult.setBackgroundColor(Color.rgb(27, 48, 41));
        addView(page, bruteResult, 0, 8);

        TextView footer = text("Uso académico. Respeta la autorización del propietario de cualquier red.", 12, Color.rgb(150, 164, 184), false);
        addView(page, footer, 0, 20);
    }

    private void requestWifiPermissions() {
        List<String> missing = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.NEARBY_WIFI_DEVICES);
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }

        if (missing.isEmpty()) {
            scanNetworks();
        } else {
            requestPermissions(missing.toArray(new String[0]), REQUEST_WIFI_PERMISSIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_WIFI_PERMISSIONS) {
            boolean granted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) granted = false;
            }
            if (granted) {
                scanNetworks();
            } else {
                networkStatus.setText("Permisos no concedidos. Autoriza los permisos solicitados para intentar escanear.");
            }
        }
    }

    private void scanNetworks() {
        if (wifiManager == null) {
            networkStatus.setText("Este dispositivo no informa un servicio WiFi compatible.");
            return;
        }
        if (!wifiManager.isWifiEnabled()) {
            networkStatus.setText("El WiFi está apagado. Actívalo desde los ajustes del teléfono.");
            return;
        }

        networkStatus.setText("Solicitando escaneo… Android puede limitar la frecuencia de actualización.");
        boolean scanStarted = false;
        try {
            scanStarted = wifiManager.startScan();
        } catch (SecurityException e) {
            networkStatus.setText("Android bloqueó el escaneo por permisos. Revisa los permisos de ubicación y dispositivos cercanos.");
            return;
        }

        try {
            List<ScanResult> results = wifiManager.getScanResults();
            if (results == null || results.isEmpty()) {
                networkStatus.setText(scanStarted
                        ? "Escaneo solicitado, pero no hay resultados disponibles todavía. Intenta de nuevo en unos segundos."
                        : "Android limitó el escaneo o no hay resultados nuevos. Intenta más tarde.");
                networkList.setText("No se recibieron redes. Comprueba que la ubicación del teléfono esté activada y vuelve a intentar.");
                return;
            }

            Collections.sort(results, new Comparator<ScanResult>() {
                @Override
                public int compare(ScanResult a, ScanResult b) {
                    return Integer.compare(b.level, a.level);
                }
            });

            StringBuilder output = new StringBuilder();
            int count = Math.min(results.size(), 40);
            for (int i = 0; i < count; i++) {
                ScanResult item = results.get(i);
                String ssid = item.SSID == null || item.SSID.trim().isEmpty() ? "(SSID oculto)" : item.SSID;
                output.append(i + 1).append(". ").append(ssid).append("\n");
                output.append("   Señal: ").append(item.level).append(" dBm");
                output.append(" · Frecuencia: ").append(item.frequency).append(" MHz\n");
                output.append("   Seguridad anunciada: ").append(item.capabilities == null ? "No disponible" : item.capabilities).append("\n");
                output.append("   BSSID: ").append(item.BSSID == null ? "No disponible" : item.BSSID).append("\n\n");
            }
            networkStatus.setText("Redes visibles: " + results.size() + ". Se muestran hasta 40.");
            networkList.setText(output.toString());
        } catch (SecurityException e) {
            networkStatus.setText("No se pudieron leer los resultados. Revisa los permisos del sistema.");
        }
    }

    private void runLocalBruteForce() {
        final String target = targetInput.getText().toString();
        if (target.isEmpty()) {
            bruteResult.setText("Escribe primero una contraseña de prueba.");
            return;
        }

        final int choice = charsetSpinner.getSelectedItemPosition();
        final String alphabet;
        final int maxLength;
        switch (choice) {
            case 0:
                alphabet = "0123456789";
                maxLength = 4;
                break;
            case 1:
                alphabet = "abcdefghijklmnopqrstuvwxyz";
                maxLength = 4;
                break;
            case 2:
                alphabet = "0123456789abcdefghijklmnopqrstuvwxyz";
                maxLength = 4;
                break;
            default:
                alphabet = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!@#$%&*?";
                maxLength = 3;
                break;
        }

        if (target.length() > maxLength) {
            bruteResult.setText("Para esta opción, la longitud máxima de la prueba es " + maxLength + " caracteres.");
            return;
        }
        for (int i = 0; i < target.length(); i++) {
            if (alphabet.indexOf(target.charAt(i)) < 0) {
                bruteResult.setText("La contraseña contiene caracteres que no están en el conjunto elegido. Cambia el conjunto e inténtalo de nuevo.");
                return;
            }
        }

        testButton.setEnabled(false);
        bruteResult.setText("Ejecutando búsqueda exhaustiva local…");
        executor.execute(() -> {
            long start = System.nanoTime();
            long attempts = 0;
            String found = null;

            for (int length = 1; length <= target.length() && found == null; length++) {
                long combinations = 1;
                for (int i = 0; i < length; i++) combinations *= alphabet.length();

                for (long index = 0; index < combinations; index++) {
                    String candidate = candidateAt(index, length, alphabet);
                    attempts++;
                    if (candidate.equals(target)) {
                        found = candidate;
                        break;
                    }
                }
            }

            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
            final long finalAttempts = attempts;
            final String finalFound = found;
            final long finalElapsed = elapsedMs;
            mainHandler.post(() -> {
                testButton.setEnabled(true);
                if (finalFound != null) {
                    bruteResult.setText("Coincidencia encontrada en el laboratorio local: " + finalFound
                            + "\nIntentos: " + String.format(Locale.getDefault(), "%,d", finalAttempts)
                            + "\nTiempo: " + finalElapsed + " ms");
                } else {
                    bruteResult.setText("No se encontró coincidencia. Intentos: " + finalAttempts
                            + " · Tiempo: " + finalElapsed + " ms");
                }
            });
        });
    }

    private String candidateAt(long value, int length, String alphabet) {
        char[] candidate = new char[length];
        int base = alphabet.length();
        for (int i = length - 1; i >= 0; i--) {
            candidate[i] = alphabet.charAt((int) (value % base));
            value /= base;
        }
        return new String(candidate);
    }

    private void addSection(LinearLayout parent, String label) {
        TextView section = text(label, 19, Color.rgb(112, 190, 255), true);
        addView(parent, section, 0, 20);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        return button;
    }

    private void addView(LinearLayout parent, View view, int top, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = dp(top);
        params.bottomMargin = dp(bottom);
        parent.addView(view, params);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
