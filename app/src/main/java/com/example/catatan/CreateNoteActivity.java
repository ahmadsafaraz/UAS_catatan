package com.example.catatan;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import com.example.catatan.network.GeminiCallback;
import com.example.catatan.network.GeminiHelper;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class CreateNoteActivity extends AppCompatActivity {

    private ImageButton btnBack;
    private Button btnSave;
    private EditText etTitle;
    private EditText etContent;
    private TextView tvDetail;
    private FloatingActionButton btnMic;

    private NoteDatabase db;
    private int noteId = -1;

    private GeminiHelper geminiHelper;
    private SpeechRecognizer speechRecognizer;
    private boolean isListening = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        // Terapkan bahasa
        LanguageHelper.applyLanguage(this);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_note);

        db = NoteDatabase.getDatabase(this);
        geminiHelper = new GeminiHelper();

        btnBack = findViewById(R.id.btn_back);
        btnSave = findViewById(R.id.btn_save);
        etTitle = findViewById(R.id.et_title);
        etContent = findViewById(R.id.et_content);
        tvDetail = findViewById(R.id.tv_detail);
        btnMic = findViewById(R.id.btn_mic);

        // Inisialisasi Speech Recognizer
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) {
                Toast.makeText(CreateNoteActivity.this, "Mulai bicara...", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onBeginningOfSpeech() {}

            @Override
            public void onRmsChanged(float rmsdB) {}

            @Override
            public void onBufferReceived(byte[] buffer) {}

            @Override
            public void onEndOfSpeech() {
                isListening = false;
            }

            @Override
            public void onError(int error) {
                isListening = false;
                String message;
                switch (error) {
                    case SpeechRecognizer.ERROR_AUDIO: message = "Audio error"; break;
                    case SpeechRecognizer.ERROR_CLIENT: message = "Client error"; break;
                    case SpeechRecognizer.ERROR_NETWORK: message = "Network error"; break;
                    case SpeechRecognizer.ERROR_NO_MATCH: message = "Tidak ada suara terdeteksi"; break;
                    case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: message = "Waktu habis"; break;
                    default: message = "Gagal mendeteksi suara"; break;
                }
                Toast.makeText(CreateNoteActivity.this, message, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) {
                    String speechText = matches.get(0);
                    processSmartTranscription(speechText);
                }
            }

            @Override
            public void onPartialResults(Bundle partialResults) {}

            @Override
            public void onEvent(int eventType, Bundle params) {}
        });

        // Mode Edit
        if (getIntent().hasExtra("note_id")) {
            noteId = getIntent().getIntExtra("note_id", -1);
            etTitle.setText(getIntent().getStringExtra("note_title"));
            etContent.setText(getIntent().getStringExtra("note_content"));
        }

        updateDetailText(etContent.getText().length());

        etContent.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateDetailText(s.length());
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnBack.setOnClickListener(v -> finish());

        btnSave.setOnClickListener(v -> saveNote());

        btnMic.setOnClickListener(v -> {
            if (isListening) {
                speechRecognizer.stopListening();
                isListening = false;
            } else {
                checkPermissionAndStart();
            }
        });
    }

    private void checkPermissionAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        } else {
            startVoiceInput();
        }
    }

    private void startVoiceInput() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID");
        speechRecognizer.startListening(intent);
        isListening = true;
    }

    private void processSmartTranscription(String rawText) {
        Toast.makeText(this, "Sedang memproses suara dengan AI...", Toast.LENGTH_SHORT).show();
        
        geminiHelper.correctText(rawText, new GeminiCallback() {
            @Override
            public void onSuccess(String smartText) {
                String currentText = etContent.getText().toString();
                if (!currentText.isEmpty()) {
                    etContent.append("\n" + smartText);
                } else {
                    etContent.setText(smartText);
                }
            }

            @Override
            public void onFailure(String error) {
                // Jika AI gagal, masukkan teks mentahnya saja
                etContent.append(" " + rawText);
                Toast.makeText(CreateNoteActivity.this, "AI Error: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateDetailText(int charCount) {
        String time = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(new Date());
        String charText = getString(R.string.characters, charCount);
        tvDetail.setText(time + " | " + charText);
    }

    private void saveNote() {
        String title = etTitle.getText().toString().trim();
        String content = etContent.getText().toString().trim();

        if (title.isEmpty() && content.isEmpty()) {
            Toast.makeText(this, getString(R.string.empty_note_warning), Toast.LENGTH_SHORT).show();
            return;
        }

        Note note = new Note(
                title.isEmpty() ? getString(R.string.untitled) : title,
                content,
                System.currentTimeMillis()
        );

        if (noteId == -1) {
            db.noteDao().insert(note);
            Toast.makeText(this, getString(R.string.note_saved), Toast.LENGTH_SHORT).show();
        } else {
            db.noteDao().update(noteId, note.getTitle(), note.getContent(), note.getTimestamp());
            Toast.makeText(this, getString(R.string.note_updated), Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 1 && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startVoiceInput();
        } else {
            Toast.makeText(this, "Izin mikrofon diperlukan untuk fitur ini", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }
    }
}
