package io.github.kesh2k.keshcar;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * In-App OTA Updater for Kesh Car Launcher via GitHub Releases.
 * Supports silent update checks on startup and interactive update/install.
 */
public class AppUpdater {
  private static final String TAG = "AppUpdater";
  public static final String UPDATE_MANIFEST_URL =
      "https://github.com/manakkesh-debug/kesh-car-launcher/releases/download/latest/update.json";

  private static final ExecutorService executor = Executors.newSingleThreadExecutor();
  private static final Handler mainHandler = new Handler(Looper.getMainLooper());
  private static File pendingInstallApk = null;

  public interface UpdateCheckCallback {
    void onResult(boolean hasUpdate, int newVersionCode, String newVersionName, String apkUrl);
  }

  /**
   * Check for updates silently in the background (e.g. upon app launch).
   */
  public static void checkUpdateSilent(Context context, UpdateCheckCallback callback) {
    if (!isNetworkConnected(context)) {
      if (callback != null) {
        mainHandler.post(() -> callback.onResult(false, 0, null, null));
      }
      return;
    }

    executor.execute(() -> {
      try {
        JSONObject json = fetchUpdateManifest();
        if (json == null) {
          if (callback != null) {
            mainHandler.post(() -> callback.onResult(false, 0, null, null));
          }
          return;
        }

        int remoteVersionCode = json.optInt("versionCode", 0);
        String remoteVersionName = json.optString("versionName", "");
        String apkUrl = json.optString("apkUrl", "");

        int currentVersionCode = BuildConfig.VERSION_CODE;
        boolean hasUpdate = remoteVersionCode > currentVersionCode && !apkUrl.isEmpty();

        if (callback != null) {
          mainHandler.post(() -> callback.onResult(hasUpdate, remoteVersionCode, remoteVersionName, apkUrl));
        }
      } catch (Exception e) {
        Log.e(TAG, "Silent update check failed: " + e.getMessage());
        if (callback != null) {
          mainHandler.post(() -> callback.onResult(false, 0, null, null));
        }
      }
    });
  }

