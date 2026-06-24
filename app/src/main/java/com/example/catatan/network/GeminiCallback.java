package com.example.catatan.network;

public interface GeminiCallback {
    void onSuccess(String result);
    void onFailure(String error);
}
