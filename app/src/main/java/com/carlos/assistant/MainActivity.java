package com.carlos.assistant;

import android.app.Activity;
import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String MODEL = "gemini-3.8-flash";
    private static final String SYSTEM_INSTRUCTION =
            "Seu nome é Carlos. Você é um assistente pessoal prestativo, claro e amigável. " +
            "Responda em português, a menos que a pessoa peça outro idioma.";
    private static final int REQUEST_SPEECH_INPUT = 101;
    private static final int REQUEST_AUDIO_PERMISSION = 102;
    private static final int INK = Color.rgb(32, 39, 51);
    private static final int MUTED = Color.rgb(103, 113, 128);
    private static final int ACCENT = Color.rgb(39, 93, 79);

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<JSONObject> conversation = new ArrayList<>();
    private LinearLayout messages;
    private ScrollView messageScroll;
    private EditText messageInput;
    private EditText keyInput;
    private TextView keyStatus;
    private TextToSpeech textToSpeech;
    private Button sendButton;
    private boolean textToSpeechReady;
    private boolean requestInProgress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildScreen();
        initializeTextToSpeech();
        refreshKeyStatus();
        addMessage("Carlos", "Olá! Sou o Carlos. Salve sua chave da API Gemini acima para começarmos.");
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(12), dp(18), dp(12));
        root.setBackgroundColor(Color.rgb(247, 248, 250));

        TextView title = new TextView(this);
        title.setText("Carlos");
        title.setTextColor(INK);
        title.setTextSize(28);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Seu assistente pessoal");
        subtitle.setTextColor(MUTED);
        subtitle.setTextSize(14);
        root.addView(subtitle);

        LinearLayout settings = new LinearLayout(this);
        settings.setOrientation(LinearLayout.VERTICAL);
        settings.setPadding(dp(12), dp(10), dp(12), dp(10));
        settings.setBackground(rounded(Color.WHITE, 14));
        LinearLayout.LayoutParams settingsParams =
                new LinearLayout.LayoutParams(-1, -2);
        settingsParams.setMargins(0, dp(14), 0, dp(12));
        root.addView(settings, settingsParams);

        TextView keyLabel = new TextView(this);
        keyLabel.setText("Chave da API Gemini");
        keyLabel.setTextColor(INK);
        keyLabel.setTextSize(14);
        keyLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        settings.addView(keyLabel);

        keyInput = new EditText(this);
        keyInput.setSingleLine(true);
        keyInput.setTextSize(14);
        keyInput.setHint("Cole sua chave do Google AI Studio");
        keyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyInput.setAutofillHints((String[]) null);
        keyInput.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        settings.addView(keyInput, new LinearLayout.LayoutParams(-1, dp(48)));

        LinearLayout keyActions = new LinearLayout(this);
        keyActions.setGravity(Gravity.CENTER_VERTICAL);
        settings.addView(keyActions);

        Button saveKey = button("Salvar chave");
        keyActions.addView(saveKey);
        saveKey.setOnClickListener(view -> saveApiKey());

        Button clearKey = button("Apagar chave");
        keyActions.addView(clearKey);
        clearKey.setOnClickListener(view -> clearApiKey());

        keyStatus = new TextView(this);
        keyStatus.setTextColor(MUTED);
        keyStatus.setTextSize(12);
        LinearLayout.LayoutParams statusParams =
                new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = dp(4);
        settings.addView(keyStatus, statusParams);

        messageScroll = new ScrollView(this);
        messageScroll.setFillViewport(true);
        messageScroll.setClipToPadding(false);
        messages = new LinearLayout(this);
        messages.setOrientation(LinearLayout.VERTICAL);
        messages.setPadding(0, dp(4), 0, dp(10));
        messageScroll.addView(messages);
        root.addView(messageScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.BOTTOM);
        composer.setPadding(0, dp(10), 0, 0);
        root.addView(composer);

        messageInput = new EditText(this);
        messageInput.setHint("Escreva uma mensagem...");
        messageInput.setTextSize(15);
        messageInput.setGravity(Gravity.TOP | Gravity.START);
        messageInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        messageInput.setMaxLines(4);
        messageInput.setMinLines(1);
        messageInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        composer.addView(messageInput, new LinearLayout.LayoutParams(0, -2, 1));

        Button voiceButton = button("Falar");
        LinearLayout.LayoutParams voiceParams =
                new LinearLayout.LayoutParams(-2, dp(48));
        voiceParams.leftMargin = dp(4);
        composer.addView(voiceButton, voiceParams);
        voiceButton.setOnClickListener(view -> startVoiceInput());

        sendButton = button("Enviar");
        LinearLayout.LayoutParams sendParams =
                new LinearLayout.LayoutParams(-2, dp(48));
        sendParams.leftMargin = dp(4);
        composer.addView(sendButton, sendParams);
        sendButton.setOnClickListener(view -> sendMessage());
        messageInput.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage();
                return true;
            }
            return false;
        });

        setContentView(root);
    }

    private void saveApiKey() {
        String key = keyInput.getText().toString().trim();
        if (key.isEmpty()) {
            Toast.makeText(this, "Cole uma chave válida antes de salvar.", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            ApiKeyStore.save(this, key);
            keyInput.setText("");
            refreshKeyStatus();
            Toast.makeText(this, "Chave salva com segurança neste aparelho.", Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            Toast.makeText(this, "Não foi possível salvar a chave: " + exception.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void clearApiKey() {
        try {
            ApiKeyStore.clear(this);
            keyInput.setText("");
            refreshKeyStatus();
            Toast.makeText(this, "Chave apagada.", Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            Toast.makeText(this, "Não foi possível apagar a chave: " + exception.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void refreshKeyStatus() {
        try {
            keyStatus.setText(ApiKeyStore.load(this).isEmpty()
                    ? "Nenhuma chave salva. Ela é necessária para conversar com o Gemini."
                    : "Chave salva e protegida neste aparelho.");
        } catch (Exception exception) {
            keyStatus.setText("Não foi possível ler a chave salva: " + exception.getMessage());
        }
    }

    private void sendMessage() {
        if (requestInProgress) {
            return;
        }
        String prompt = messageInput.getText().toString().trim();
        if (prompt.isEmpty()) {
            return;
        }

        String apiKey;
        try {
            apiKey = ApiKeyStore.load(this);
        } catch (Exception exception) {
            addMessage("Carlos", "Não consegui acessar a chave salva. Apague-a e salve novamente.");
            return;
        }
        if (apiKey.isEmpty()) {
            addMessage("Carlos", "Salve sua chave da API Gemini antes de enviar uma mensagem.");
            return;
        }

        messageInput.setText("");
        addMessage("Você", prompt);
        JSONObject userTurn;
        try {
            userTurn = new JSONObject()
                    .put("role", "user")
                    .put("parts", new JSONArray().put(new JSONObject().put("text", prompt)));
        } catch (JSONException exception) {
            addMessage("Carlos", "Não consegui preparar essa mensagem. Tente novamente.");
            return;
        }

        requestInProgress = true;
        sendButton.setEnabled(false);
        sendButton.setText("...");
        List<JSONObject> requestHistory = new ArrayList<>(conversation);
        requestHistory.add(userTurn);
        executor.execute(() -> {
            try {
                String answer = requestGemini(apiKey, requestHistory);
                JSONObject modelTurn = new JSONObject()
                        .put("role", "model")
                        .put("parts", new JSONArray().put(new JSONObject().put("text", answer)));
                conversation.add(userTurn);
                conversation.add(modelTurn);
                runOnUiThread(() -> {
                    addMessage("Carlos", answer);
                    speakAnswer(answer);
                });
            } catch (Exception exception) {
                runOnUiThread(() -> addMessage("Carlos", "Não consegui responder: "
                        + exception.getMessage()));
            } finally {
                runOnUiThread(() -> {
                    requestInProgress = false;
                    sendButton.setEnabled(true);
                    sendButton.setText("Enviar");
                });
            }
        });
    }

    private void startVoiceInput() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},
                    REQUEST_AUDIO_PERMISSION);
            return;
        }
        openSpeechRecognizer();
    }

    private void openSpeechRecognizer() {
        if (textToSpeech != null) {
            textToSpeech.stop();
        }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Pode falar com o Carlos");
        intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        try {
            startActivityForResult(intent, REQUEST_SPEECH_INPUT);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, "Não encontrei um serviço de reconhecimento de voz neste aparelho.",
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_AUDIO_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openSpeechRecognizer();
            } else {
                Toast.makeText(this, "Permita o acesso ao microfone para falar com o Carlos.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_SPEECH_INPUT || resultCode != RESULT_OK || data == null) {
            return;
        }
        ArrayList<String> results =
                data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (results != null && !results.isEmpty() && !results.get(0).trim().isEmpty()) {
            messageInput.setText(results.get(0));
            sendMessage();
        }
    }

    private void initializeTextToSpeech() {
        textToSpeech = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int languageStatus = textToSpeech.setLanguage(new Locale("pt", "BR"));
                textToSpeechReady = languageStatus != TextToSpeech.LANG_MISSING_DATA
                        && languageStatus != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
    }

    private void speakAnswer(String answer) {
        if (textToSpeechReady && textToSpeech != null) {
            textToSpeech.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "carlos-answer");
        }
    }

    private String requestGemini(String apiKey, List<JSONObject> history) throws Exception {
        String endpoint = "https://generativelanguage.googleapis.com/v1beta/interactions";
        JSONArray input = new JSONArray();
        for (JSONObject turn : history) {
            JSONArray content = new JSONArray();
            JSONArray parts = turn.getJSONArray("parts");
            for (int i = 0; i < parts.length(); i++) {
                content.put(new JSONObject()
                        .put("type", "text")
                        .put("text", parts.getJSONObject(i).getString("text")));
            }
            input.put(new JSONObject()
                    .put("type", "user".equals(turn.getString("role"))
                            ? "user_input" : "model_output")
                    .put("content", content));
        }
        JSONObject body = new JSONObject()
                .put("model", MODEL)
                .put("system_instruction", SYSTEM_INSTRUCTION)
                .put("store", false)
                .put("input", input);
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);

        for (int attempt = 0; attempt < 3; attempt++) {
            HttpURLConnection connection =
                    (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(60000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("x-goog-api-key", apiKey);
            connection.setRequestProperty("Api-Revision", "2026-05-20");

            int status;
            String responseText;
            try {
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(payload);
                }
                status = connection.getResponseCode();
                InputStream responseStream = status >= 200 && status < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                responseText = readResponse(responseStream);
            } finally {
                connection.disconnect();
            }

            if (status == 503 && attempt < 2) {
                int nextAttempt = attempt + 2;
                runOnUiThread(() -> sendButton.setText("Tentando " + nextAttempt + "/3"));
                Thread.sleep(2000L * (attempt + 1));
                continue;
            }
            if (status < 200 || status >= 300) {
                throw new Exception(describeApiError(status, responseText));
            }

            JSONObject response = new JSONObject(responseText);
            StringBuilder text = new StringBuilder();
            String outputText = response.optString("output_text", "");
            if (!outputText.isEmpty()) {
                text.append(outputText);
            } else {
                JSONArray steps = response.optJSONArray("steps");
                if (steps != null) {
                    for (int i = 0; i < steps.length(); i++) {
                        JSONObject step = steps.getJSONObject(i);
                        if (!"model_output".equals(step.optString("type"))) {
                            continue;
                        }
                        JSONArray content = step.optJSONArray("content");
                        if (content == null) {
                            continue;
                        }
                        for (int j = 0; j < content.length(); j++) {
                            JSONObject item = content.getJSONObject(j);
                            String partText = "text".equals(item.optString("type"))
                                    ? item.optString("text", "") : "";
                            if (!partText.isEmpty()) {
                                if (text.length() > 0) {
                                    text.append('\n');
                                }
                                text.append(partText);
                            }
                        }
                    }
                }
            }
            if (text.length() == 0) {
                throw new Exception("O Gemini não retornou texto. Tente novamente.");
            }
            return text.toString();
        }
        throw new Exception("O Gemini está com alta demanda (503). Tente novamente em alguns instantes.");
    }

    private String describeApiError(int status, String responseText) {
        try {
            JSONObject root = new JSONObject(responseText);
            JSONObject error = root.optJSONObject("error");
            String message = error == null ? "" : error.optString("message", "");
            if (!message.isEmpty()) {
                return "Gemini (" + status + "): " + message;
            }
        } catch (JSONException ignored) {
            // Fall through to a readable status-specific hint.
        }
        if (status == 400 || status == 401 || status == 403) {
            return "A chave da API foi recusada. Confira-a no Google AI Studio.";
        }
        if (status == 503) {
            return "O Gemini está com alta demanda (503). Tente novamente em alguns instantes.";
        }
        if (status == 429) {
            return "Limite de uso atingido. Aguarde ou confira as cotas do seu projeto Gemini.";
        }
        return "Erro HTTP " + status + " ao acessar a API Gemini.";
    }

    private String readResponse(InputStream stream) throws Exception {
        if (stream == null) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                text.append(line);
            }
        }
        return text.toString();
    }

    private void addMessage(String sender, String text) {
        LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(dp(12), dp(9), dp(12), dp(9));
        boolean isUser = "Você".equals(sender);
        bubble.setBackground(rounded(isUser ? Color.rgb(224, 238, 232) : Color.WHITE, 14));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                isUser ? (int) (getResources().getDisplayMetrics().widthPixels * 0.78f) : -1,
                -2);
        params.gravity = isUser ? Gravity.RIGHT : Gravity.LEFT;
        params.setMargins(0, dp(4), 0, dp(4));
        messages.addView(bubble, params);

        TextView name = new TextView(this);
        name.setText(sender);
        name.setTextColor(isUser ? ACCENT : MUTED);
        name.setTextSize(12);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        bubble.addView(name);

        TextView body = new TextView(this);
        body.setText(text);
        body.setTextColor(INK);
        body.setTextSize(15);
        body.setTextIsSelectable(true);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(-1, -2);
        bodyParams.topMargin = dp(3);
        bubble.addView(body, bodyParams);
        messageScroll.post(() -> messageScroll.fullScroll(View.FOCUS_DOWN));
    }

    private Button button(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(12);
        button.setAllCaps(false);
        button.setTextColor(ACCENT);
        return button;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
        }
        super.onDestroy();
    }
}
