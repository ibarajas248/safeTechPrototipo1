package com.ivanbarajas.premiumdashboard;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MapsActivity extends AppCompatActivity {

    private static final String API_BASE = "https://api-colombia.com/api/v1";
    private static final String NOMINATIM_BASE = "https://nominatim.openstreetmap.org/search";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Department> departments = new ArrayList<>();
    private final List<Municipality> currentMunicipalities = new ArrayList<>();

    private MaterialToolbar toolbar;
    private Spinner departmentSpinner;
    private Spinner municipalitySpinner;
    private TextView mapSummary;
    private WebView mapWebView;
    private boolean updatingMunicipalities;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_maps);

        bindViews();
        configureInsets();
        configureToolbar();
        configureMap();
        configureSelectors();
        loadDepartments();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void bindViews() {
        toolbar = findViewById(R.id.mapsToolbar);
        departmentSpinner = findViewById(R.id.departmentSpinner);
        municipalitySpinner = findViewById(R.id.municipalitySpinner);
        mapSummary = findViewById(R.id.mapSummary);
        mapWebView = findViewById(R.id.mapWebView);
    }

    private void configureInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.mapsRoot), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            ViewGroup.LayoutParams toolbarParams = toolbar.getLayoutParams();
            toolbarParams.height = dp(64) + bars.top;
            toolbar.setLayoutParams(toolbarParams);
            toolbar.setPadding(toolbar.getPaddingLeft(), bars.top, toolbar.getPaddingRight(), 0);
            mapWebView.setPadding(0, 0, 0, bars.bottom);
            return insets;
        });
    }

    private void configureToolbar() {
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void configureMap() {
        WebSettings settings = mapWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        mapWebView.addJavascriptInterface(new MapBridge(), "SAFETECH");
        mapWebView.loadDataWithBaseURL("https://safetech.local/", loadingHtml("Cargando mapa..."), "text/html", "UTF-8", null);
    }

    private void configureSelectors() {
        departmentSpinner.setEnabled(false);
        municipalitySpinner.setEnabled(false);

        departmentSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, android.view.View view, int position, long id) {
                if (position >= 0 && position < departments.size()) {
                    loadMunicipalities(departments.get(position));
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        municipalitySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, android.view.View view, int position, long id) {
                if (updatingMunicipalities) return;
                if (position >= 0 && position < currentMunicipalities.size()) {
                    Department department = departments.get(departmentSpinner.getSelectedItemPosition());
                    renderMunicipality(department, currentMunicipalities.get(position));
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void loadDepartments() {
        mapSummary.setText("Cargando departamentos desde API Colombia...");
        executor.execute(() -> {
            try {
                JSONArray array = new JSONArray(get(API_BASE + "/Department?sortBy=name&sortDirection=asc"));
                List<Department> loaded = new ArrayList<>();
                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.getJSONObject(i);
                    loaded.add(new Department(item.getInt("id"), item.optString("name", "Departamento")));
                }
                runOnUiThread(() -> {
                    departments.clear();
                    departments.addAll(loaded);
                    departmentSpinner.setAdapter(simpleAdapter(departmentNames()));
                    departmentSpinner.setEnabled(true);
                    municipalitySpinner.setEnabled(true);
                    if (!departments.isEmpty()) departmentSpinner.setSelection(0);
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    mapSummary.setText("No fue posible cargar departamentos.");
                    Toast.makeText(this, "Error consultando API Colombia", Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void loadMunicipalities(Department department) {
        updatingMunicipalities = true;
        currentMunicipalities.clear();
        municipalitySpinner.setAdapter(simpleAdapter(listOf("Cargando municipios...")));
        mapSummary.setText("Cargando municipios de " + department.name + "...");

        executor.execute(() -> {
            try {
                String url = API_BASE + "/Department/" + department.id + "/cities?sortBy=name&sortDirection=asc";
                JSONArray array = new JSONArray(get(url));
                List<Municipality> loaded = new ArrayList<>();
                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.getJSONObject(i);
                    loaded.add(new Municipality(
                            item.getInt("id"),
                            item.optString("name", "Municipio"),
                            item.optString("description", ""),
                            item.optInt("population", 0),
                            item.optInt("surface", 0),
                            item.optString("postalCode", "")
                    ));
                }
                runOnUiThread(() -> {
                    currentMunicipalities.clear();
                    currentMunicipalities.addAll(loaded);
                    municipalitySpinner.setAdapter(simpleAdapter(municipalityNames()));
                    updatingMunicipalities = false;
                    if (!currentMunicipalities.isEmpty()) {
                        municipalitySpinner.setSelection(0);
                        renderMunicipality(department, currentMunicipalities.get(0));
                    }
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    updatingMunicipalities = false;
                    mapSummary.setText("No fue posible cargar municipios de " + department.name + ".");
                    Toast.makeText(this, "Error cargando municipios", Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void renderMunicipality(Department department, Municipality municipality) {
        mapSummary.setText("Buscando georreferencia de " + municipality.name + ", " + department.name + "...");
        mapWebView.loadDataWithBaseURL("https://safetech.local/", loadingHtml("Ubicando municipio..."), "text/html", "UTF-8", null);

        executor.execute(() -> {
            GeoResult geo = findGeo(department, municipality);
            List<ActivityPoint> activities = buildActivities(municipality, geo.center);
            String html = buildMapHtml(department, municipality, geo, activities);
            runOnUiThread(() -> {
                mapSummary.setText(String.format(
                        Locale.ROOT,
                        "%s, %s - %d actividades georreferenciadas",
                        municipality.name,
                        department.name,
                        activities.size()
                ));
                mapWebView.loadDataWithBaseURL("https://safetech.local/", html, "text/html", "UTF-8", null);
            });
        });
    }

    private GeoResult findGeo(Department department, Municipality municipality) {
        try {
            String query = URLEncoder.encode(municipality.name + ", " + department.name + ", Colombia", StandardCharsets.UTF_8.name());
            String url = NOMINATIM_BASE + "?format=json&limit=1&polygon_geojson=1&q=" + query;
            JSONArray array = new JSONArray(get(url));
            if (array.length() > 0) {
                JSONObject item = array.getJSONObject(0);
                double lat = Double.parseDouble(item.optString("lat", "4.5709"));
                double lng = Double.parseDouble(item.optString("lon", "-74.2973"));
                String geoJson = item.has("geojson") ? item.getJSONObject("geojson").toString() : "";
                return new GeoResult(new LatLng(lat, lng), geoJson);
            }
        } catch (Exception ignored) {
        }
        return new GeoResult(defaultCenter(department), "");
    }

    private List<ActivityPoint> buildActivities(Municipality municipality, LatLng center) {
        List<ActivityPoint> points = new ArrayList<>();
        points.add(activity("Puesto principal", center.lat + 0.010, center.lng - 0.008, "Agente activo", "Control de acceso, minuta y registro de novedades."));
        points.add(activity("Ruta operativa", center.lat - 0.012, center.lng + 0.012, "Ronda programada", "Recorrido con evidencia georreferenciada y control QR."));
        points.add(activity("Punto de supervision", center.lat + 0.002, center.lng + 0.018, "Supervisor", "Validacion de servicio en " + municipality.name + "."));
        return points;
    }

    private String buildMapHtml(Department department, Municipality municipality, GeoResult geo, List<ActivityPoint> activities) {
        String areaScript = geo.geoJson.isEmpty()
                ? "var area=L.polygon(" + fallbackPolygon(geo.center) + ",{fillColor:'orange',color:'red',weight:3,fillOpacity:0.25}).addTo(map);map.fitBounds(area.getBounds());"
                : "var area=L.geoJSON(" + geo.geoJson + ",{style:function(){return{fillColor:'orange',color:'red',weight:3,fillOpacity:0.25};}}).addTo(map);map.fitBounds(area.getBounds());";

        StringBuilder markers = new StringBuilder();
        for (ActivityPoint point : activities) {
            markers.append("L.marker([")
                    .append(point.lat)
                    .append(',')
                    .append(point.lng)
                    .append("]).addTo(map).bindPopup('<b>")
                    .append(js(point.title))
                    .append("</b><br>")
                    .append(js(point.status))
                    .append("').on('click',function(){SAFETECH.showActivity('")
                    .append(js(point.title))
                    .append("','")
                    .append(js(point.status + " - " + point.detail))
                    .append("');});\n");
        }

        return "<!doctype html><html><head>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1.0, maximum-scale=1.0'>"
                + "<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'>"
                + "<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>"
                + "<style>html,body,#map{height:100%;margin:0}.leaflet-popup-content{font-family:sans-serif}</style>"
                + "</head><body><div id='map'></div><script>"
                + "var map=L.map('map').setView([" + geo.center.lat + "," + geo.center.lng + "],12);"
                + "L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'OpenStreetMap'}).addTo(map);"
                + areaScript
                + "area.bindTooltip('Municipio de " + js(municipality.name) + " - " + js(department.name) + "');"
                + markers
                + "</script></body></html>";
    }

    private String loadingHtml(String text) {
        return "<!doctype html><html><body style='margin:0;height:100vh;display:flex;align-items:center;justify-content:center;font-family:sans-serif;color:#667085;background:#fff;'>"
                + text
                + "</body></html>";
    }

    private String get(String urlText) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlText).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("User-Agent", "SAFETECH-Demo-Android/1.0");

        int status = connection.getResponseCode();
        if (status < 200 || status >= 300) throw new IllegalStateException("HTTP " + status);

        BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder builder = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) builder.append(line);
        reader.close();
        connection.disconnect();
        return builder.toString();
    }

    private ArrayAdapter<String> simpleAdapter(List<String> values) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    private List<String> departmentNames() {
        List<String> names = new ArrayList<>();
        for (Department department : departments) names.add(department.name);
        return names;
    }

    private List<String> municipalityNames() {
        List<String> names = new ArrayList<>();
        for (Municipality municipality : currentMunicipalities) names.add(municipality.name);
        return names;
    }

    private List<String> listOf(String value) {
        List<String> values = new ArrayList<>();
        values.add(value);
        return values;
    }

    private LatLng defaultCenter(Department department) {
        String name = department.name.toLowerCase(Locale.ROOT);
        if (name.contains("antioquia")) return new LatLng(6.244, -75.574);
        if (name.contains("boyaca")) return new LatLng(5.535, -73.367);
        if (name.contains("santander")) return new LatLng(7.113, -73.120);
        if (name.contains("bogot")) return new LatLng(4.711, -74.072);
        if (name.contains("valle")) return new LatLng(3.451, -76.532);
        if (name.contains("atlantico")) return new LatLng(10.968, -74.781);
        return new LatLng(4.5709, -74.2973);
    }

    private String fallbackPolygon(LatLng center) {
        double delta = 0.045;
        return "["
                + "[" + (center.lat + delta) + "," + (center.lng - delta) + "],"
                + "[" + (center.lat + delta) + "," + (center.lng + delta) + "],"
                + "[" + (center.lat - delta) + "," + (center.lng + delta) + "],"
                + "[" + (center.lat - delta) + "," + (center.lng - delta) + "]"
                + "]";
    }

    private String js(String value) {
        return value.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", " ");
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private ActivityPoint activity(String title, double lat, double lng, String status, String detail) {
        return new ActivityPoint(title, lat, lng, status, detail);
    }

    private class MapBridge {
        @JavascriptInterface
        public void showActivity(String title, String detail) {
            runOnUiThread(() -> new AlertDialog.Builder(MapsActivity.this)
                    .setTitle(title)
                    .setMessage(detail)
                    .setPositiveButton("Cerrar", null)
                    .show());
        }
    }

    private static class Department {
        final int id;
        final String name;

        Department(int id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private static class Municipality {
        final int id;
        final String name;
        final String description;
        final int population;
        final int surface;
        final String postalCode;

        Municipality(int id, String name, String description, int population, int surface, String postalCode) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.population = population;
            this.surface = surface;
            this.postalCode = postalCode;
        }
    }

    private static class GeoResult {
        final LatLng center;
        final String geoJson;

        GeoResult(LatLng center, String geoJson) {
            this.center = center;
            this.geoJson = geoJson == null ? "" : geoJson;
        }
    }

    private static class LatLng {
        final double lat;
        final double lng;

        LatLng(double lat, double lng) {
            this.lat = lat;
            this.lng = lng;
        }
    }

    private static class ActivityPoint {
        final String title;
        final double lat;
        final double lng;
        final String status;
        final String detail;

        ActivityPoint(String title, double lat, double lng, String status, String detail) {
            this.title = title;
            this.lat = lat;
            this.lng = lng;
            this.status = status;
            this.detail = detail;
        }
    }
}
