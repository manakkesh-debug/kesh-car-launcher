package io.github.kesh2k.keshcar;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Standalone In-App Arabic Voice Command Engine.
 * - Zero Google Services or SpeechRecognizer dependencies.
 * - High-speed native AudioRecord (16kHz Mono 16-bit PCM).
 * - Automatic Voice Activity Detection (VAD) & silence cutoff.
 * - Direct Base64/Multipart cloud STT via Gemini 2.5 Flash / Groq Whisper.
 */
public class VoiceCommandEngine {

  private static final String TAG = "VoiceCommandEngine";

  public static final String PROVIDER_GEMINI = "gemini";
  public static final String PROVIDER_GROQ = "groq";

  public static final String PREF_VOICE_PROVIDER = "voice_api_provider";
  public static final String PREF_KEY_GEMINI = "voice_api_key_gemini";
  public static final String PREF_KEY_GROQ = "voice_api_key_groq";

  private static final int SAMPLE_RATE = 16000;
  private static final int SILENCE_TIMEOUT_MS = 1500; // Stop after 1.5s silence post-speech
  private static final int MAX_RECORD_TIME_MS = 7000;  // Max 7 seconds recording
  private static final double SPEECH_RMS_THRESHOLD = 500.0;

  public interface VoiceEngineListener {
    void onRecordingStarted();
    void onRmsChanged(float normalizedLevel);
    void onRecordingFinished();
    void onTranscribing();
    void onTranscriptionSuccess(String recognizedText);
    void onError(String errorMessage);
  }

  private final Context context;
  private final Handler ui = new Handler(Looper.getMainLooper());
  private final ExecutorService executor = Executors.newSingleThreadExecutor();
  private VoiceEngineListener listener;

  private final AtomicBoolean isRecording = new AtomicBoolean(false);
  private AudioRecord audioRecord;
  private Thread recordThread;

  public VoiceCommandEngine(Context context) {
    this.context = context.getApplicationContext();
  }

  public void setListener(VoiceEngineListener listener) {
    this.listener = listener;
  }

  public boolean isRecording() {
    return isRecording.get();
  }

  // --------------------------------------------------------------------------
  // Preferences Helpers
  // --------------------------------------------------------------------------

  public static SharedPreferences getPrefs(Context context) {
    return context.getSharedPreferences("kesh_car_prefs", Context.MODE_PRIVATE);
  }

  public static String getProvider(Context context) {
    return getPrefs(context).getString(PREF_VOICE_PROVIDER, PROVIDER_GEMINI);
  }

  public static String getApiKey(Context context) {
    String prov = getProvider(context);
    if (PROVIDER_GROQ.equals(prov)) {
      return getPrefs(context).getString(PREF_KEY_GROQ, "");
    }
    String savedGemini = getPrefs(context).getString(PREF_KEY_GEMINI, "");
    if (savedGemini != null && !savedGemini.trim().isEmpty()) {
      return savedGemini.trim();
    }
    // Fallback to build-time injected default Gemini API key
    String defaultKey = BuildConfig.DEFAULT_GEMINI_API_KEY;
    return defaultKey != null ? defaultKey.trim() : "";
  }

  public static boolean hasApiKey(Context context) {
    String key = getApiKey(context);
    return key != null && !key.trim().isEmpty();
  }

  public static void saveSettings(Context context, String provider, String geminiKey, String groqKey) {
    getPrefs(context).edit()
        .putString(PREF_VOICE_PROVIDER, provider)
        .putString(PREF_KEY_GEMINI, geminiKey != null ? geminiKey.trim() : "")
        .putString(PREF_KEY_GROQ, groqKey != null ? groqKey.trim() : "")
        .apply();
  }

  // --------------------------------------------------------------------------
  // Recording Lifecycle & VAD
  // --------------------------------------------------------------------------

  public synchronized void startListening() {
    if (isRecording.get()) {
      stopRecording();
      return;
    }

    if (!hasApiKey(context)) {
      if (listener != null) {
        listener.onError("يرجى إدخال مفتاح API أولاً (اضغط مطولاً على المايك)");
      }
      return;
    }

    final int channelConfig = AudioFormat.CHANNEL_IN_MONO;
    final int audioFormat = AudioFormat.ENCODING_PCM_16BIT;
    final int minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, channelConfig, audioFormat);
    final int bufferSize = Math.max(minBuf, 4096);

