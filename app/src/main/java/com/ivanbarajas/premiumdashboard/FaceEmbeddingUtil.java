package com.ivanbarajas.premiumdashboard;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.IOException;
import java.io.FileInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.Locale;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.Tensor;

class FaceEmbeddingUtil {
    private static final int SIZE = 12;
    private static final int FACENET_INPUT_SIZE = 160;
    private static final String FACENET_MODEL = "facenet_512.tflite";
    private static Interpreter interpreter;
    private static boolean modelLoadAttempted;

    private FaceEmbeddingUtil() {
    }

    static void init(Context context) {
        if (modelLoadAttempted) return;
        modelLoadAttempted = true;
        try {
            Interpreter.Options options = new Interpreter.Options();
            options.setNumThreads(4);
            options.setUseXNNPACK(true);
            interpreter = new Interpreter(loadModel(context, FACENET_MODEL), options);
        } catch (Exception ignored) {
            interpreter = null;
        }
    }

    static boolean isModelReady() {
        return interpreter != null;
    }

    static String fromUri(Context context, ContentResolver resolver, String uriText) throws IOException {
        init(context);
        Bitmap bitmap = MediaStore.Images.Media.getBitmap(resolver, Uri.parse(uriText));
        return fromBitmap(bitmap);
    }

    static String fromBitmap(Bitmap source) {
        if (interpreter != null) {
            try {
                return fromBitmapWithModel(source);
            } catch (Exception ignored) {
            }
        }
        return fromBitmapFallback(source);
    }

    private static String fromBitmapWithModel(Bitmap source) {
        Tensor inputTensor = interpreter.getInputTensor(0);
        Tensor outputTensor = interpreter.getOutputTensor(0);
        int[] inputShape = inputTensor.shape();
        int inputSize = inputShape.length >= 3 ? inputShape[1] : FACENET_INPUT_SIZE;
        int outputSize = outputTensor.numElements();

        Bitmap normalized = Bitmap.createScaledBitmap(centerCrop(source), inputSize, inputSize, true);
        ByteBuffer input = buildInput(normalized, inputTensor.dataType());
        float[][] output = new float[1][outputSize];
        interpreter.run(input, output);
        return serialize(l2Normalize(output[0]));
    }

    private static ByteBuffer buildInput(Bitmap bitmap, DataType dataType) {
        int bytesPerChannel = dataType == DataType.FLOAT32 ? 4 : 1;
        ByteBuffer buffer = ByteBuffer.allocateDirect(1 * bitmap.getWidth() * bitmap.getHeight() * 3 * bytesPerChannel);
        buffer.order(ByteOrder.nativeOrder());

        int[] pixels = new int[bitmap.getWidth() * bitmap.getHeight()];
        bitmap.getPixels(pixels, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());

        if (dataType == DataType.FLOAT32) {
            float[] values = new float[pixels.length * 3];
            float sum = 0f;
            int index = 0;
            for (int pixel : pixels) {
                float red = ((pixel >> 16) & 0xFF);
                float green = ((pixel >> 8) & 0xFF);
                float blue = (pixel & 0xFF);
                values[index++] = red;
                values[index++] = green;
                values[index++] = blue;
                sum += red + green + blue;
            }
            float mean = sum / values.length;
            float variance = 0f;
            for (float value : values) {
                float diff = value - mean;
                variance += diff * diff;
            }
            float std = (float) Math.sqrt(variance / values.length);
            std = Math.max(std, 1f / (float) Math.sqrt(values.length));
            for (float value : values) {
                buffer.putFloat((value - mean) / std);
            }
        } else {
            for (int pixel : pixels) {
                buffer.put((byte) ((pixel >> 16) & 0xFF));
                buffer.put((byte) ((pixel >> 8) & 0xFF));
                buffer.put((byte) (pixel & 0xFF));
            }
        }
        buffer.rewind();
        return buffer;
    }

    private static float[] l2Normalize(float[] values) {
        float sum = 0f;
        for (float value : values) sum += value * value;
        float norm = (float) Math.sqrt(sum);
        if (norm == 0f) norm = 1f;
        float[] result = new float[values.length];
        for (int i = 0; i < values.length; i++) result[i] = values[i] / norm;
        return result;
    }

    private static String serialize(float[] values) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) builder.append(',');
            builder.append(String.format(Locale.ROOT, "%.6f", values[i]));
        }
        return builder.toString();
    }

    private static MappedByteBuffer loadModel(Context context, String assetName) throws IOException {
        AssetFileDescriptor descriptor = context.getAssets().openFd(assetName);
        FileInputStream stream = new FileInputStream(descriptor.getFileDescriptor());
        FileChannel channel = stream.getChannel();
        return channel.map(FileChannel.MapMode.READ_ONLY, descriptor.getStartOffset(), descriptor.getDeclaredLength());
    }

    private static String fromBitmapFallback(Bitmap source) {
        Bitmap normalized = normalize(source);
        float[] values = new float[SIZE * SIZE];
        float sum = 0f;
        int index = 0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int pixel = normalized.getPixel(x, y);
                int red = (pixel >> 16) & 0xFF;
                int green = (pixel >> 8) & 0xFF;
                int blue = pixel & 0xFF;
                float luminance = (0.299f * red + 0.587f * green + 0.114f * blue) / 255f;
                values[index++] = luminance;
                sum += luminance;
            }
        }

        float mean = sum / values.length;
        float norm = 0f;
        for (int i = 0; i < values.length; i++) {
            values[i] = values[i] - mean;
            norm += values[i] * values[i];
        }
        norm = (float) Math.sqrt(norm);
        if (norm == 0f) norm = 1f;

        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) builder.append(',');
            builder.append(String.format(Locale.ROOT, "%.4f", values[i] / norm));
        }
        return builder.toString();
    }

    static double similarity(String storedEmbedding, String capturedEmbedding) {
        float[] stored = parse(storedEmbedding);
        float[] captured = parse(capturedEmbedding);
        if (stored.length == 0 || stored.length != captured.length) return 0d;
        double dot = 0d;
        for (int i = 0; i < stored.length; i++) {
            dot += stored[i] * captured[i];
        }
        return dot;
    }

    private static Bitmap normalize(Bitmap source) {
        Bitmap square = centerCrop(source);
        return Bitmap.createScaledBitmap(square, SIZE, SIZE, true);
    }

    private static Bitmap centerCrop(Bitmap source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int size = Math.min(width, height);
        int x = (width - size) / 2;
        int y = (height - size) / 2;
        Bitmap cropped = Bitmap.createBitmap(source, x, y, size, size);
        if (cropped.getWidth() >= cropped.getHeight()) return cropped;

        Matrix matrix = new Matrix();
        matrix.postRotate(90f);
        return Bitmap.createBitmap(cropped, 0, 0, cropped.getWidth(), cropped.getHeight(), matrix, true);
    }

    private static float[] parse(String value) {
        if (value == null || value.trim().isEmpty()) return new float[0];
        String[] parts = value.split(",");
        float[] result = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                result[i] = Float.parseFloat(parts[i]);
            } catch (NumberFormatException error) {
                return new float[0];
            }
        }
        return result;
    }
}
