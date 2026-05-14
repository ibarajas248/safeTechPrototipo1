package com.ivanbarajas.premiumdashboard;

import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.hardware.fingerprint.FingerprintManager;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AttendanceActivity extends AppCompatActivity {

    private static final double FACE_MATCH_THRESHOLD = 0.45d;

    private MaterialToolbar toolbar;
    private Spinner employeeSpinner;
    private TextView attendanceInfo;
    private TextView lastMatch;
    private TextView attendanceCount;
    private LinearLayout attendanceList;
    private Button checkInButton;
    private Button checkOutButton;
    private SafetechDatabase database;
    private final List<Employee> employees = new ArrayList<>();
    private AlertDialog fingerprintDialog;
    private CancellationSignal fingerprintCancellationSignal;
    private Employee pendingCameraEmployee;
    private String pendingCameraType;
    private String pendingCameraPrompts;

    private final ActivityResultLauncher<Intent> cameraLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                    clearPendingCamera();
                    return;
                }
                String embedding = result.getData().getStringExtra(LiveCameraActivity.EXTRA_EMBEDDING);
                String prompts = result.getData().getStringExtra(LiveCameraActivity.EXTRA_PROMPTS);
                if (embedding == null || embedding.trim().isEmpty() || pendingCameraEmployee == null || pendingCameraType == null) {
                    clearPendingCamera();
                    Toast.makeText(this, "No se pudo leer la foto capturada", Toast.LENGTH_LONG).show();
                    return;
                }
                pendingCameraPrompts = prompts == null ? "" : prompts;
                validateCameraMatch(embedding);
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_attendance);

        database = new SafetechDatabase(this);
        FaceEmbeddingUtil.init(this);
        bindViews();
        configureInsets();
        configureActions();
        loadEmployees();
        renderAttendance();
    }

    @Override
    protected void onStop() {
        cancelFingerprintPrompt();
        super.onStop();
    }

    private void bindViews() {
        toolbar = findViewById(R.id.attendanceToolbar);
        employeeSpinner = findViewById(R.id.employeeSpinner);
        attendanceInfo = findViewById(R.id.attendanceInfo);
        lastMatch = findViewById(R.id.lastMatch);
        attendanceCount = findViewById(R.id.attendanceCount);
        attendanceList = findViewById(R.id.attendanceList);
        checkInButton = findViewById(R.id.checkInButton);
        checkOutButton = findViewById(R.id.checkOutButton);
    }

    private void configureInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.attendanceRoot), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            ViewGroup.LayoutParams toolbarParams = toolbar.getLayoutParams();
            toolbarParams.height = dp(64) + bars.top;
            toolbar.setLayoutParams(toolbarParams);
            toolbar.setPadding(toolbar.getPaddingLeft(), bars.top, toolbar.getPaddingRight(), 0);
            findViewById(R.id.attendanceScroll).setPadding(
                    findViewById(R.id.attendanceScroll).getPaddingLeft(),
                    findViewById(R.id.attendanceScroll).getPaddingTop(),
                    findViewById(R.id.attendanceScroll).getPaddingRight(),
                    dp(18) + bars.bottom
            );
            return insets;
        });
    }

    private void configureActions() {
        toolbar.setNavigationOnClickListener(v -> finish());
        checkInButton.setOnClickListener(v -> registerAttendance("Entrada"));
        checkOutButton.setOnClickListener(v -> registerAttendance("Salida"));
        employeeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, android.view.View view, int position, long id) {
                updateSelectedEmployeeInfo();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void loadEmployees() {
        employees.clear();
        SQLiteDatabase db = database.getReadableDatabase();
        Cursor cursor = db.query(
                "users",
                new String[]{"id", "name", "document", "role", "fingerprint_status", "face_embedding"},
                null,
                null,
                null,
                null,
                "name ASC"
        );
        while (cursor.moveToNext()) {
            employees.add(new Employee(
                    cursor.getLong(0),
                    cursor.getString(1),
                    cursor.getString(2),
                    cursor.getString(3),
                    cursor.getString(4),
                    cursor.getString(5)
            ));
        }
        cursor.close();

        List<String> names = new ArrayList<>();
        if (employees.isEmpty()) {
            names.add("No hay usuarios registrados");
        } else {
            for (Employee employee : employees) {
                names.add(employee.name + " - " + employee.document);
            }
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        employeeSpinner.setAdapter(adapter);
        boolean hasEmployees = !employees.isEmpty();
        employeeSpinner.setEnabled(hasEmployees);
        checkInButton.setEnabled(hasEmployees);
        checkOutButton.setEnabled(hasEmployees);
        updateSelectedEmployeeInfo();
    }

    private void updateSelectedEmployeeInfo() {
        Employee employee = selectedEmployee();
        if (employee == null) {
            attendanceInfo.setText("Primero crea usuarios en el modulo Usuarios.");
            lastMatch.setText("Sin empleado seleccionado.");
            return;
        }
        attendanceInfo.setText("Empleado seleccionado: " + employee.name + " | Documento: " + employee.document);
        lastMatch.setText("Pendiente de validacion biometrica para " + employee.name + ".");
    }

    private void registerAttendance(String type) {
        Employee employee = selectedEmployee();
        if (employee == null) {
            Toast.makeText(this, "No hay empleados disponibles", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Metodo de validacion")
                .setItems(new CharSequence[]{"Huella", "Live camera"}, (dialog, which) -> {
                    if (which == 0) {
                        requestFingerprintMatch(employee, () -> insertAttendance(employee, type, "Huella del telefono"));
                    } else {
                        requestLiveCameraMatch(employee, type);
                    }
                })
                .show();
    }

    private void insertAttendance(Employee employee, String type, String verifiedBy) {
        SQLiteDatabase db = database.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("user_id", employee.id);
        values.put("type", type);
        values.put("verified_by", verifiedBy);
        long id = db.insert("attendance", null, values);
        if (id == -1) {
            Toast.makeText(this, "No se pudo registrar asistencia", Toast.LENGTH_LONG).show();
            return;
        }
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(new Date());
        lastMatch.setText("Empleado reconocido: " + employee.name + "\n" + type + " registrada: " + now);
        Toast.makeText(this, type + " registrada", Toast.LENGTH_SHORT).show();
        renderAttendance();
    }

    private void requestLiveCameraMatch(Employee employee, String type) {
        if (employee.faceEmbedding == null || employee.faceEmbedding.trim().isEmpty()) {
            Toast.makeText(this, "Este usuario no tiene embedding facial guardado", Toast.LENGTH_LONG).show();
            return;
        }

        pendingCameraEmployee = employee;
        pendingCameraType = type;
        pendingCameraPrompts = "";
        cameraLauncher.launch(new Intent(this, LiveCameraActivity.class));
    }

    private void validateCameraMatch(String capturedEmbedding) {
        double score = FaceEmbeddingUtil.similarity(pendingCameraEmployee.faceEmbedding, capturedEmbedding);
        Employee employee = pendingCameraEmployee;
        String type = pendingCameraType;
        String prompts = pendingCameraPrompts;
        clearPendingCamera();

        if (score >= FACE_MATCH_THRESHOLD) {
            insertAttendance(employee, type, "Live camera score " + String.format(Locale.ROOT, "%.2f", score));
            lastMatch.setText("Empleado reconocido: " + employee.name + "\nLive camera OK | " + prompts);
            return;
        }

        lastMatch.setText("Live camera rechazada. Score: " + String.format(Locale.ROOT, "%.2f", score));
        Toast.makeText(this, "La foto no coincide con el usuario seleccionado", Toast.LENGTH_LONG).show();
    }

    private void requestFingerprintMatch(Employee employee, Runnable onMatched) {
        FingerprintManager fingerprintManager = getSystemService(FingerprintManager.class);
        if (fingerprintManager == null || !fingerprintManager.isHardwareDetected()) {
            Toast.makeText(this, "Este telefono no tiene lector de huella disponible", Toast.LENGTH_LONG).show();
            return;
        }
        if (!fingerprintManager.hasEnrolledFingerprints()) {
            Toast.makeText(this, "Primero registra una huella en los ajustes del telefono", Toast.LENGTH_LONG).show();
            return;
        }

        fingerprintCancellationSignal = new CancellationSignal();
        fingerprintDialog = new AlertDialog.Builder(this)
                .setTitle("Validar asistencia")
                .setMessage("Coloca la huella para validar a " + employee.name + ".")
                .setNegativeButton("Cancelar", (dialog, which) -> cancelFingerprintPrompt())
                .create();
        fingerprintDialog.setOnDismissListener(dialog -> cancelFingerprintPrompt());
        fingerprintDialog.show();

        fingerprintManager.authenticate(
                null,
                fingerprintCancellationSignal,
                0,
                new FingerprintManager.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(FingerprintManager.AuthenticationResult result) {
                        runOnUiThread(() -> {
                            dismissFingerprintDialog();
                            onMatched.run();
                        });
                    }

                    @Override
                    public void onAuthenticationFailed() {
                        runOnUiThread(() -> Toast.makeText(AttendanceActivity.this, "Huella no coincide", Toast.LENGTH_SHORT).show());
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, CharSequence errString) {
                        runOnUiThread(() -> {
                            dismissFingerprintDialog();
                            if (errorCode != FingerprintManager.FINGERPRINT_ERROR_CANCELED) {
                                Toast.makeText(AttendanceActivity.this, errString, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                },
                null
        );
    }

    private void renderAttendance() {
        attendanceList.removeAllViews();
        SQLiteDatabase db = database.getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT users.name, users.document, attendance.type, datetime(attendance.created_at, 'unixepoch', 'localtime'), attendance.verified_by "
                        + "FROM attendance INNER JOIN users ON users.id = attendance.user_id "
                        + "ORDER BY attendance.created_at DESC LIMIT 20",
                null
        );

        attendanceCount.setText("Registros recientes: " + cursor.getCount());
        if (cursor.getCount() == 0) {
            attendanceList.addView(itemText("Aun no hay registros de asistencia."));
            cursor.close();
            return;
        }

        while (cursor.moveToNext()) {
            String text = cursor.getString(2) + " | " + cursor.getString(3) + "\n"
                    + cursor.getString(0) + " - " + cursor.getString(1) + "\n"
                    + "Validacion: " + cursor.getString(4);
            attendanceList.addView(itemText(text));
        }
        cursor.close();
    }

    private Employee selectedEmployee() {
        int position = employeeSpinner.getSelectedItemPosition();
        if (position < 0 || position >= employees.size()) return null;
        return employees.get(position);
    }

    private void cancelFingerprintPrompt() {
        if (fingerprintCancellationSignal != null && !fingerprintCancellationSignal.isCanceled()) {
            fingerprintCancellationSignal.cancel();
        }
        fingerprintCancellationSignal = null;
    }

    private void dismissFingerprintDialog() {
        AlertDialog dialog = fingerprintDialog;
        fingerprintDialog = null;
        if (dialog != null && dialog.isShowing()) {
            dialog.setOnDismissListener(null);
            dialog.dismiss();
        }
        fingerprintCancellationSignal = null;
    }

    private void clearPendingCamera() {
        pendingCameraEmployee = null;
        pendingCameraType = null;
        pendingCameraPrompts = null;
    }

    private TextView itemText(String text) {
        TextView view = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 0, dp(8));
        view.setLayoutParams(params);
        view.setBackgroundResource(R.drawable.bg_input);
        view.setText(text);
        view.setTextColor(getColor(R.color.text_main));
        view.setTextSize(14);
        view.setLineSpacing(dp(2), 1f);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static class Employee {
        final long id;
        final String name;
        final String document;
        final String role;
        final String fingerprintStatus;
        final String faceEmbedding;

        Employee(long id, String name, String document, String role, String fingerprintStatus, String faceEmbedding) {
            this.id = id;
            this.name = name;
            this.document = document;
            this.role = role;
            this.fingerprintStatus = fingerprintStatus;
            this.faceEmbedding = faceEmbedding;
        }
    }
}