    AudioRecord rec = null;
    try {
      rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,
          SAMPLE_RATE, channelConfig, audioFormat, bufferSize);
    } catch (Exception ignored) {}

    if (rec == null || rec.getState() != AudioRecord.STATE_INITIALIZED) {
      if (rec != null) {
        try { rec.release(); } catch (Exception ignored) {}
      }
      try {
        rec = new AudioRecord(MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE, channelConfig, audioFormat, bufferSize);
      } catch (Exception ignored) {}
    }

    if (rec == null || rec.getState() != AudioRecord.STATE_INITIALIZED) {
      if (rec != null) {
        try { rec.release(); } catch (Exception ignored) {}
      }
      if (listener != null) {
        listener.onError("تعذر تهيئة ميكروفون السيارة (تأكد من الصلاحيات)");
      }
      return;
    }

    audioRecord = rec;
    isRecording.set(true);

    if (listener != null) {
      ui.post(() -> listener.onRecordingStarted());
    }

    recordThread = new Thread(() -> recordLoop(bufferSize), "KeshVoiceRecordThread");
    recordThread.start();
  }

  public synchronized void stopRecording() {
    if (!isRecording.get()) return;
    isRecording.set(false);
    if (audioRecord != null) {
      try {
        audioRecord.stop();
      } catch (Exception ignored) {}
    }
  }

  public void release() {
    stopRecording();
    if (recordThread != null) {
      try {
        recordThread.join(500);
      } catch (Exception ignored) {}
      recordThread = null;
    }
    if (audioRecord != null) {
      try {
        audioRecord.release();
      } catch (Exception ignored) {}
      audioRecord = null;
    }
  }

  private void recordLoop(int bufferSize) {
    ByteArrayOutputStream pcmOut = new ByteArrayOutputStream();
    short[] shortBuffer = new short[bufferSize / 2];

    try {
      audioRecord.startRecording();
    } catch (Exception e) {
      isRecording.set(false);
      ui.post(() -> {
        if (listener != null) listener.onError("فشل بدء التسجيل من الميكروفون");
      });
      return;
    }

    long startTime = System.currentTimeMillis();
    long lastSpeechTime = 0;
    boolean speechDetected = false;

    while (isRecording.get()) {
      int read = audioRecord.read(shortBuffer, 0, shortBuffer.length);
      if (read > 0) {
        long sum = 0;
        for (int i = 0; i < read; i++) {
          short val = shortBuffer[i];
          sum += (long) val * val;
          // Little-endian byte conversion
          pcmOut.write(val & 0xff);
          pcmOut.write((val >> 8) & 0xff);
        }

        double rms = Math.sqrt((double) sum / read);
        float normLevel = (float) Math.min(1.0, Math.max(0.0, (rms - 150.0) / 2800.0));
        ui.post(() -> {
          if (listener != null && isRecording.get()) {
            listener.onRmsChanged(normLevel);
          }
        });

        long now = System.currentTimeMillis();
        if (rms > SPEECH_RMS_THRESHOLD) {
          speechDetected = true;
          lastSpeechTime = now;
        }

        // VAD: If speech was detected and 1.5 seconds of silence elapsed -> stop
        if (speechDetected && (now - lastSpeechTime > SILENCE_TIMEOUT_MS)) {
          break;
        }

        // Hard duration limit: 7 seconds
        if (now - startTime > MAX_RECORD_TIME_MS) {
          break;
        }
      } else if (read < 0) {
        break;
      }
    }

    // Clean up AudioRecord
    try {
      audioRecord.stop();
      audioRecord.release();
    } catch (Exception ignored) {}
    audioRecord = null;
    isRecording.set(false);

    ui.post(() -> {
      if (listener != null) {
        listener.onRecordingFinished();
        listener.onTranscribing();
      }
    });

    byte[] pcmData = pcmOut.toByteArray();
    // If less than 400ms recorded, user probably canceled or didn't speak
    if (pcmData.length < SAMPLE_RATE * 2 * 0.4) {
      ui.post(() -> {
        if (listener != null) listener.onError("لم يتم التقاط صوت واضح");
      });
      return;
    }

    byte[] wavData = pcmToWav(pcmData, SAMPLE_RATE, 1, 16);
    executor.execute(() -> processTranscription(wavData));
  }

  // --------------------------------------------------------------------------
  // Cloud Transcription Engine (HttpURLConnection)
  // --------------------------------------------------------------------------

  private void processTranscription(byte[] wavData) {
    String provider = getProvider(context);
    String apiKey = getApiKey(context);

    if (apiKey == null || apiKey.trim().isEmpty()) {
      ui.post(() -> {
        if (listener != null) listener.onError("يرجى إدخال مفتاح الـ API");
      });
      return;
    }

    try {
      String resultText;
      if (PROVIDER_GROQ.equals(provider)) {
        resultText = transcribeGroq(wavData, apiKey.trim());
      } else {
        resultText = transcribeGemini(wavData, apiKey.trim());
      }

      if (resultText == null || resultText.trim().isEmpty()) {
        ui.post(() -> {
          if (listener != null) listener.onError("لم يتم التعرف على الصوت");
        });
      } else {
        ui.post(() -> {
          if (listener != null) listener.onTranscriptionSuccess(resultText.trim());
        });
      }
    } catch (Exception e) {
      Log.e(TAG, "Transcription failed", e);
      String msg = e.getMessage() != null ? e.getMessage() : "خطأ غير معروف في الاتصال";
      if (msg.contains("401") || msg.contains("403") || msg.contains("API_KEY_INVALID")) {
        msg = "مفتاح API غير صالح أو غير مفعل. اضغط مطولاً على المايك لتعديله.";
      } else if (msg.contains("Unable to resolve host") || msg.contains("ConnectException") || msg.contains("timeout")) {
        msg = "تعذر الاتصال بالإنترنت، يرجى فحص الشبكة.";
      }
      final String finalMsg = msg;
      ui.post(() -> {
        if (listener != null) listener.onError(finalMsg);
      });
    }
  }

  private String transcribeGemini(byte[] wavData, String apiKey) throws Exception {
    String urlStr = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + apiKey;
    URL url = new URL(urlStr);
    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
    conn.setRequestMethod("POST");
    conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
    conn.setConnectTimeout(8000);
    conn.setReadTimeout(15000);
    conn.setDoOutput(true);

    JSONObject req = new JSONObject();
    JSONArray contents = new JSONArray();
    JSONObject contentObj = new JSONObject();
    contentObj.put("role", "user");

    JSONArray parts = new JSONArray();

    JSONObject textPart = new JSONObject();
    textPart.put("text", "استمع للتسجيل الصوتي باللغة العربية (بما فيها اللهجة الأردنية/العامية) وأعد النص المنطوق فقط بالعربية بدون أي شرح أو علامات تنسيق أو إضافات.");
    parts.put(textPart);

    JSONObject inlineData = new JSONObject();
    inlineData.put("mimeType", "audio/wav");
    inlineData.put("data", Base64.encodeToString(wavData, Base64.NO_WRAP));

    JSONObject audioPart = new JSONObject();
    audioPart.put("inlineData", inlineData);
    parts.put(audioPart);

    contentObj.put("parts", parts);
    contents.put(contentObj);
    req.put("contents", contents);

    JSONObject genConfig = new JSONObject();
    genConfig.put("temperature", 0.0);
    req.put("generationConfig", genConfig);

    byte[] body = req.toString().getBytes(StandardCharsets.UTF_8);
    conn.setFixedLengthStreamingMode(body.length);
    try (OutputStream os = conn.getOutputStream()) {
      os.write(body);
    }

    int code = conn.getResponseCode();
    if (code >= 200 && code < 300) {
      String response = readStream(conn.getInputStream());
      JSONObject respJson = new JSONObject(response);
      JSONArray candidates = respJson.optJSONArray("candidates");
      if (candidates != null && candidates.length() > 0) {
        JSONObject cand = candidates.getJSONObject(0);
        JSONObject cont = cand.optJSONObject("content");
        if (cont != null) {
          JSONArray cParts = cont.optJSONArray("parts");
          if (cParts != null && cParts.length() > 0) {
            String text = cParts.getJSONObject(0).optString("text", "").trim();
            text = text.replaceAll("^```[a-zA-Z]*\\s*", "").replaceAll("\\s*```$", "").trim();
            if (text.startsWith("\"") && text.endsWith("\"") && text.length() > 1) {
              text = text.substring(1, text.length() - 1).trim();
            }
            return text;
          }
        }
      }
      return null;
    } else {
      String errBody = readStream(conn.getErrorStream());
      throw new Exception("HTTP " + code + ": " + errBody);
    }
  }

  private String transcribeGroq(byte[] wavData, String apiKey) throws Exception {
    String boundary = "===Boundary" + System.currentTimeMillis() + "===";
    URL url = new URL("https://api.groq.com/openai/v1/audio/transcriptions");
    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
    conn.setRequestMethod("POST");
    conn.setRequestProperty("Authorization", "Bearer " + apiKey);
    conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
    conn.setConnectTimeout(8000);
    conn.setReadTimeout(15000);
    conn.setDoOutput(true);

    OutputStream out = conn.getOutputStream();
    PrintWriter writer = new PrintWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8), true);

    // 1. model
    writer.append("--").append(boundary).append("\r\n");
    writer.append("Content-Disposition: form-data; name=\"model\"\r\n\r\n");
    writer.append("whisper-large-v3-turbo\r\n");
    writer.flush();

    // 2. language
    writer.append("--").append(boundary).append("\r\n");
    writer.append("Content-Disposition: form-data; name=\"language\"\r\n\r\n");
    writer.append("ar\r\n");
    writer.flush();

    // 3. response_format
    writer.append("--").append(boundary).append("\r\n");
    writer.append("Content-Disposition: form-data; name=\"response_format\"\r\n\r\n");
    writer.append("json\r\n");
    writer.flush();

    // 4. audio file
    writer.append("--").append(boundary).append("\r\n");
    writer.append("Content-Disposition: form-data; name=\"file\"; filename=\"audio.wav\"\r\n");
    writer.append("Content-Type: audio/wav\r\n\r\n");
    writer.flush();

    out.write(wavData);
    out.flush();

    writer.append("\r\n");
    writer.append("--").append(boundary).append("--\r\n");
    writer.flush();
    writer.close();

    int code = conn.getResponseCode();
    if (code >= 200 && code < 300) {
      String response = readStream(conn.getInputStream());
      JSONObject respJson = new JSONObject(response);
      return respJson.optString("text", "").trim();
    } else {
      String errBody = readStream(conn.getErrorStream());
      throw new Exception("HTTP " + code + ": " + errBody);
    }
  }

  private String readStream(InputStream is) {
    if (is == null) return "";
    try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
      byte[] buf = new byte[2048];
      int n;
      while ((n = is.read(buf)) != -1) {
        baos.write(buf, 0, n);
      }
      return baos.toString(StandardCharsets.UTF_8.name());
    } catch (Exception e) {
      return "";
    }
  }

  // --------------------------------------------------------------------------
  // WAV Header Formatter
  // --------------------------------------------------------------------------

  public static byte[] pcmToWav(byte[] pcmData, int sampleRate, int channels, int bitsPerSample) {
    int totalAudioLen = pcmData.length;
    int totalDataLen = totalAudioLen + 36;
    int byteRate = sampleRate * channels * (bitsPerSample / 8);
    int blockAlign = channels * (bitsPerSample / 8);

    byte[] header = new byte[44];
    header[0] = 'R'; header[1] = 'I'; header[2] = 'F'; header[3] = 'F';
    header[4] = (byte) (totalDataLen & 0xff);
    header[5] = (byte) ((totalDataLen >> 8) & 0xff);
    header[6] = (byte) ((totalDataLen >> 16) & 0xff);
    header[7] = (byte) ((totalDataLen >> 24) & 0xff);
    header[8] = 'W'; header[9] = 'A'; header[10] = 'V'; header[11] = 'E';
    header[12] = 'f'; header[13] = 'm'; header[14] = 't'; header[15] = ' ';
    header[16] = 16; header[17] = 0; header[18] = 0; header[19] = 0; // Subchunk1Size
    header[20] = 1; header[21] = 0; // AudioFormat (PCM)
    header[22] = (byte) channels; header[23] = 0;
    header[24] = (byte) (sampleRate & 0xff);
    header[25] = (byte) ((sampleRate >> 8) & 0xff);
    header[26] = (byte) ((sampleRate >> 16) & 0xff);
    header[27] = (byte) ((sampleRate >> 24) & 0xff);
    header[28] = (byte) (byteRate & 0xff);
    header[29] = (byte) ((byteRate >> 8) & 0xff);
    header[30] = (byte) ((byteRate >> 16) & 0xff);
    header[31] = (byte) ((byteRate >> 24) & 0xff);
    header[32] = (byte) blockAlign; header[33] = 0;
    header[34] = (byte) bitsPerSample; header[35] = 0;
    header[36] = 'd'; header[37] = 'a'; header[38] = 't'; header[39] = 'a';
    header[40] = (byte) (totalAudioLen & 0xff);
    header[41] = (byte) ((totalAudioLen >> 8) & 0xff);
    header[42] = (byte) ((totalAudioLen >> 16) & 0xff);
    header[43] = (byte) ((totalAudioLen >> 24) & 0xff);

    byte[] wav = new byte[44 + totalAudioLen];
    System.arraycopy(header, 0, wav, 0, 44);
    System.arraycopy(pcmData, 0, wav, 44, totalAudioLen);
    return wav;
  }
}
