package com.ivanbarajas.premiumdashboard;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class MainActivity extends AppCompatActivity {

    private static final String CATEGORY_ALL = "all";
    private static final String CATEGORY_OPS = "operation";
    private static final String CATEGORY_SALES = "sales";
    private static final String CATEGORY_DATA = "data";
    private static final String CATEGORY_MORE = "more";

    private MaterialToolbar toolbar;
    private BottomNavigationView bottomNav;
    private RecyclerView recyclerView;
    private TextView resultCounter;
    private TextView heroCount;
    private TextView sectionTitle;
    private TextView sectionSubtitle;

    private DashboardAdapter adapter;
    private final List<DashboardModule> allModules = new ArrayList<>();
    private String currentQuery = "";
    private String currentCategory = CATEGORY_ALL;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);

        bindViews();
        configureToolbar();
        configureData();
        configureRecycler();
        configureBottomNavigation();
        configureInsets();
        applyFilters();
    }

    private void bindViews() {
        toolbar = findViewById(R.id.toolbar);
        bottomNav = findViewById(R.id.bottomNav);
        recyclerView = findViewById(R.id.recyclerView);
        resultCounter = findViewById(R.id.resultCounter);
        heroCount = findViewById(R.id.heroCount);
        sectionTitle = findViewById(R.id.sectionTitle);
        sectionSubtitle = findViewById(R.id.sectionSubtitle);
    }

    private void configureToolbar() {
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v ->
                Toast.makeText(this, "Panel SAFETECH", Toast.LENGTH_SHORT).show()
        );
    }

    private void configureRecycler() {
        adapter = new DashboardAdapter(module -> {
            if ("mapas".equals(module.id)) {
                startActivity(new Intent(this, MapsActivity.class));
                return;
            }
            if ("usuarios".equals(module.id)) {
                startActivity(new Intent(this, UsersActivity.class));
                return;
            }
            if ("asistencia".equals(module.id)) {
                startActivity(new Intent(this, AttendanceActivity.class));
                return;
            }
            if ("recomendaciones".equals(module.id)) {
                startActivity(new Intent(this, RecommendationsActivity.class));
                return;
            }
            Toast.makeText(
                    this,
                    "Abrir: " + module.title,
                    Toast.LENGTH_SHORT
            ).show();
        });

        int spanCount = getResources().getConfiguration().smallestScreenWidthDp >= 600 ? 3 : 2;
        recyclerView.setLayoutManager(new GridLayoutManager(this, spanCount));
        recyclerView.setAdapter(adapter);
        recyclerView.setHasFixedSize(true);
        recyclerView.addItemDecoration(new GridSpacingDecoration(dp(4)));
    }

    private void configureBottomNavigation() {
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) currentCategory = CATEGORY_ALL;
            else if (id == R.id.nav_ops) currentCategory = CATEGORY_OPS;
            else if (id == R.id.nav_sales) currentCategory = CATEGORY_SALES;
            else if (id == R.id.nav_data) currentCategory = CATEGORY_DATA;
            else if (id == R.id.nav_more) currentCategory = CATEGORY_MORE;
            applyFilters();
            return true;
        });

        bottomNav.getOrCreateBadge(R.id.nav_sales).setNumber(3);
        bottomNav.getOrCreateBadge(R.id.nav_data).setNumber(3);
    }

    private void configureInsets() {
        View root = findViewById(R.id.root);
        int toolbarBaseHeight = dp(64);
        int bottomBaseHeight = dp(76);

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());

            ViewGroup.LayoutParams toolbarParams = toolbar.getLayoutParams();
            toolbarParams.height = toolbarBaseHeight + bars.top;
            toolbar.setLayoutParams(toolbarParams);
            toolbar.setPadding(toolbar.getPaddingLeft(), bars.top, toolbar.getPaddingRight(), 0);

            ViewGroup.LayoutParams navParams = bottomNav.getLayoutParams();
            navParams.height = bottomBaseHeight + bars.bottom;
            bottomNav.setLayoutParams(navParams);
            bottomNav.setPadding(0, 0, 0, bars.bottom);

            return insets;
        });
    }

    private void configureData() {
        //allModules.add(new DashboardModule("paso_empresas", "PASO Empresas", "Seguimiento y control de operaciones de seguridad", "Operacion", "Abrir modulo", CATEGORY_SALES, R.drawable.ic_sales, R.drawable.bg_card_blue));
        //allModules.add(new DashboardModule("agentes", "Agentes", "Estados, novedades y actividad en campo", "Equipo", "Monitorear", CATEGORY_OPS, R.drawable.ic_inventory, R.drawable.bg_card_green));
        //allModules.add(new DashboardModule("paso_vip", "PASO VIP", "Gestion de esquemas de proteccion y acompanamientos", "VIP", "Ver gestion", CATEGORY_SALES, R.drawable.ic_clients, R.drawable.bg_card_purple));
        //allModules.add(new DashboardModule("rondas", "Rondas y rutas", "Programacion, cumplimiento y control operativo", "Rutas", "Revisar", CATEGORY_OPS, R.drawable.ic_factory, R.drawable.bg_card_orange));
        //allModules.add(new DashboardModule("reports", "Reportes", "Indicadores, formularios y estadisticas del servicio", "KPI", "Analizar", CATEGORY_DATA, R.drawable.ic_reports, R.drawable.bg_card_cyan));
        //allModules.add(new DashboardModule("minuta", "Minuta electronica", "Registro digital de eventos, entregas y novedades", "Registro", "Consultar", CATEGORY_SALES, R.drawable.ic_payments, R.drawable.bg_card_pink));
        //allModules.add(new DashboardModule("scanner", "Captura QR", "Lectura de codigos y validacion en sitio", "QR", "Escanear", CATEGORY_OPS, R.drawable.ic_barcode, R.drawable.bg_card_slate));
        allModules.add(new DashboardModule("asistencia", "Asistencia", "Entrada y salida local validada con huella", "Huella", "Registrar", CATEGORY_OPS, R.drawable.ic_clients, R.drawable.bg_card_cyan));
        allModules.add(new DashboardModule("mapas", "Mapas", "Informacion georreferenciada de agentes, rutas y puestos", "Geo", "Ver mapa", CATEGORY_DATA, R.drawable.ic_reports, R.drawable.bg_card_orange));
        //allModules.add(new DashboardModule("bancario", "PASO Bancario", "Seguimiento de infraestructura y operacion bancaria", "Banco", "Gestionar", CATEGORY_MORE, R.drawable.ic_suppliers, R.drawable.bg_card_green));
        allModules.add(new DashboardModule("usuarios", "Usuarios", "Registro local de personal, foto y estado biometrico", "Local", "Crear usuario", CATEGORY_MORE, R.drawable.ic_clients, R.drawable.bg_card_cyan));
       // allModules.add(new DashboardModule("settings", "Administracion", "Usuarios, permisos y parametros de la plataforma", "Admin", "Ajustar", CATEGORY_MORE, R.drawable.ic_settings, R.drawable.bg_card_purple));
        allModules.add(new DashboardModule("recomendaciones", "Recomendaciones", "Buenas practicas para marcacion segura", "Seguridad", "Ver guia", CATEGORY_MORE, R.drawable.ic_reports, R.drawable.bg_card_slate));
        //allModules.add(new DashboardModule("analytics", "Analitica", "Datos historicos, mapas, tendencias y alertas", "Datos", "Explorar", CATEGORY_DATA, R.drawable.ic_reports, R.drawable.bg_card_blue));
    }

    private void applyFilters() {
        String normalizedQuery = currentQuery == null ? "" : currentQuery.trim().toLowerCase(Locale.ROOT);
        List<DashboardModule> filtered = new ArrayList<>();

        for (DashboardModule module : allModules) {
            boolean categoryMatches = CATEGORY_ALL.equals(currentCategory) || module.category.equals(currentCategory);
            boolean queryMatches = normalizedQuery.isEmpty()
                    || module.title.toLowerCase(Locale.ROOT).contains(normalizedQuery)
                    || module.subtitle.toLowerCase(Locale.ROOT).contains(normalizedQuery)
                    || module.badge.toLowerCase(Locale.ROOT).contains(normalizedQuery)
                    || module.meta.toLowerCase(Locale.ROOT).contains(normalizedQuery);

            if (categoryMatches && queryMatches) filtered.add(module);
        }

        adapter.submitList(filtered);
        resultCounter.setText(String.valueOf(filtered.size()));
        heroCount.setText(filtered.size() + " modulos visibles");
        updateSectionCopy(filtered.size());
    }

    private void updateSectionCopy(int count) {
        switch (currentCategory) {
            case CATEGORY_OPS:
                sectionTitle.setText("Operacion en campo");
                sectionSubtitle.setText("Agentes, rondas, asistencia y captura QR");
                break;
            case CATEGORY_SALES:
                sectionTitle.setText("Gestion del servicio");
                sectionSubtitle.setText("PASO Empresas, PASO VIP y minuta electronica");
                break;
            case CATEGORY_DATA:
                sectionTitle.setText("Datos e indicadores");
                sectionSubtitle.setText("Reportes, estadisticas, mapas y alertas");
                break;
            case CATEGORY_MORE:
                sectionTitle.setText("Administracion");
                sectionSubtitle.setText("PASO Bancario, usuarios y parametros");
                break;
            default:
                sectionTitle.setText("Modulos principales");
                sectionSubtitle.setText(count == allModules.size()
                        ? "Filtra por busqueda o navegacion inferior"
                        : "Resultados filtrados por busqueda");
                break;
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_top_appbar, menu);
        MenuItem searchItem = menu.findItem(R.id.action_search);
        SearchView searchView = (SearchView) searchItem.getActionView();
        if (searchView != null) {
            searchView.setQueryHint(getString(R.string.search_hint));
            searchView.setMaxWidth(Integer.MAX_VALUE);
            searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                @Override
                public boolean onQueryTextSubmit(String query) {
                    currentQuery = query == null ? "" : query;
                    applyFilters();
                    searchView.clearFocus();
                    return true;
                }

                @Override
                public boolean onQueryTextChange(String newText) {
                    currentQuery = newText == null ? "" : newText;
                    applyFilters();
                    return true;
                }
            });
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_notifications) {
            Toast.makeText(this, "No hay alertas nuevas", Toast.LENGTH_SHORT).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    static class DashboardModule {
        final String id;
        final String title;
        final String subtitle;
        final String badge;
        final String meta;
        final String category;
        final int iconRes;
        final int gradientRes;

        DashboardModule(String id, String title, String subtitle, String badge, String meta, String category, int iconRes, int gradientRes) {
            this.id = id;
            this.title = title;
            this.subtitle = subtitle;
            this.badge = badge;
            this.meta = meta;
            this.category = category;
            this.iconRes = iconRes;
            this.gradientRes = gradientRes;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof DashboardModule)) return false;
            DashboardModule other = (DashboardModule) obj;
            return iconRes == other.iconRes
                    && gradientRes == other.gradientRes
                    && Objects.equals(id, other.id)
                    && Objects.equals(title, other.title)
                    && Objects.equals(subtitle, other.subtitle)
                    && Objects.equals(badge, other.badge)
                    && Objects.equals(meta, other.meta)
                    && Objects.equals(category, other.category);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, title, subtitle, badge, meta, category, iconRes, gradientRes);
        }
    }

    static class DashboardAdapter extends RecyclerView.Adapter<DashboardAdapter.ModuleViewHolder> {
        interface OnModuleClick { void onClick(DashboardModule module); }

        private final List<DashboardModule> items = new ArrayList<>();
        private final OnModuleClick onModuleClick;

        DashboardAdapter(OnModuleClick onModuleClick) {
            this.onModuleClick = onModuleClick;
        }

        void submitList(List<DashboardModule> newItems) {
            List<DashboardModule> oldItems = new ArrayList<>(items);
            List<DashboardModule> nextItems = new ArrayList<>(newItems);

            DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() { return oldItems.size(); }

                @Override
                public int getNewListSize() { return nextItems.size(); }

                @Override
                public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    return oldItems.get(oldItemPosition).id.equals(nextItems.get(newItemPosition).id);
                }

                @Override
                public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    return oldItems.get(oldItemPosition).equals(nextItems.get(newItemPosition));
                }
            });

            items.clear();
            items.addAll(nextItems);
            diffResult.dispatchUpdatesTo(this);
        }

        @NonNull
        @Override
        public ModuleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_dashboard, parent, false);
            return new ModuleViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ModuleViewHolder holder, int position) {
            holder.bind(items.get(position), onModuleClick);
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class ModuleViewHolder extends RecyclerView.ViewHolder {
            private final MaterialCardView card;
            private final View cardContent;
            private final ImageView icon;
            private final TextView title;
            private final TextView subtitle;
            private final TextView badge;
            private final TextView meta;

            ModuleViewHolder(@NonNull View itemView) {
                super(itemView);
                card = itemView.findViewById(R.id.card);
                cardContent = itemView.findViewById(R.id.cardContent);
                icon = itemView.findViewById(R.id.icon);
                title = itemView.findViewById(R.id.title);
                subtitle = itemView.findViewById(R.id.subtitle);
                badge = itemView.findViewById(R.id.badge);
                meta = itemView.findViewById(R.id.meta);
            }

            void bind(DashboardModule module, OnModuleClick onModuleClick) {
                Context context = itemView.getContext();
                cardContent.setBackgroundResource(module.gradientRes);
                icon.setImageResource(module.iconRes);
                title.setText(module.title);
                subtitle.setText(module.subtitle);
                badge.setText(module.badge);
                meta.setText(module.meta);

                String description = module.title + ". " + module.subtitle + ". " + module.meta;
                card.setContentDescription(description);
                icon.setContentDescription("Icono de " + module.title);

                card.setOnClickListener(v -> onModuleClick.onClick(module));
                card.setOnTouchListener((view, event) -> {
                    if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                        view.animate()
                                .scaleX(0.965f)
                                .scaleY(0.965f)
                                .setDuration(120)
                                .setInterpolator(new DecelerateInterpolator())
                                .start();
                    } else if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                        view.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(160)
                                .setInterpolator(new DecelerateInterpolator())
                                .start();
                    }
                    return false;
                });
            }
        }
    }

    class GridSpacingDecoration extends RecyclerView.ItemDecoration {
        private final int spacing;

        GridSpacingDecoration(int spacing) {
            this.spacing = spacing;
        }

        @Override
        public void getItemOffsets(@NonNull android.graphics.Rect outRect, @NonNull View view, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
            outRect.left = spacing;
            outRect.right = spacing;
            outRect.top = spacing;
            outRect.bottom = spacing;
        }
    }
}
