package com.example.catatan.network;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.ai.client.generativeai.GenerativeModel;
import com.google.ai.client.generativeai.java.GenerativeModelFutures;
import com.google.ai.client.generativeai.type.Content;
import com.google.ai.client.generativeai.type.GenerateContentResponse;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class GeminiHelper {

    private final GenerativeModelFutures model;

    public GeminiHelper() {
        // Menggunakan gemini-1.5-flash yang mendukung input teks panjang dan lebih pintar
        GenerativeModel gm = new GenerativeModel(
                "gemini-pro",
                Constants.GEMINI_API_KEY
        );
        model = GenerativeModelFutures.from(gm);
    }

    public void correctText(String text, GeminiCallback callback) {
        String prompt = "Anda adalah asisten cerdas yang memperbaiki hasil transkripsi suara (speech-to-text) ke dalam Bahasa Indonesia yang baik. " +
                "Tugas Anda: tambahkan tanda baca yang sesuai, perbaiki ejaan, dan rapikan tata bahasanya tanpa mengubah inti pesan. " +
                "Hasilkan teks yang natural dan mudah dibaca. Teksnya adalah: " + text;

        Content content = new Content.Builder()
                .addText(prompt)
                .build();

        ListenableFuture<GenerateContentResponse> response = model.generateContent(content);

        Executor executor = Executors.newSingleThreadExecutor();

        Futures.addCallback(response, new FutureCallback<GenerateContentResponse>() {
            @Override
            public void onSuccess(GenerateContentResponse result) {
                String resultText = result.getText();
                String corrected = (resultText != null) ? resultText.trim() : "";
                new Handler(Looper.getMainLooper()).post(() -> callback.onSuccess(corrected));
            }

            @Override
            public void onFailure(@NonNull Throwable t) {
                new Handler(Looper.getMainLooper()).post(() -> callback.onFailure(t.getMessage()));
            }
        }, executor);
    }
}