  /**
   * Manual update check triggered by clicking the update icon.
   */
  public static void checkUpdate(Activity activity, boolean silent) {
    if (activity == null || activity.isFinishing()) return;

    if (!isNetworkConnected(activity)) {
      if (!silent) {
        Toast.makeText(activity, "لا يوجد اتصال بالإنترنت للتحقق من التحديثات", Toast.LENGTH_SHORT).show();
      }
      return;
    }

    if (!silent) {
      Toast.makeText(activity, "جاري التحقق من وجود تحديثات...", Toast.LENGTH_SHORT).show();
    }

    executor.execute(() -> {
      try {
        JSONObject json = fetchUpdateManifest();
        if (json == null) {
          if (!silent) {
            mainHandler.post(() -> Toast.makeText(activity, "تعذر جلب بيانات التحديث حالياً", Toast.LENGTH_SHORT).show());
          }
          return;
        }

        int remoteVersionCode = json.optInt("versionCode", 0);
        String remoteVersionName = json.optString("versionName", "");
        String apkUrl = json.optString("apkUrl", "");
        int currentVersionCode = BuildConfig.VERSION_CODE;

        mainHandler.post(() -> {
          if (activity.isFinishing()) return;
          if (remoteVersionCode > currentVersionCode && !apkUrl.isEmpty()) {
            showUpdateDialog(activity, remoteVersionCode, remoteVersionName, apkUrl);
          } else {
            if (!silent) {
              Toast.makeText(activity, "التطبيق محدّث لآخر إصدار (v" + BuildConfig.VERSION_NAME + ")", Toast.LENGTH_SHORT).show();
            }
          }
        });
      } catch (Exception e) {
        Log.e(TAG, "Manual update check failed: " + e.getMessage());
        if (!silent) {
          mainHandler.post(() -> Toast.makeText(activity, "خطأ أثناء التحقق: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        }
      }
    });
  }

  /**
   * Fetches the update manifest JSON following any HTTP redirects (e.g. GitHub to AWS S3).
   */
  private static JSONObject fetchUpdateManifest() {
    String urlStr = UPDATE_MANIFEST_URL + "?t=" + System.currentTimeMillis();
    HttpURLConnection conn = null;
    BufferedReader reader = null;
    try {
      conn = openConnectionWithRedirects(urlStr, 15000);
      if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
        Log.w(TAG, "HTTP error: " + conn.getResponseCode());
        return null;
      }

      reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
      StringBuilder sb = new StringBuilder();
      String line;
      while ((line = reader.readLine()) != null) {
        sb.append(line);
      }
      return new JSONObject(sb.toString());
    } catch (Exception e) {
      Log.e(TAG, "Error fetching update manifest: " + e.getMessage());
      return null;
    } finally {
      if (reader != null) {
        try { reader.close(); } catch (Exception ignored) {}
      }
      if (conn != null) {
        conn.disconnect();
      }
    }
  }

  /**
   * Opens an HttpURLConnection and safely follows HTTP 301/302/303/307/308 redirects.
   */
  private static HttpURLConnection openConnectionWithRedirects(String initialUrl, int timeoutMs) throws IOException {
    String currentUrl = initialUrl;
    int redirects = 0;
    while (redirects < 6) {
      URL u = new URL(currentUrl);
      HttpURLConnection conn = (HttpURLConnection) u.openConnection();
      conn.setConnectTimeout(timeoutMs);
      conn.setReadTimeout(timeoutMs);
      conn.setInstanceFollowRedirects(true);
      conn.setRequestProperty("User-Agent", "KeshCarLauncher/" + BuildConfig.VERSION_NAME);

      int code = conn.getResponseCode();
      if (code == HttpURLConnection.HTTP_MOVED_PERM || code == HttpURLConnection.HTTP_MOVED_TEMP
          || code == 307 || code == 308) {
        String loc = conn.getHeaderField("Location");
        conn.disconnect();
        if (loc == null || loc.isEmpty()) {
          throw new IOException("Redirect without Location header");
        }
        currentUrl = loc;
        redirects++;
        continue;
      }
      return conn;
    }
    throw new IOException("Too many HTTP redirects: " + redirects);
  }

  /**
   * Shows a semi-transparent Arabic update dialog with download progress bar.
   */
  public static void showUpdateDialog(Activity activity, int newVersionCode, String newVersionName, String apkUrl) {
    if (activity == null || activity.isFinishing()) return;

    final Dialog dialog = new Dialog(activity);
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

    float d = activity.getResources().getDisplayMetrics().density;
    int dp12 = (int) (12 * d), dp16 = (int) (16 * d), dp20 = (int) (20 * d), dp24 = (int) (24 * d);

    LinearLayout container = new LinearLayout(activity);
    container.setOrientation(LinearLayout.VERTICAL);
    container.setPadding(dp24, dp20, dp24, dp20);
    container.setGravity(Gravity.CENTER_HORIZONTAL);

    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0xE60B1220); // Dark luxury glass
    bg.setCornerRadius(18 * d);
    bg.setStroke((int) (1.5f * d), 0x5538BDF8); // Subtle cyan border
    container.setBackground(bg);

    // Header layout (Icon + Title)
    LinearLayout header = new LinearLayout(activity);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);

    ImageView ivIcon = new ImageView(activity);
    ivIcon.setImageDrawable(new Home.Glyph(Home.Glyph.UPDATE, 0xFF38BDF8));
    header.addView(ivIcon, new LinearLayout.LayoutParams((int) (28 * d), (int) (28 * d)));

    TextView tvTitle = new TextView(activity);
    tvTitle.setText("يتوفر تحديث جديد للّانشر");
    tvTitle.setTextColor(0xFF38BDF8);
    tvTitle.setTextSize(18);
    tvTitle.setTypeface(Typeface.create("sans-serif-bold", Typeface.BOLD));
    tvTitle.setPadding((int) (12 * d), 0, 0, 0);
    header.addView(tvTitle);
    container.addView(header);

    // Message details
    TextView tvMsg = new TextView(activity);
    tvMsg.setText("الإصدار الجديد: " + newVersionName + " (Build " + newVersionCode + ")\n"
        + "الإصدار الحالي: " + BuildConfig.VERSION_NAME + " (Build " + BuildConfig.VERSION_CODE + ")\n\n"
        + "هل تريد تحميل وتثبيت التحديث الآن؟");
    tvMsg.setTextColor(0xFFE2E8F0);
    tvMsg.setTextSize(14);
    tvMsg.setLineSpacing(0, 1.25f);
    tvMsg.setPadding(0, dp16, 0, dp16);
    container.addView(tvMsg);

    // Download Progress Section (initially hidden)
    final LinearLayout progressBox = new LinearLayout(activity);
    progressBox.setOrientation(LinearLayout.VERTICAL);
    progressBox.setVisibility(View.GONE);
    progressBox.setPadding(0, dp12, 0, dp16);

    final TextView tvProgress = new TextView(activity);
    tvProgress.setText("جاري التحميل... 0%");
    tvProgress.setTextColor(0xFF38BDF8);
    tvProgress.setTextSize(13);
    progressBox.addView(tvProgress);

    final ProgressBar progressBar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
    progressBar.setMax(100);
    progressBar.setProgress(0);
    progressBar.setIndeterminate(false);
    LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (10 * d));
    pblp.topMargin = (int) (6 * d);
    progressBox.addView(progressBar, pblp);
    container.addView(progressBox);

