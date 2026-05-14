# Estructura tecnica

La plantilla esta adaptada como dashboard principal para el demo de SAFETECH:

```text
MainActivity
├── Toolbar + SearchView
├── Hero card superior
├── RecyclerView GridLayoutManager(2)
│   └── DashboardAdapter interno
└── BottomNavigationView
```

El adaptador esta dentro de `MainActivity.java` para mantener el proyecto compacto mientras lo usas como demo inicial.
