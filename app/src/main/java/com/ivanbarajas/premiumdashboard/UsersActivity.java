package com.ivanbarajas.premiumdashboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.BitmapFactory;
import android.hardware.fingerprint.FingerprintManager;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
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

import java.util.ArrayList;
import java.util.List;

public class UsersActivity extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private ImageView photoPreview;
    private Button photoButton;
    private Button saveButton;
    private EditText nameInput;
    private EditText documentInput;
    private EditText phoneInput;
    private EditText emailInput;
    private EditText roleInput;
    private Switch fingerprintSwitch;
    private TextView userCount;
    private LinearLayout usersList;
    private SafetechDatabase database;
    private String selectedPhotoPath = "";
    private String selectedFaceEmbedding = "";
    private AlertDialog fingerprintDialog;
    private CancellationSignal fingerprintCancellationSignal;

    private final ActivityResultLauncher<Intent> photoPicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) return;
                String embedding = result.getData().getStringExtra(LiveCameraActivity.EXTRA_EMBEDDING);
                String imagePath = result.getData().getStringExtra(LiveCameraActivity.EXTRA_IMAGE_PATH);
                if (embedding == null || embedding.trim().isEmpty() || imagePath == null || imagePath.trim().isEmpty()) {
                    Toast.makeText(this, "No se pudo procesar la foto capturada", Toast.LENGTH_LONG).show();
                    return;
                }
                selectedPhotoPath = imagePath;
                selectedFaceEmbedding = embedding;
                photoPreview.setPadding(0, 0, 0, 0);
                photoPreview.setImageBitmap(BitmapFactory.decodeFile(imagePath));
                Toast.makeText(this, "Foto capturada", Toast.LENGTH_SHORT).show();
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_users);

        database = new SafetechDatabase(this);
        FaceEmbeddingUtil.init(this);
        bindViews();
        configureInsets();
        configureActions();
        renderUsers();
    }

    @Override
    protected void onStop() {
        cancelFingerprintPrompt();
        super.onStop();
    }

    private void bindViews() {
        toolbar = findViewById(R.id.usersToolbar);
        photoPreview = findViewById(R.id.photoPreview);
        photoButton = findViewById(R.id.photoButton);
        saveButton = findViewById(R.id.saveButton);
        nameInput = findViewById(R.id.nameInput);
        documentInput = findViewById(R.id.documentInput);
        phoneInput = findViewById(R.id.phoneInput);
        emailInput = findViewById(R.id.emailInput);
        roleInput = findViewById(R.id.roleInput);
        fingerprintSwitch = findViewById(R.id.fingerprintSwitch);
        userCount = findViewById(R.id.userCount);
        usersList = findViewById(R.id.usersList);
    }

    private void configureInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.usersRoot), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            ViewGroup.LayoutParams toolbarParams = toolbar.getLayoutParams();
            toolbarParams.height = dp(64) + bars.top;
            toolbar.setLayoutParams(toolbarParams);
            toolbar.setPadding(toolbar.getPaddingLeft(), bars.top, toolbar.getPaddingRight(), 0);
            findViewById(R.id.usersScroll).setPadding(
                    findViewById(R.id.usersScroll).getPaddingLeft(),
                    findViewById(R.id.usersScroll).getPaddingTop(),
                    findViewById(R.id.usersScroll).getPaddingRight(),
                    dp(18) + bars.bottom
            );
            return insets;
        });
    }

    private void configureActions() {
        toolbar.setNavigationOnClickListener(v -> finish());
        photoButton.setOnClickListener(v -> openPhotoPicker());
        saveButton.setOnClickListener(v -> saveUser());
    }

    private void openPhotoPicker() {
        photoPicker.launch(new Intent(this, SimpleFaceCaptureActivity.class));
    }

    private void saveUser() {
        String name = text(nameInput);
        String document = text(documentInput);
        if (name.isEmpty()) {
            nameInput.setError("Requerido");
            return;
        }
        if (document.isEmpty()) {
            documentInput.setError("Requerido");
            return;
        }
        if (selectedPhotoPath.isEmpty() || selectedFaceEmbedding.isEmpty()) {
            Toast.makeText(this, "La foto tomada con camara es obligatoria para validar por live camera", Toast.LENGTH_LONG).show();
            return;
        }

        requestFingerprintMatch(() -> insertUser(
                name,
                document,
                text(phoneInput),
                text(emailInput),
                text(roleInput),
                selectedPhotoPath,
                selectedFaceEmbedding
        ));
    }

    private void insertUser(String name, String document, String phone, String email, String role, String photoUri, String faceEmbedding) {
        SQLiteDatabase db = database.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("name", name);
        values.put("document", document);
        values.put("phone", phone);
        values.put("email", email);
        values.put("role", role);
        values.put("photo_uri", photoUri);
        values.put("face_embedding", faceEmbedding);
        values.put("fingerprint_status", "Verificada en este telefono");
        long id = db.insert("users", null, values);

        if (id == -1) {
            Toast.makeText(this, "No se pudo guardar el usuario", Toast.LENGTH_LONG).show();
            return;
        }

        Toast.makeText(this, "Usuario guardado localmente", Toast.LENGTH_SHORT).show();
        clearForm();
        renderUsers();
    }

    private void requestFingerprintMatch(Runnable onMatched) {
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
                .setTitle("Registrar huella")
                .setMessage("Coloca tu huella en el sensor. El telefono hara el match de forma segura antes de guardar el usuario.")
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
                            fingerprintSwitch.setChecked(true);
                            dismissFingerprintDialog();
                            Toast.makeText(UsersActivity.this, "Huella verificada", Toast.LENGTH_SHORT).show();
                            onMatched.run();
                        });
                    }

                    @Override
                    public void onAuthenticationFailed() {
                        runOnUiThread(() -> Toast.makeText(UsersActivity.this, "Huella no coincide", Toast.LENGTH_SHORT).show());
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, CharSequence errString) {
                        runOnUiThread(() -> {
                            dismissFingerprintDialog();
                            if (errorCode != FingerprintManager.FINGERPRINT_ERROR_CANCELED) {
                                Toast.makeText(UsersActivity.this, errString, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                },
                null
        );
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

    private void clearForm() {
        nameInput.setText("");
        documentInput.setText("");
        phoneInput.setText("");
        emailInput.setText("");
        roleInput.setText("");
        fingerprintSwitch.setChecked(false);
        selectedPhotoPath = "";
        selectedFaceEmbedding = "";
        photoPreview.setPadding(dp(28), dp(28), dp(28), dp(28));
        photoPreview.setImageResource(R.drawable.ic_clients);
    }

    private void renderUsers() {
        List<LocalUser> users = loadUsers();
        userCount.setText("Usuarios locales: " + users.size());
        usersList.removeAllViews();

        if (users.isEmpty()) {
            TextView empty = itemText("Aun no hay usuarios guardados.");
            usersList.addView(empty);
            return;
        }

        for (LocalUser user : users) {
            TextView item = itemText(user.name + "\n"
                    + "Documento: " + user.document + "\n"
                    + "Rol: " + valueOrDash(user.role) + " | Huella: " + user.fingerprintStatus + "\n"
                    + "Telefono: " + valueOrDash(user.phone));
            usersList.addView(item);
        }
    }

    private List<LocalUser> loadUsers() {
        List<LocalUser> users = new ArrayList<>();
        SQLiteDatabase db = database.getReadableDatabase();
        Cursor cursor = db.query(
                "users",
                new String[]{"name", "document", "phone", "role", "fingerprint_status"},
                null,
                null,
                null,
                null,
                "created_at DESC"
        );
        while (cursor.moveToNext()) {
            users.add(new LocalUser(
                    cursor.getString(0),
                    cursor.getString(1),
                    cursor.getString(2),
                    cursor.getString(3),
                    cursor.getString(4)
            ));
        }
        cursor.close();
        return users;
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

    private String text(EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private String valueOrDash(String value) {
        return value == null || value.trim().isEmpty() ? "-" : value;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static class LocalUser {
        final String name;
        final String document;
        final String phone;
        final String role;
        final String fingerprintStatus;

        LocalUser(String name, String document, String phone, String role, String fingerprintStatus) {
            this.name = name;
            this.document = document;
            this.phone = phone;
            this.role = role;
            this.fingerprintStatus = fingerprintStatus;
        }
    }

}