    // Action Buttons
    final LinearLayout buttonRow = new LinearLayout(activity);
    buttonRow.setOrientation(LinearLayout.HORIZONTAL);
    buttonRow.setGravity(Gravity.END);

    Button btnCancel = new Button(activity);
    btnCancel.setText("لاحقاً");
    btnCancel.setTextColor(0xFF94A3B8);
    btnCancel.setTextSize(14);
    GradientDrawable cancelBg = new GradientDrawable();
    cancelBg.setColor(0x331E293B);
    cancelBg.setCornerRadius(10 * d);
    cancelBg.setStroke((int) (1 * d), 0x22FFFFFF);
    btnCancel.setBackground(cancelBg);
    btnCancel.setPadding(dp16, (int) (8 * d), dp16, (int) (8 * d));
    btnCancel.setOnClickListener(v -> dialog.dismiss());
    buttonRow.addView(btnCancel);

    Button btnInstall = new Button(activity);
    btnInstall.setText("تحميل وتثبيت الآن");
    btnInstall.setTextColor(Color.WHITE);
    btnInstall.setTextSize(14);
    btnInstall.setTypeface(Typeface.create("sans-serif-bold", Typeface.BOLD));
    GradientDrawable installBg = new GradientDrawable();
    installBg.setColor(0xFF0284C7);
    installBg.setCornerRadius(10 * d);
    btnInstall.setBackground(installBg);
    btnInstall.setPadding(dp20, (int) (8 * d), dp20, (int) (8 * d));
    LinearLayout.LayoutParams bilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    bilp.leftMargin = dp12;
    buttonRow.addView(btnInstall, bilp);

    container.addView(buttonRow);

    btnInstall.setOnClickListener(v -> {
      btnInstall.setEnabled(false);
      btnCancel.setEnabled(false);
      progressBox.setVisibility(View.VISIBLE);

      startDownloadAndInstall(activity, dialog, apkUrl, progressBar, tvProgress);
    });

