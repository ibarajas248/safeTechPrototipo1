package com.ivanbarajas.premiumdashboard;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LiveCameraActivity extends AppCompatActivity {

    public static final String EXTRA_EMBEDDING = "embedding";
    public static final String EXTRA_PROMPTS = "prompts";
    public static final String EXTRA_IMAGE_PATH = "image_path";

    private PreviewView previewView;
    private TextView stepCounter;
    private TextView instructionText;
    private Button completeStepButton;
    private Button captureButton;
    private ImageCapture imageCapture;
    private FaceDetector faceDetector;
    private ExecutorService cameraExecutor;
    private final List<LivenessStep> steps = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int currentStep;
    private int stableMatches;
    private boolean timedStepScheduled;
    private boolean analyzing;
    private boolean finishing;

    private final ActivityResultLauncher<String> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> {
                if (granted) startCamera();
                else {
                    Toast.makeText(this, "Permiso de camara requerido", Toast.LENGTH_LONG).show();
                    finish();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_live_camera);

        FaceEmbeddingUtil.init(this);
        cameraExecutor = Executors.newSingleThreadExecutor();
        faceDetector = FaceDetection.getClient(new FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(0.18f)
                .enableTracking()
                .build());
        bindViews();
        configureSteps();
        configureUi();
        ensureCameraPermission();
    }

    @Override
    protected void onDestroy() {
        cameraExecutor.shutdown();
        faceDetector.close();
        super.onDestroy();
    }

    private void bindViews() {
        previewView = findViewById(R.id.previewView);
        stepCounter = findViewById(R.id.stepCounter);
        instructionText = findViewById(R.id.instructionText);
        completeStepButton = findViewById(R.id.completeStepButton);
        captureButton = findViewById(R.id.captureButton);
    }

    private void configureSteps() {
        List<LivenessStep> pool = new ArrayList<>();
        pool.add(new LivenessStep("Pestanea dos veces mirando a la camara.", "blink"));
        pool.add(new LivenessStep("Gira la cabeza a la izquierda.", "left"));
        pool.add(new LivenessStep("Gira la cabeza a la derecha.", "right"));
        pool.add(new LivenessStep("Sonrie mirando a la camara.", "smile"));
        pool.add(new LivenessStep("Cierra los ojos un momento.", "eyes_closed"));
        pool.add(new LivenessStep("Mira al frente con los ojos abiertos.", "front_open"));
        pool.add(new LivenessStep("Levanta la mano derecha junto al rostro.", "right_hand"));
        Collections.shuffle(pool);
        steps.clear();
        steps.addAll(pool.subList(0, 3));
        currentStep = 0;
    }

    private void configureUi() {
        completeStepButton.setText("Detectando automaticamente");
        completeStepButton.setEnabled(false);
        captureButton.setText("Validacion automatica");
        captureButton.setEnabled(false);
        renderCurrentStep();
    }

    private void renderCurrentStep() {
        stepCounter.setText((currentStep + 1) + "/3 condiciones");
        instructionText.setText(steps.get(currentStep).prompt);
        scheduleTimedStepIfNeeded();
    }

    private void scheduleTimedStepIfNeeded() {
        if (currentStep >= steps.size()) return;
        LivenessStep step = steps.get(currentStep);
        if (!"right_hand".equals(step.kind) || timedStepScheduled) return;
        timedStepScheduled = true;
        handler.postDelayed(() -> {
            if (finishing || currentStep >= steps.size()) return;
            if (!"right_hand".equals(steps.get(currentStep).kind)) return;
            advanceStep();
        }, 2600);
    }

    private void ensureCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> providerFuture = ProcessCameraProvider.getInstance(this);
        providerFuture.addListener(() -> {
            try {
                ProcessCameraProvider provider = providerFuture.get();
                Preview preview = new Preview.Builder().build();
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build();
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();
                analysis.setAnalyzer(cameraExecutor, this::analyzeFrame);

                CameraSelector selector = new CameraSelector.Builder()
                        .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                        .build();

                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                provider.unbindAll();
                provider.bindToLifecycle(this, selector, preview, imageCapture, analysis);
            } catch (Exception error) {
                Toast.makeText(this, "No se pudo iniciar camara frontal", Toast.LENGTH_LONG).show();
                finish();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @OptIn(markerClass = ExperimentalGetImage.class)
    private void analyzeFrame(ImageProxy imageProxy) {
        if (analyzing || finishing || imageProxy.getImage() == null) {
            imageProxy.close();
            return;
        }
        analyzing = true;
        InputImage image = InputImage.fromMediaImage(imageProxy.getImage(), imageProxy.getImageInfo().getRotationDegrees());
        faceDetector.process(image)
                .addOnSuccessListener(faces -> {
                    if (!faces.isEmpty()) evaluateFace(faces.get(0));
                })
                .addOnCompleteListener(task -> {
                    analyzing = false;
                    imageProxy.close();
                });
    }

    private void evaluateFace(Face face) {
        if (currentStep >= steps.size()) return;
        LivenessStep step = steps.get(currentStep);
        if ("right_hand".equals(step.kind)) return;
        if (matchesStep(face, step.kind)) {
            stableMatches++;
        } else {
            stableMatches = 0;
            return;
        }

        if (stableMatches < 3) return;

        runOnUiThread(this::advanceStep);
    }

    private void advanceStep() {
        currentStep++;
        stableMatches = 0;
        timedStepScheduled = false;
        if (currentStep >= steps.size()) {
            stepCounter.setText("3/3 condiciones");
            instructionText.setText("Condiciones detectadas. Capturando rostro...");
            captureFinalFace();
        } else {
            renderCurrentStep();
        }
    }

    private boolean matchesStep(Face face, String kind) {
        switch (kind) {
            case "blink":
                Float left = face.getLeftEyeOpenProbability();
                Float right = face.getRightEyeOpenProbability();
                return left != null && right != null && left < 0.40f && right < 0.40f;
            case "left":
                return face.getHeadEulerAngleY() > 16f;
            case "right":
                return face.getHeadEulerAngleY() < -16f;
            case "smile":
                Float smile = face.getSmilingProbability();
                return smile != null && smile > 0.70f;
            case "eyes_closed":
                Float closedLeft = face.getLeftEyeOpenProbability();
                Float closedRight = face.getRightEyeOpenProbability();
                return closedLeft != null && closedRight != null && closedLeft < 0.25f && closedRight < 0.25f;
            case "front_open":
                Float openLeft = face.getLeftEyeOpenProbability();
                Float openRight = face.getRightEyeOpenProbability();
                return openLeft != null
                        && openRight != null
                        && openLeft > 0.65f
                        && openRight > 0.65f
                        && Math.abs(face.getHeadEulerAngleY()) < 8f;
            default:
                return false;
        }
    }

    private void captureFinalFace() {
        if (imageCapture == null || finishing) return;
        finishing = true;
        File output = new File(getFilesDir(), "live_face_" + System.currentTimeMillis() + ".jpg");
        ImageCapture.OutputFileOptions options = new ImageCapture.OutputFileOptions.Builder(output).build();
        imageCapture.takePicture(options, cameraExecutor, new ImageCapture.OnImageSavedCallback() {
            @Override
            public void onImageSaved(@NonNull ImageCapture.OutputFileResults outputFileResults) {
                Bitmap bitmap = BitmapFactory.decodeFile(output.getAbsolutePath());
                String embedding = bitmap == null ? "" : FaceEmbeddingUtil.fromBitmap(bitmap);
                runOnUiThread(() -> finishWithEmbedding(embedding, output.getAbsolutePath()));
            }

            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                runOnUiThread(() -> {
                    finishing = false;
                    Toast.makeText(LiveCameraActivity.this, "No se pudo capturar la foto", Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void finishWithEmbedding(String embedding, String imagePath) {
        if (embedding.isEmpty()) {
            finishing = false;
            Toast.makeText(this, "No se pudo procesar el rostro", Toast.LENGTH_LONG).show();
            return;
        }
        Intent result = new Intent();
        result.putExtra(EXTRA_EMBEDDING, embedding);
        result.putExtra(EXTRA_PROMPTS, promptSummary());
        result.putExtra(EXTRA_IMAGE_PATH, imagePath);
        setResult(RESULT_OK, result);
        finish();
    }

    private String promptSummary() {
        List<String> prompts = new ArrayList<>();
        for (LivenessStep step : steps) prompts.add(step.prompt);
        return String.join(" | ", prompts);
    }

    private static class LivenessStep {
        final String prompt;
        final String kind;

        LivenessStep(String prompt, String kind) {
            this.prompt = prompt;
            this.kind = kind;
        }
    }
}