    dialog.setContentView(container, new ViewGroup.LayoutParams((int) (480 * d), ViewGroup.LayoutParams.WRAP_CONTENT));
    if (dialog.getWindow() != null) {
      dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }
    dialog.setCanceledOnTouchOutside(false);
    dialog.show();
  }

  /**
   * Downloads the APK file in the background, updating UI progress, then triggers package installation.
   */
  private static void startDownloadAndInstall(Activity activity, Dialog dialog, String apkUrl,
                                              ProgressBar progressBar, TextView tvProgress) {
    executor.execute(() -> {
      HttpURLConnection conn = null;
      InputStream is = null;
      FileOutputStream fos = null;
      try {
        conn = openConnectionWithRedirects(apkUrl, 30000);
        int fileLength = conn.getContentLength();
        is = conn.getInputStream();

        File cacheDir = activity.getExternalCacheDir() != null ? activity.getExternalCacheDir() : activity.getCacheDir();
        File updateDir = new File(cacheDir, "updates");
        if (!updateDir.exists()) updateDir.mkdirs();
        File apkFile = new File(updateDir, "kesh-car-launcher.apk");
        if (apkFile.exists()) apkFile.delete();

        fos = new FileOutputStream(apkFile);
        byte[] buffer = new byte[8192];
        long total = 0;
        int count;
        long lastUpdate = 0;

        while ((count = is.read(buffer)) != -1) {
          total += count;
          fos.write(buffer, 0, count);

          long now = System.currentTimeMillis();
          if (fileLength > 0 && now - lastUpdate > 100) {
            lastUpdate = now;
            int progress = (int) (total * 100 / fileLength);
            long totalMb = fileLength / (1024 * 1024);
            long downloadedMb = total / (1024 * 1024);
            mainHandler.post(() -> {
              progressBar.setProgress(progress);
              tvProgress.setText("جاري التحميل... " + progress + "% (" + downloadedMb + "/" + totalMb + " MB)");
            });
          }
        }
        fos.flush();

        mainHandler.post(() -> {
          progressBar.setProgress(100);
          tvProgress.setText("اكتمل التحميل 100%! جاري بدء التثبيت...");
          mainHandler.postDelayed(() -> {
            try {
              if (dialog.isShowing()) dialog.dismiss();
            } catch (Exception ignored) {}
            installApk(activity, apkFile);
          }, 400);
        });

      } catch (Exception e) {
        Log.e(TAG, "Download error: " + e.getMessage(), e);
        mainHandler.post(() -> {
          Toast.makeText(activity, "فشل تحميل التحديث: " + e.getMessage(), Toast.LENGTH_LONG).show();
          try {
            if (dialog.isShowing()) dialog.dismiss();
          } catch (Exception ignored) {}
        });
      } finally {
        if (fos != null) { try { fos.close(); } catch (Exception ignored) {} }
        if (is != null) { try { is.close(); } catch (Exception ignored) {} }
        if (conn != null) { conn.disconnect(); }
      }
    });
  }

  /**
   * Initiates package installation via FileProvider and Intent.ACTION_VIEW.
   * Handles Android 8.0+ unknown app sources permission if needed.
   */
  public static void installApk(Activity activity, File apkFile) {
    if (activity == null || activity.isFinishing()) return;
    if (apkFile == null || !apkFile.exists()) {
      Toast.makeText(activity, "ملف التحديث غير موجود", Toast.LENGTH_SHORT).show();
      return;
    }

    // Android 8.0+ permission check
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      if (!activity.getPackageManager().canRequestPackageInstalls()) {
        pendingInstallApk = apkFile;
        Toast.makeText(activity, "يرجى تفعيل خيار 'السماح بالتثبيت من هذا المصدر' للتحديث المباشر", Toast.LENGTH_LONG).show();
        try {
          Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
          intent.setData(Uri.parse("package:" + activity.getPackageName()));
          activity.startActivity(intent);
        } catch (Exception e) {
          Intent secIntent = new Intent(Settings.ACTION_SECURITY_SETTINGS);
          activity.startActivity(secIntent);
        }
        return;
      }
    }

    try {
      Uri apkUri = FileProvider.getUriForFile(
          activity,
          activity.getPackageName() + ".fileprovider",
          apkFile
      );
      Intent intent = new Intent(Intent.ACTION_VIEW);
      intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
      intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
      activity.startActivity(intent);
    } catch (Exception e) {
      Log.e(TAG, "Installation failed: " + e.getMessage(), e);
      Toast.makeText(activity, "فشل فتح شاشة التثبيت: " + e.getMessage(), Toast.LENGTH_LONG).show();
    }
  }

  /**
   * Checks if an install was pending while user was granting permission in Settings.
   */
  public static void checkPendingInstall(Activity activity) {
    if (pendingInstallApk != null && pendingInstallApk.exists()) {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || activity.getPackageManager().canRequestPackageInstalls()) {
        File apk = pendingInstallApk;
        pendingInstallApk = null;
        installApk(activity, apk);
      }
    }
  }

  private static boolean isNetworkConnected(Context context) {
    try {
      ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
      if (cm == null) return false;
      NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
      return activeNetwork != null && activeNetwork.isConnected();
    } catch (Exception e) {
      return false;
    }
  }
}
