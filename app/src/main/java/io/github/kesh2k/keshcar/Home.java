package io.github.kesh2k.keshcar;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.AssetFileDescriptor;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Kesh Car: Modern Luxury Automotive Cockpit Launcher for BAIC Beijing U5 Plus
 * True Fullscreen 1920x720 @ 160dpi with Fullscreen Video Background.
 */
public class Home extends Activity implements LocationListener {

  private static final float VIDEO_ZOOM_FACTOR = 1.05f;
  static final int BG_COLOR = 0xFF060911; // Dark obsidian #060911
  static final int CARD_BG = 0x400B1220; // 75% transparent (25% opacity dark obsidian glass)
  static final int CARD_BORDER = 0x35FFFFFF; // Subtle soft border
  static final int ACCENT_CYAN = 0xFF06B6D4;
  static final int ACCENT_BLUE = 0xFF38BDF8;
  static final int ACCENT_RED = 0xFFEF4444;
  static final int ACCENT_AMBER = 0xFFF59E0B;
  static final int ACCENT_GREEN = 0xFF10B981;
  static final int TXT_PRIMARY = 0xFFFFFFFF;
  static final int TXT_MUTED = 0xFFCBD5E1;

  static float density = 1.0f;

  final Handler ui = new Handler(Looper.getMainLooper());
  SharedPreferences prefs;

  // Root and Video Background
  FrameLayout root;
  ImageView fallbackBg;
  TextureView textureView;
  MediaPlayer mediaPlayer;
  int videoWidth = 0;
  int videoHeight = 0;
  boolean isVideoPrepared = false;

  // Dialog Overlays & Floating Mic Button
  FrameLayout drawerOverlay;
  FrameLayout volumeOverlay;
  ImageView floatingMicBtn;

  // Voice Assistant elements
  private static final int REQ_AUDIO_PERMISSION = 2001;
  VoiceCommandEngine voiceEngine;
  FrameLayout voiceOverlay;
  TextView tvVoiceStatus;
  TextView tvVoiceCapturedText;
  TextView tvVoiceActionFeedback;
  ImageView ivVoiceIcon;
  ValueAnimator micPulseAnim;

  // Top Bar elements (Enlarged)
  TextView tvDate, tvTime, tvWifiStatus, tvBtStatus, tvVolStatus, tvBatteryStatus, tvUpdateStatus;
  ImageView ivWifi, ivBt, ivVol, ivUpdate;
  View updateBadgeDot;

  // Vertical Gear indicator (P R N D)
  TextView gearP, gearR, gearN, gearD;
  String currentGear = "P";
  float currentSpeedKmH = 0f;

  // 3 Vertical Mirroring shortcuts
  View tileAndroidAuto, tileCarPlay, tileCarbitLink;
  TextView tvMirror0, tvMirror1, tvMirror2;
  ImageView ivMirror0, ivMirror1, ivMirror2;

  // Music Player elements
  VinylDiscView vinylDisc;
  TextView tvSongTitle, tvSongArtist;
  View musicProgress;
  ImageView btnPrev, btnPlay, btnNext;
  MediaSessionManager msm;
  MediaController mediaCtl;
  ComponentName listenerComp;
  boolean isPlaying = false;

  // AC detailed controls
  boolean acPower = true;
  float acTemp = 22.0f;
  int acFan = 3;
  ImageView ivAcPower;
  TextView tvAcTemp;
  TextView tvAcFan;

  // Bottom Dock Bar elements
  LinearLayout dockContainer;
  LinearLayout acControlUnit;
  View btnOriginal;

  // System managers
  LocationManager lm;
  AudioManager am;
  WifiManager wm;
  BluetoothAdapter btAdapter;
  final Set<String> btConnectedNames = new LinkedHashSet<>();

  // Default Mirroring app candidates {package, activity}
  static final String[][] MIRROR_CANDIDATES_AUTO = {
      {"com.google.android.projection.gearhead", null},
      {"com.zjinnova.zlink", null},
      {"com.suding.speedplay", null}
  };
  static final String[][] MIRROR_CANDIDATES_CARPLAY = {
      {"com.zjinnova.zlink", null},
      {"com.autokit.carplay", null},
      {"cn.manstep.phonemirror", null},
      {"com.carplay", null}
  };
  static final String[][] MIRROR_CANDIDATES_CARBIT = {
      {"com.carbit.easyshare", null},
      {"com.carbit.carlink", null},
      {"com.carbit.easyshare.car", null},
      {"com.ecarx.carlink", null}
  };

  // Default Dock candidates {package, activity} for slots 0..8
  static final String[][] DOCK_DEFAULTS = {
      {"com.baic.infotainment", "com.baic.infotainment.MainActivity"},                             // 0: Car
      {"com.pateo.bjev.airconditioner", "com.pateo.bjev.airconditioner.activity.AirconditionActivity"}, // 1: AC
      {"com.jancar.bluetooth", "com.jancar.bluetooth.activity.MainActivity"},                       // 2: Phone
      {"com.autonavi.amapauto", null},                                                             // 3: Nav
      {"com.jancar.dvr", null},                                                                    // 4: DashCam
      {"com.pateo.bjev.music", "com.pateo.bjev.music.MainActivity"},                               // 5: Media
      {"com.jancar.radio", null},                                                                  // 6: Radio
      {"com.jancar.video", null},                                                                  // 7: Videos
      {"com.pateo.bjev.settings", "com.pateo.bjev.settings.MainActivity"}                          // 8: Settings
  };

  // --------------------------------------------------------------------------
  // Lifecycle & True Fullscreen
  // --------------------------------------------------------------------------

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    requestWindowFeature(Window.FEATURE_NO_TITLE);
    getWindow().setFlags(
        WindowManager.LayoutParams.FLAG_FULLSCREEN,
        WindowManager.LayoutParams.FLAG_FULLSCREEN
    );

    density = getResources().getDisplayMetrics().density;
    prefs = getSharedPreferences("kesh_car_prefs", MODE_PRIVATE);
    acPower = prefs.getBoolean("ac_power", true);
    acTemp = prefs.getFloat("ac_temp", 22.0f);
    acFan = prefs.getInt("ac_fan", 3);

    lm = (LocationManager) getSystemService(LOCATION_SERVICE);
    am = (AudioManager) getSystemService(AUDIO_SERVICE);
    wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
    btAdapter = BluetoothAdapter.getDefaultAdapter();
    msm = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
    listenerComp = new ComponentName(this, MediaListener.class);

    setContentView(buildDashboard());
    immersive();
    initVoiceCommandEngine();
    startLocationUpdates();
    startMediaSessionListener();
    startReceivers();
    updateVolumeDisplay();
    updateClockAndDate();
    updateStatusNetwork();
    updateAcUi();

    // Silent background check for OTA updates on launch
    AppUpdater.checkUpdateSilent(this, (hasUpdate, newCode, newName, url) -> {
      if (hasUpdate && updateBadgeDot != null) {
        updateBadgeDot.setVisibility(View.VISIBLE);
      }
    });
  }

  @Override
  protected void onResume() {
    super.onResume();
    immersive();
    AppUpdater.checkPendingInstall(this);
    if (mediaPlayer != null && isVideoPrepared) {
      try {
        mediaPlayer.start();
      } catch (Exception ignored) {}
    }
    updateVolumeDisplay();
    updateStatusNetwork();
    refreshMediaState();
    updateAcUi();
  }

  @Override
  protected void onPause() {
    super.onPause();
    if (mediaPlayer != null && isVideoPrepared) {
      try {
        if (mediaPlayer.isPlaying()) mediaPlayer.pause();
      } catch (Exception ignored) {}
    }
    if (voiceEngine != null && voiceEngine.isRecording()) {
      voiceEngine.stopRecording();
      hideVoiceOverlay();
    }
  }

  @Override
  protected void onDestroy() {
    if (mediaPlayer != null) {
      try {
        mediaPlayer.stop();
        mediaPlayer.reset();
        mediaPlayer.release();
      } catch (Exception ignored) {}
      mediaPlayer = null;
    }
    if (voiceEngine != null) {
      voiceEngine.release();
      voiceEngine = null;
    }
    stopMicPulseAnimation();
    super.onDestroy();
  }

  @Override
  public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (hasFocus) {
      immersive();
    }
  }

  @Override
  public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    if (requestCode == REQ_AUDIO_PERMISSION) {
      if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
        startVoiceAssistantListening();
      } else {
        Toast.makeText(this, getString(R.string.voice_need_permission), Toast.LENGTH_LONG).show();
      }
    }
  }

  @Override
  public void onBackPressed() {
    if (voiceOverlay != null && voiceOverlay.getVisibility() == View.VISIBLE) {
      hideVoiceOverlay();
      return;
    }
    if (drawerOverlay != null && drawerOverlay.getVisibility() == View.VISIBLE) {
      drawerOverlay.setVisibility(View.GONE);
      return;
    }
    if (volumeOverlay != null && volumeOverlay.getVisibility() == View.VISIBLE) {
      volumeOverlay.setVisibility(View.GONE);
      return;
    }
    super.onBackPressed();
  }

  void immersive() {
    getWindow().getDecorView().setSystemUiVisibility(
        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
  }

  // --------------------------------------------------------------------------
  // Master Layout Builder (Full-Screen Video Layer + Edge Vignette + 75% Glass UI)
  // --------------------------------------------------------------------------

  View buildDashboard() {
    root = new FrameLayout(this);
    root.setBackgroundColor(BG_COLOR);

    // 1. Fallback / Poster Layer (FitCenter with #060911 background) to prevent black flash
    fallbackBg = new ImageView(this);
    fallbackBg.setImageResource(R.drawable.beijing_u5_plus);
    fallbackBg.setScaleType(ImageView.ScaleType.FIT_CENTER);
    fallbackBg.setBackgroundColor(BG_COLOR);
    root.addView(fallbackBg, new FrameLayout.LayoutParams(-1, -1));

    // 2. TextureView for Fullscreen Video Background
    textureView = new TextureView(this);
    textureView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
      @Override
      public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
        initVideoPlayer(new Surface(surface), width, height);
      }

      @Override
      public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
        updateTextureViewTransform(width, height);
      }

      @Override
      public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
        if (mediaPlayer != null) {
          try {
            mediaPlayer.setSurface(null);
          } catch (Exception ignored) {}
        }
        return true;
      }

      @Override
      public void onSurfaceTextureUpdated(SurfaceTexture surface) {
        // Video frames are rendering smoothly
      }
    });
    root.addView(textureView, new FrameLayout.LayoutParams(-1, -1));

    // 2.5 Edge Vignette (smooth gradient from #FF060911 on edges to transparent)
    View leftVignette = new View(this);
    leftVignette.setClickable(false);
    leftVignette.setFocusable(false);
    GradientDrawable lgd = new GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT,
        new int[]{0xFF060911, 0xEE060911, 0x99060911, 0x00060911}
    );
    leftVignette.setBackground(lgd);
    FrameLayout.LayoutParams lvLp = new FrameLayout.LayoutParams(dp(360), -1);
    lvLp.gravity = Gravity.LEFT;
    root.addView(leftVignette, lvLp);

    View rightVignette = new View(this);
    rightVignette.setClickable(false);
    rightVignette.setFocusable(false);
    GradientDrawable rgd = new GradientDrawable(
        GradientDrawable.Orientation.RIGHT_LEFT,
        new int[]{0xFF060911, 0xEE060911, 0x99060911, 0x00060911}
    );
    rightVignette.setBackground(rgd);
    FrameLayout.LayoutParams rvLp = new FrameLayout.LayoutParams(dp(360), -1);
    rvLp.gravity = Gravity.RIGHT;
    root.addView(rightVignette, rvLp);

    // 3. UI Container floating above the video with 75% Transparency
    LinearLayout main = new LinearLayout(this);
    main.setOrientation(LinearLayout.VERTICAL);
    main.setPadding(dp(12), dp(8), dp(12), dp(8));
    root.addView(main, new FrameLayout.LayoutParams(-1, -1));

    // Top Bar (Enlarged, height: 54dp)
    main.addView(buildTopBar(), new LinearLayout.LayoutParams(-1, dp(54)));

    // Middle Row (takes remaining height via layout_weight = 1.0f)
    LinearLayout middleRow = buildMiddleStageRow();
    LinearLayout.LayoutParams mrLp = new LinearLayout.LayoutParams(-1, 0, 1.0f);
    mrLp.topMargin = dp(8);
    mrLp.bottomMargin = dp(8);
    main.addView(middleRow, mrLp);

    // Bottom Dock Bar (height: 74dp)
    main.addView(buildBottomDockBar(), new LinearLayout.LayoutParams(-1, dp(74)));

    // 4. Floating Draggable Circular Mic Button
    buildFloatingMicButton();

    // 5. Floating Voice Assistant Overlay Card
    buildVoiceOverlay();

    return root;
  }

  // --------------------------------------------------------------------------
  // Full-Screen Video Background Engine (FitHeight via Matrix + Zoom Factor)
  // --------------------------------------------------------------------------

  void initVideoPlayer(Surface surface, int width, int height) {
    try {
      if (mediaPlayer == null) {
        mediaPlayer = new MediaPlayer();
      } else {
        mediaPlayer.reset();
      }

      mediaPlayer.setSurface(surface);
      mediaPlayer.setVolume(0f, 0f); // Completely muted, no audio focus requested!
      mediaPlayer.setLooping(true);  // Infinite seamless loop

      AssetFileDescriptor afd = getResources().openRawResourceFd(R.raw.car_bg);
      if (afd != null) {
        mediaPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
        afd.close();
      }

      mediaPlayer.setOnPreparedListener(mp -> {
        isVideoPrepared = true;
        videoWidth = mp.getVideoWidth();
        videoHeight = mp.getVideoHeight();
        updateTextureViewTransform(textureView.getWidth(), textureView.getHeight());
        mp.start();
      });

      mediaPlayer.setOnVideoSizeChangedListener((mp, vw, vh) -> {
        videoWidth = vw;
        videoHeight = vh;
        updateTextureViewTransform(textureView.getWidth(), textureView.getHeight());
      });

      mediaPlayer.setOnErrorListener((mp, what, extra) -> true);
      mediaPlayer.prepareAsync();
    } catch (Exception e) {
      e.printStackTrace();
    }
  }

  void updateTextureViewTransform(int viewWidth, int viewHeight) {
    if (videoWidth == 0 || videoHeight == 0 || viewWidth == 0 || viewHeight == 0) return;
    float scale = ((float) viewHeight / (float) videoHeight) * VIDEO_ZOOM_FACTOR;
    float scaleX = (videoWidth * scale) / (float) viewWidth;
    float scaleY = (videoHeight * scale) / (float) viewHeight;

    Matrix matrix = new Matrix();
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f);
    textureView.setTransform(matrix);
  }

  // --------------------------------------------------------------------------
  // 1. Top Bar (Enlarged Elements for Easy Sight & Touch)
  // --------------------------------------------------------------------------

  View buildTopBar() {
    LinearLayout top = new LinearLayout(this);
    top.setOrientation(LinearLayout.HORIZONTAL);
    top.setGravity(Gravity.CENTER_VERTICAL);

    // Left: BAIC CONNECT + Battery Status
    LinearLayout leftBox = new LinearLayout(this);
    leftBox.setGravity(Gravity.CENTER_VERTICAL);

    TextView baicTxt = text(19, ACCENT_RED, "sans-serif-black");
    baicTxt.setText("BAIC ");
    leftBox.addView(baicTxt);

    TextView connectTxt = text(19, ACCENT_BLUE, "sans-serif-black");
    connectTxt.setText("CONNECT");
    connectTxt.setLetterSpacing(0.08f);
    leftBox.addView(connectTxt);

    // Battery / System Voltage Capsule (Enlarged)
    LinearLayout battCapsule = glassCapsule(dp(16));
    battCapsule.setPadding(dp(14), dp(6), dp(14), dp(6));
    LinearLayout.LayoutParams bcp = new LinearLayout.LayoutParams(-2, -2);
    bcp.leftMargin = dp(16);
    battCapsule.setLayoutParams(bcp);

    ImageView ivBatt = new ImageView(this);
    ivBatt.setImageDrawable(new Glyph(Glyph.BATTERY, 0xFF38BDF8));
    battCapsule.addView(ivBatt, new LinearLayout.LayoutParams(dp(22), dp(22)));

    tvBatteryStatus = text(15, TXT_PRIMARY, "sans-serif-bold");
    tvBatteryStatus.setText("14.2 V");
    tvBatteryStatus.setPadding(dp(8), 0, 0, 0);
    battCapsule.addView(tvBatteryStatus);
    leftBox.addView(battCapsule);

    top.addView(leftBox, new LinearLayout.LayoutParams(dp(460), -1));

    // Center: Date & Time (Enlarged, Prominent)
    LinearLayout centerBox = new LinearLayout(this);
    centerBox.setOrientation(LinearLayout.VERTICAL);
    centerBox.setGravity(Gravity.CENTER);

    tvDate = text(15, 0xFFE2E8F0, "sans-serif-medium");
    tvDate.setGravity(Gravity.CENTER);
    centerBox.addView(tvDate);

    tvTime = text(26, TXT_PRIMARY, "sans-serif-black");
    tvTime.setGravity(Gravity.CENTER);
    centerBox.addView(tvTime);

    LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -1, 1.0f);
    top.addView(centerBox, cp);

    // Right: Status Badges (Wi-Fi, Bluetooth, Volume - Enlarged)
    LinearLayout rightBox = new LinearLayout(this);
    rightBox.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);

    // Wi-Fi Pill (Enlarged)
    LinearLayout wifiPill = glassCapsule(dp(16));
    wifiPill.setPadding(dp(14), dp(7), dp(16), dp(7));
    ivWifi = new ImageView(this);
    ivWifi.setImageDrawable(new Glyph(Glyph.WIFI, ACCENT_CYAN));
    wifiPill.addView(ivWifi, new LinearLayout.LayoutParams(dp(24), dp(24)));
    tvWifiStatus = text(14, TXT_PRIMARY, "sans-serif-bold");
    tvWifiStatus.setText("Wi-Fi");
    tvWifiStatus.setPadding(dp(8), 0, 0, 0);
    wifiPill.addView(tvWifiStatus);
    wifiPill.setOnClickListener(v -> start(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)));
    press(wifiPill);
    rightBox.addView(wifiPill);

    // Bluetooth Pill (Enlarged)
    LinearLayout btPill = glassCapsule(dp(16));
    btPill.setPadding(dp(14), dp(7), dp(16), dp(7));
    LinearLayout.LayoutParams btlp = new LinearLayout.LayoutParams(-2, -2);
    btlp.leftMargin = dp(12);
    btPill.setLayoutParams(btlp);
    ivBt = new ImageView(this);
    ivBt.setImageDrawable(new Glyph(Glyph.BT, ACCENT_BLUE));
    btPill.addView(ivBt, new LinearLayout.LayoutParams(dp(24), dp(24)));
    tvBtStatus = text(14, TXT_PRIMARY, "sans-serif-bold");
    tvBtStatus.setText("Bluetooth");
    tvBtStatus.setPadding(dp(8), 0, 0, 0);
    btPill.addView(tvBtStatus);
    btPill.setOnClickListener(v -> {
      if (!open("com.jancar.bluetooth", "com.jancar.bluetooth.activity.MainActivity"))
        start(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
    });
    press(btPill);
    rightBox.addView(btPill);

    // Volume Pill (Enlarged)
    LinearLayout volPill = glassCapsule(dp(16));
    volPill.setPadding(dp(14), dp(7), dp(16), dp(7));
    LinearLayout.LayoutParams volp = new LinearLayout.LayoutParams(-2, -2);
    volp.leftMargin = dp(12);
    volPill.setLayoutParams(volp);
    ivVol = new ImageView(this);
    ivVol.setImageDrawable(new Glyph(Glyph.VOL, 0xFFF59E0B));
    volPill.addView(ivVol, new LinearLayout.LayoutParams(dp(24), dp(24)));
    tvVolStatus = text(14, TXT_PRIMARY, "sans-serif-bold");
    tvVolStatus.setText("Vol");
    tvVolStatus.setPadding(dp(8), 0, 0, 0);
    volPill.addView(tvVolStatus);
    volPill.setOnClickListener(v -> showVolumeDialog());
    press(volPill);
    rightBox.addView(volPill);

    // Update Pill (OTA In-App Updater)
    FrameLayout updateContainer = new FrameLayout(this);
    LinearLayout.LayoutParams uclp = new LinearLayout.LayoutParams(-2, -2);
    uclp.leftMargin = dp(12);
    updateContainer.setLayoutParams(uclp);

    LinearLayout updatePill = glassCapsule(dp(16));
    updatePill.setPadding(dp(14), dp(7), dp(16), dp(7));
    ivUpdate = new ImageView(this);
    ivUpdate.setImageDrawable(new Glyph(Glyph.UPDATE, ACCENT_BLUE));
    updatePill.addView(ivUpdate, new LinearLayout.LayoutParams(dp(24), dp(24)));
    tvUpdateStatus = text(14, TXT_PRIMARY, "sans-serif-bold");
    tvUpdateStatus.setText("تحديث");
    tvUpdateStatus.setPadding(dp(8), 0, 0, 0);
    updatePill.addView(tvUpdateStatus);
    updatePill.setOnClickListener(v -> AppUpdater.checkUpdate(Home.this, false));
    press(updatePill);
    updateContainer.addView(updatePill);

    // Green notification badge dot
    updateBadgeDot = new View(this);
    GradientDrawable dotBg = new GradientDrawable();
    dotBg.setShape(GradientDrawable.OVAL);
    dotBg.setColor(0xFF22C55E); // Bright Green
    dotBg.setStroke(dp(1), 0xFF060911);
    updateBadgeDot.setBackground(dotBg);
    FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(9), dp(9));
    dotLp.gravity = Gravity.TOP | Gravity.END;
    dotLp.topMargin = dp(2);
    dotLp.rightMargin = dp(2);
    updateBadgeDot.setLayoutParams(dotLp);
    updateBadgeDot.setVisibility(View.GONE);
    updateContainer.addView(updateBadgeDot);

    rightBox.addView(updateContainer);

    top.addView(rightBox, new LinearLayout.LayoutParams(dp(560), -1));
    return top;
  }

  // --------------------------------------------------------------------------
  // 2. Middle Stage Row (PRND + 3 Mirrors on Left, Open Center Video, Music Card)
  // --------------------------------------------------------------------------

  LinearLayout buildMiddleStageRow() {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);

    // Left Column: PRND bar + 3 Mirroring shortcuts (width: 196dp)
    LinearLayout leftCol = buildLeftControlsColumn();
    row.addView(leftCol, new LinearLayout.LayoutParams(dp(196), -1));

    // Center & Right Area: Open Video Stage with Floating Music Player Card
    LinearLayout centerArea = new LinearLayout(this);
    centerArea.setOrientation(LinearLayout.VERTICAL);
    LinearLayout.LayoutParams cap = new LinearLayout.LayoutParams(0, -1, 1.0f);
    cap.leftMargin = dp(12);
    centerArea.setLayoutParams(cap);

    // Spacer to let the video shine across the screen
    View openSpacer = new View(this);
    centerArea.addView(openSpacer, new LinearLayout.LayoutParams(-1, 0, 1.0f));

    // Music Player Card floating in lower area (75% Transparent glass)
    View musicCard = buildMusicPlayerCard();
    LinearLayout.LayoutParams mclp = new LinearLayout.LayoutParams(dp(480), dp(120));
    mclp.bottomMargin = dp(4);
    centerArea.addView(musicCard, mclp);

    row.addView(centerArea);
    return row;
  }

  LinearLayout buildLeftControlsColumn() {
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.HORIZONTAL);

    // Slim vertical PRND bar (width: 44dp, 75% transparent glass)
    LinearLayout prndBar = createGlassCard(dp(14));
    prndBar.setOrientation(LinearLayout.VERTICAL);
    prndBar.setGravity(Gravity.CENTER_HORIZONTAL);
    prndBar.setPadding(dp(4), dp(8), dp(4), dp(8));

    gearP = createGearBadge("P");
    gearR = createGearBadge("R");
    gearN = createGearBadge("N");
    gearD = createGearBadge("D");

    prndBar.addView(gearP, new LinearLayout.LayoutParams(dp(36), 0, 1.0f));
    prndBar.addView(gearR, new LinearLayout.LayoutParams(dp(36), 0, 1.0f));
    prndBar.addView(gearN, new LinearLayout.LayoutParams(dp(36), 0, 1.0f));
    prndBar.addView(gearD, new LinearLayout.LayoutParams(dp(36), 0, 1.0f));

    gearP.setOnClickListener(v -> setGear("P"));
    gearR.setOnClickListener(v -> setGear("R"));
    gearN.setOnClickListener(v -> setGear("N"));
    gearD.setOnClickListener(v -> setGear("D"));

    col.addView(prndBar, new LinearLayout.LayoutParams(dp(44), -1));

    // 3 Mirroring shortcuts vertical column beside PRND (width: 0, weight: 1.0f)
    LinearLayout mirrorCol = new LinearLayout(this);
    mirrorCol.setOrientation(LinearLayout.VERTICAL);
    LinearLayout.LayoutParams mclp = new LinearLayout.LayoutParams(0, -1, 1.0f);
    mclp.leftMargin = dp(8);
    mirrorCol.setLayoutParams(mclp);

    tileAndroidAuto = createVerticalMirrorCard(0, Glyph.ANDROID_AUTO, 0xFF38BDF8, getString(R.string.android_auto));
    tileCarPlay = createVerticalMirrorCard(1, Glyph.CARPLAY, 0xFF10B981, getString(R.string.apple_carplay));
    tileCarbitLink = createVerticalMirrorCard(2, Glyph.CARBITLINK, 0xFFEC4899, getString(R.string.carbit_link));

    mirrorCol.addView(tileAndroidAuto, new LinearLayout.LayoutParams(-1, 0, 1.0f));

    LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(-1, 0, 1.0f);
    cpLp.topMargin = dp(6);
    cpLp.bottomMargin = dp(6);
    mirrorCol.addView(tileCarPlay, cpLp);

    mirrorCol.addView(tileCarbitLink, new LinearLayout.LayoutParams(-1, 0, 1.0f));

    col.addView(mirrorCol);
    updateGearIndicator();
    return col;
  }

  void setGear(String g) {
    currentGear = g;
    updateGearIndicator();
  }

  TextView createGearBadge(String text) {
    TextView v = text(14, TXT_PRIMARY, "sans-serif-black");
    v.setText(text);
    v.setGravity(Gravity.CENTER);
    return v;
  }

  void updateGearIndicator() {
    applyGearStyle(gearP, "P".equals(currentGear), ACCENT_AMBER);
    applyGearStyle(gearR, "R".equals(currentGear), ACCENT_RED);
    applyGearStyle(gearN, "N".equals(currentGear), ACCENT_BLUE);
    applyGearStyle(gearD, "D".equals(currentGear), ACCENT_GREEN);
  }

  void applyGearStyle(TextView tv, boolean active, int activeColor) {
    GradientDrawable gd = new GradientDrawable();
    gd.setCornerRadius(dp(10));
    if (active) {
      gd.setColor(activeColor);
      tv.setTextColor(0xFF000000);
      tv.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
    } else {
      gd.setColor(0x25FFFFFF);
      tv.setTextColor(0xFFCBD5E1);
      tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }
    tv.setBackground(gd);
  }

  View createVerticalMirrorCard(final int slot, int glyphKind, int accentColor, String defaultTitle) {
    LinearLayout c = createGlassCard(dp(14));
    c.setOrientation(LinearLayout.VERTICAL);
    c.setGravity(Gravity.CENTER);
    c.setPadding(dp(6), dp(8), dp(6), dp(8));

    ImageView iv = new ImageView(this);
    GradientDrawable ib = new GradientDrawable();
    ib.setShape(GradientDrawable.OVAL);
    ib.setColor(accentColor);
    iv.setBackground(ib);
    iv.setImageDrawable(new Glyph(glyphKind, Color.WHITE));
    iv.setPadding(dp(11), dp(11), dp(11), dp(11));
    c.addView(iv, new LinearLayout.LayoutParams(dp(48), dp(48)));

    TextView tv = text(11, TXT_PRIMARY, "sans-serif-medium");
    tv.setText(defaultTitle);
    tv.setSingleLine(true);
    tv.setEllipsize(TextUtils.TruncateAt.END);
    tv.setGravity(Gravity.CENTER);
    tv.setPadding(0, dp(6), 0, 0);
    c.addView(tv);

    if (slot == 0) { ivMirror0 = iv; tvMirror0 = tv; }
    else if (slot == 1) { ivMirror1 = iv; tvMirror1 = tv; }
    else { ivMirror2 = iv; tvMirror2 = tv; }

    c.setOnClickListener(v -> launchMirrorApp(slot));
    c.setOnLongClickListener(v -> {
      openAppPickerForSlot(TYPE_MIRROR, slot);
      return true;
    });
    press(c);
    return c;
  }

  View buildMusicPlayerCard() {
    LinearLayout card = createGlassCard(dp(16));
    card.setOrientation(LinearLayout.HORIZONTAL);
    card.setGravity(Gravity.CENTER_VERTICAL);
    card.setPadding(dp(14), dp(8), dp(14), dp(8));

    vinylDisc = new VinylDiscView(this);
    card.addView(vinylDisc, new LinearLayout.LayoutParams(dp(72), dp(72)));

    LinearLayout rightCol = new LinearLayout(this);
    rightCol.setOrientation(LinearLayout.VERTICAL);
    rightCol.setPadding(dp(14), 0, 0, 0);

    tvSongTitle = text(14, TXT_PRIMARY, "sans-serif-bold");
    tvSongTitle.setText(R.string.media_none);
    tvSongTitle.setSingleLine(true);
    tvSongTitle.setEllipsize(TextUtils.TruncateAt.END);
    rightCol.addView(tvSongTitle);

    tvSongArtist = text(12, ACCENT_BLUE, "sans-serif");
    tvSongArtist.setText("BAIC Infotainment · Bluetooth");
    tvSongArtist.setSingleLine(true);
    tvSongArtist.setEllipsize(TextUtils.TruncateAt.END);
    rightCol.addView(tvSongArtist);

    FrameLayout track = new FrameLayout(this);
    GradientDrawable tb = new GradientDrawable();
    tb.setColor(0x28FFFFFF);
    tb.setCornerRadius(dp(2));
    track.setBackground(tb);

    musicProgress = new View(this);
    GradientDrawable pb = new GradientDrawable();
    pb.setColor(ACCENT_CYAN);
    pb.setCornerRadius(dp(2));
    musicProgress.setBackground(pb);
    musicProgress.setPivotX(0);
    musicProgress.setScaleX(0.35f);
    track.addView(musicProgress, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, dp(3));
    tp.topMargin = dp(6);
    tp.bottomMargin = dp(6);
    rightCol.addView(track, tp);

    LinearLayout ctrls = new LinearLayout(this);
    ctrls.setOrientation(LinearLayout.HORIZONTAL);
    ctrls.setGravity(Gravity.CENTER_VERTICAL);

    btnPrev = new ImageView(this);
    btnPrev.setImageDrawable(new BtnGlyph(BtnGlyph.PREV));
    btnPrev.setPadding(dp(6), dp(6), dp(6), dp(6));
    btnPrev.setOnClickListener(v -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS));
    ctrls.addView(btnPrev, new LinearLayout.LayoutParams(dp(34), dp(34)));

    btnPlay = new ImageView(this);
    GradientDrawable pbg = new GradientDrawable();
    pbg.setShape(GradientDrawable.OVAL);
    pbg.setColor(ACCENT_CYAN);
    btnPlay.setBackground(pbg);
    btnPlay.setImageDrawable(new BtnGlyph(BtnGlyph.PLAY));
    btnPlay.setPadding(dp(8), dp(8), dp(8), dp(8));
    btnPlay.setOnClickListener(v -> togglePlayPause());
    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(38), dp(38));
    bp.leftMargin = dp(12);
    bp.rightMargin = dp(12);
    ctrls.addView(btnPlay, bp);

    btnNext = new ImageView(this);
    btnNext.setImageDrawable(new BtnGlyph(BtnGlyph.NEXT));
    btnNext.setPadding(dp(6), dp(6), dp(6), dp(6));
    btnNext.setOnClickListener(v -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT));
    ctrls.addView(btnNext, new LinearLayout.LayoutParams(dp(34), dp(34)));

    rightCol.addView(ctrls);
    card.addView(rightCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

    card.setOnClickListener(v -> openMusicApp());
    press(card);
    return card;
  }

  // --------------------------------------------------------------------------
  // 3. Floating Draggable Circular Mic Button
  // --------------------------------------------------------------------------

  void buildFloatingMicButton() {
    floatingMicBtn = new ImageView(this);
    GradientDrawable bg = new GradientDrawable();
    bg.setShape(GradientDrawable.OVAL);
    bg.setColor(ACCENT_CYAN);
    floatingMicBtn.setBackground(bg);
    floatingMicBtn.setImageDrawable(new Glyph(Glyph.MIC, Color.WHITE));
    floatingMicBtn.setPadding(dp(14), dp(14), dp(14), dp(14));
    floatingMicBtn.setElevation(dp(8));

    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(56), dp(56));
    floatingMicBtn.setLayoutParams(lp);

    floatingMicBtn.setOnTouchListener(new View.OnTouchListener() {
      float dX, dY;
      float startX, startY;
      long startTime;
      boolean isLongPressTriggered = false;
      final Runnable longPressRunnable = () -> {
        isLongPressTriggered = true;
        showVoiceSettingsDialog();
      };

      @Override
      public boolean onTouch(View view, MotionEvent event) {
        switch (event.getAction()) {
          case MotionEvent.ACTION_DOWN:
            dX = view.getX() - event.getRawX();
            dY = view.getY() - event.getRawY();
            startX = view.getX();
            startY = view.getY();
            startTime = System.currentTimeMillis();
            isLongPressTriggered = false;
            view.setAlpha(0.7f);
            ui.postDelayed(longPressRunnable, 600);
            return true;

          case MotionEvent.ACTION_MOVE:
            float distMoved = (float) Math.hypot(view.getX() - startX, view.getY() - startY);
            if (distMoved > dp(10)) {
              ui.removeCallbacks(longPressRunnable);
            }
            float newX = event.getRawX() + dX;
            float newY = event.getRawY() + dY;
            float maxX = root.getWidth() - view.getWidth();
            float maxY = root.getHeight() - view.getHeight();
            newX = Math.max(0, Math.min(newX, maxX));
            newY = Math.max(0, Math.min(newY, maxY));
            view.setX(newX);
            view.setY(newY);
            return true;

          case MotionEvent.ACTION_UP:
          case MotionEvent.ACTION_CANCEL:
            ui.removeCallbacks(longPressRunnable);
            view.setAlpha(1.0f);
            if (isLongPressTriggered) {
              return true;
            }
            float dist = (float) Math.hypot(view.getX() - startX, view.getY() - startY);
            if (dist < dp(10) && (System.currentTimeMillis() - startTime) < 500) {
              startVoiceAssistantListening();
            } else {
              prefs.edit().putFloat("mic_pos_x", view.getX()).putFloat("mic_pos_y", view.getY()).apply();
            }
            return true;
        }
        return false;
      }
    });

    root.addView(floatingMicBtn);

    // Initial position in lower right area above dock
    root.post(() -> {
      float defX = root.getWidth() - dp(100);
      float defY = root.getHeight() - dp(144);
      float posX = prefs.getFloat("mic_pos_x", defX);
      float posY = prefs.getFloat("mic_pos_y", defY);
      floatingMicBtn.setX(posX);
      floatingMicBtn.setY(posY);
    });
  }

  // --------------------------------------------------------------------------
  // 4. Bottom Dock Bar (Apps + Detailed AC Unit + Original Button)
  // --------------------------------------------------------------------------

  View buildBottomDockBar() {
    LinearLayout bar = createGlassCard(dp(18));
    bar.setOrientation(LinearLayout.HORIZONTAL);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(8), dp(4), dp(8), dp(4));

    dockContainer = new LinearLayout(this);
    dockContainer.setOrientation(LinearLayout.HORIZONTAL);
    dockContainer.setGravity(Gravity.CENTER_VERTICAL);

    int[] glyphs = {
        Glyph.CAR, Glyph.AC, Glyph.PHONE, Glyph.NAV, Glyph.DASHCAM,
        Glyph.MEDIA, Glyph.RADIO, Glyph.VIDEO, Glyph.GEAR, Glyph.APPS
    };
    int[] colors = {
        0xFF38BDF8, 0xFF06B6D4, 0xFF10B981, 0xFFF59E0B, 0xFFEF4444,
        0xFFA855F7, 0xFFF97316, 0xFFEC4899, 0xFF6366F1, 0xFF94A3B8
    };
    int[] stringIds = {
        R.string.dock_car, R.string.dock_ac, R.string.dock_phone, R.string.dock_nav, R.string.dock_dashcam,
        R.string.dock_media, R.string.dock_radio, R.string.dock_videos, R.string.dock_settings, R.string.dock_apps
    };

    for (int i = 0; i < 10; i++) {
      final int slot = i;
      View item = buildDockItem(slot, glyphs[i], colors[i], getString(stringIds[i]));
      dockContainer.addView(item, new LinearLayout.LayoutParams(dp(72), -1));
    }
    bar.addView(dockContainer, new LinearLayout.LayoutParams(-2, -1));

    // Flexible Spacer
    View spacer = new View(this);
    bar.addView(spacer, new LinearLayout.LayoutParams(0, -1, 1.0f));

    // Detailed AC Control Unit embedded in bottom bar
    acControlUnit = buildAcControlUnit();
    bar.addView(acControlUnit, new LinearLayout.LayoutParams(-2, dp(52)));

    // Original Button (Prominent Red)
    btnOriginal = new FrameLayout(this);
    GradientDrawable obg = new GradientDrawable();
    obg.setColor(ACCENT_RED);
    obg.setCornerRadius(dp(14));
    btnOriginal.setBackground(obg);
    btnOriginal.setPadding(dp(16), dp(8), dp(16), dp(8));

    TextView origTxt = text(13, Color.WHITE, "sans-serif-black");
    origTxt.setText(R.string.original_launcher);
    origTxt.setGravity(Gravity.CENTER);
    ((ViewGroup) btnOriginal).addView(origTxt, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

    LinearLayout.LayoutParams oblp = new LinearLayout.LayoutParams(-2, dp(52));
    oblp.leftMargin = dp(10);
    bar.addView(btnOriginal, oblp);

    btnOriginal.setOnClickListener(v -> launchOriginalLauncher());
    press(btnOriginal);

    return bar;
  }

  View buildDockItem(final int slot, int glyphKind, int accentColor, String label) {
    LinearLayout item = new LinearLayout(this);
    item.setOrientation(LinearLayout.VERTICAL);
    item.setGravity(Gravity.CENTER);

    ImageView iv = new ImageView(this);
    GradientDrawable bg = new GradientDrawable();
    bg.setShape(GradientDrawable.OVAL);
    bg.setColor(accentColor);
    iv.setBackground(bg);
    iv.setImageDrawable(new Glyph(glyphKind, Color.WHITE));
    iv.setPadding(dp(8), dp(8), dp(8), dp(8));
    item.addView(iv, new LinearLayout.LayoutParams(dp(36), dp(36)));

    TextView tv = text(10, TXT_PRIMARY, "sans-serif");
    tv.setText(label);
    tv.setSingleLine(true);
    tv.setEllipsize(TextUtils.TruncateAt.END);
    tv.setGravity(Gravity.CENTER);
    tv.setPadding(0, dp(3), 0, 0);
    item.addView(tv);

    item.setOnClickListener(v -> {
      if (slot == 0) {
        showCarControlModal();
      } else if (slot == 9) {
        openFullAppDrawer();
      } else {
        launchDockSlot(slot);
      }
    });

    if (slot == 0) {
      item.setOnLongClickListener(v -> {
        launchDockSlot(0);
        return true;
      });
    } else if (slot != 9) {
      item.setOnLongClickListener(v -> {
        openAppPickerForSlot(TYPE_DOCK, slot);
        return true;
      });
    }

    press(item);
    return item;
  }

  LinearLayout buildAcControlUnit() {
    LinearLayout unit = glassCapsule(dp(16));
    unit.setPadding(dp(10), dp(4), dp(10), dp(4));
    GradientDrawable ubg = (GradientDrawable) unit.getBackground();
    ubg.setColor(0x3506B6D4);
    ubg.setStroke(dp(1), 0x6006B6D4);

    // 1. Power button
    ivAcPower = new ImageView(this);
    GradientDrawable pbg = new GradientDrawable();
    pbg.setShape(GradientDrawable.OVAL);
    pbg.setColor(acPower ? ACCENT_CYAN : 0xFF475569);
    ivAcPower.setBackground(pbg);
    ivAcPower.setImageDrawable(new Glyph(Glyph.POWER, Color.WHITE));
    ivAcPower.setPadding(dp(7), dp(7), dp(7), dp(7));
    ivAcPower.setOnClickListener(v -> toggleAcPower());
    press(ivAcPower);
    unit.addView(ivAcPower, new LinearLayout.LayoutParams(dp(36), dp(36)));

    unit.addView(createAcSeparator());

    // 2. Temperature: [-] [22.0°] [+]
    TextView btnTempDown = createMiniButton("-", v -> adjustAcTemp(-0.5f));
    unit.addView(btnTempDown);

    tvAcTemp = text(14, TXT_PRIMARY, "sans-serif-black");
    tvAcTemp.setText(String.format(Locale.US, "%.1f°", acTemp));
    tvAcTemp.setGravity(Gravity.CENTER);
    unit.addView(tvAcTemp, new LinearLayout.LayoutParams(dp(54), -2));

    TextView btnTempUp = createMiniButton("+", v -> adjustAcTemp(0.5f));
    unit.addView(btnTempUp);

    unit.addView(createAcSeparator());

    // 3. Fan Speed: [FanIcon] [-] [3] [+]
    ImageView ivFan = new ImageView(this);
    ivFan.setImageDrawable(new Glyph(Glyph.FAN, ACCENT_BLUE));
    unit.addView(ivFan, new LinearLayout.LayoutParams(dp(22), dp(22)));

    TextView btnFanDown = createMiniButton("-", v -> adjustAcFan(-1));
    LinearLayout.LayoutParams fdlp = new LinearLayout.LayoutParams(dp(28), dp(28));
    fdlp.leftMargin = dp(6);
    unit.addView(btnFanDown, fdlp);

    tvAcFan = text(14, TXT_PRIMARY, "sans-serif-black");
    tvAcFan.setText(String.valueOf(acFan));
    tvAcFan.setGravity(Gravity.CENTER);
    unit.addView(tvAcFan, new LinearLayout.LayoutParams(dp(36), -2));

    TextView btnFanUp = createMiniButton("+", v -> adjustAcFan(1));
    unit.addView(btnFanUp);

    // Long press on AC unit opens full factory AC app
    unit.setOnLongClickListener(v -> {
      openCarComponent("com.pateo.bjev.airconditioner",
          "com.pateo.bjev.airconditioner.activity.AirconditionActivity",
          getString(R.string.car_ac));
      return true;
    });

    return unit;
  }

  TextView createMiniButton(String label, View.OnClickListener action) {
    TextView btn = text(15, TXT_PRIMARY, "sans-serif-bold");
    btn.setText(label);
    btn.setGravity(Gravity.CENTER);
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0x35FFFFFF);
    bg.setCornerRadius(dp(8));
    btn.setBackground(bg);
    btn.setLayoutParams(new LinearLayout.LayoutParams(dp(28), dp(28)));
    btn.setOnClickListener(action);
    press(btn);
    return btn;
  }

  View createAcSeparator() {
    View sep = new View(this);
    sep.setBackgroundColor(0x35FFFFFF);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(1), dp(24));
    lp.leftMargin = dp(8);
    lp.rightMargin = dp(8);
    sep.setLayoutParams(lp);
    return sep;
  }

  void updateAcUi() {
    if (ivAcPower != null) {
      GradientDrawable bg = (GradientDrawable) ivAcPower.getBackground();
      bg.setColor(acPower ? ACCENT_CYAN : 0xFF475569);
      ivAcPower.setImageDrawable(new Glyph(Glyph.POWER, acPower ? Color.WHITE : 0xFF94A3B8));
    }
    if (tvAcTemp != null) {
      tvAcTemp.setText(String.format(Locale.US, "%.1f°", acTemp));
      tvAcTemp.setAlpha(acPower ? 1.0f : 0.45f);
    }
    if (tvAcFan != null) {
      tvAcFan.setText(String.valueOf(acFan));
      tvAcFan.setAlpha(acPower ? 1.0f : 0.45f);
    }
  }

  void toggleAcPower() {
    acPower = !acPower;
    sendAcPower(acPower);
    updateAcUi();
  }

  void adjustAcTemp(float delta) {
    if (!acPower) {
      acPower = true;
      sendAcPower(true);
    }
    acTemp = Math.max(16.0f, Math.min(30.0f, acTemp + delta));
    sendAcTemp(acTemp, delta > 0);
    updateAcUi();
  }

  void adjustAcFan(int delta) {
    if (!acPower) {
      acPower = true;
      sendAcPower(true);
    }
    acFan = Math.max(1, Math.min(7, acFan + delta));
    sendAcFan(acFan, delta > 0);
    updateAcUi();
  }

  void sendAcPower(boolean on) {
    prefs.edit().putBoolean("ac_power", on).apply();
    if (on) {
      CarHardwareController.acOn();
    } else {
      CarHardwareController.acPower();
    }
  }

  void sendAcTemp(float temp, boolean isUp) {
    prefs.edit().putFloat("ac_temp", temp).apply();
    if (isUp) {
      CarHardwareController.acTempUp();
    } else {
      CarHardwareController.acTempDown();
    }
  }

  void sendAcFan(int fan, boolean isUp) {
    prefs.edit().putInt("ac_fan", fan).apply();
    if (isUp) {
      CarHardwareController.acFanUp();
    } else {
      CarHardwareController.acFanDown();
    }
  }

  // --------------------------------------------------------------------------
  // Launchers and Intent Helpers
  // --------------------------------------------------------------------------

  static final int TYPE_MIRROR = 1;
  static final int TYPE_DOCK = 2;

  void launchMirrorApp(int slot) {
    String savedPkg = prefs.getString("custom_mirror_pkg_" + slot, null);
    String savedCls = prefs.getString("custom_mirror_cls_" + slot, null);
    if (savedPkg != null) {
      if (openCarComponent(savedPkg, savedCls, null)) return;
    }

    String[][] candidates = slot == 0 ? MIRROR_CANDIDATES_AUTO : slot == 1 ? MIRROR_CANDIDATES_CARPLAY : MIRROR_CANDIDATES_CARBIT;
    for (String[] c : candidates) {
      if (openCarComponent(c[0], c[1], null)) return;
    }

    String name = slot == 0 ? "Android Auto" : slot == 1 ? "Apple CarPlay" : "CarbitLink";
    Toast.makeText(this, getString(R.string.car_app_not_found, name), Toast.LENGTH_SHORT).show();
  }

  void launchDockSlot(int slot) {
    String savedPkg = prefs.getString("custom_dock_pkg_" + slot, null);
    String savedCls = prefs.getString("custom_dock_cls_" + slot, null);
    if (savedPkg != null) {
      if (openCarComponent(savedPkg, savedCls, null)) return;
    }

    if (slot < DOCK_DEFAULTS.length) {
      String[] def = DOCK_DEFAULTS[slot];
      if (openCarComponent(def[0], def[1], null)) return;
    }

    switch (slot) {
      case 2: // Phone
        start(new Intent(Intent.ACTION_DIAL));
        break;
      case 3: // Nav
        start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS));
        break;
      case 5: // Media
        openMusicApp();
        break;
      case 8: // Settings
        start(new Intent(android.provider.Settings.ACTION_SETTINGS));
        break;
      default:
        Toast.makeText(this, getString(R.string.car_app_not_found, "App"), Toast.LENGTH_SHORT).show();
    }
  }

  // --------------------------------------------------------------------------
  // Arabic Voice Assistant Engine (SpeechRecognizer + Custom Arabic NLP Parser)
  // --------------------------------------------------------------------------

  void buildVoiceOverlay() {
    voiceOverlay = new FrameLayout(this);
    voiceOverlay.setBackgroundColor(0x99000000); // 60% dimming backdrop
    voiceOverlay.setVisibility(View.GONE);
    voiceOverlay.setOnClickListener(v -> hideVoiceOverlay());

    // Center dialog card (Luxury obsidian glass with cyan stroke)
    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    card.setPadding(dp(28), dp(20), dp(28), dp(22));
    card.setClickable(true);

    GradientDrawable cbg = new GradientDrawable();
    cbg.setColor(0xF00A101D);
    cbg.setCornerRadius(dp(24));
    cbg.setStroke(dp(2), 0x7006B6D4);
    card.setBackground(cbg);

    // Header with Close 'X' button
    LinearLayout header = new LinearLayout(this);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);

    TextView title = text(17, ACCENT_BLUE, "sans-serif-black");
    title.setText(R.string.voice_assistant);
    header.addView(title, new LinearLayout.LayoutParams(0, -2, 1.0f));

    ImageView closeBtn = new ImageView(this);
    closeBtn.setImageDrawable(new Glyph(Glyph.CLOSE, TXT_MUTED));
    closeBtn.setPadding(dp(6), dp(6), dp(6), dp(6));
    closeBtn.setOnClickListener(v -> hideVoiceOverlay());
    header.addView(closeBtn, new LinearLayout.LayoutParams(dp(32), dp(32)));

    card.addView(header, new LinearLayout.LayoutParams(-1, -2));

    // Glowing animated mic icon in center
    ivVoiceIcon = new ImageView(this);
    GradientDrawable micBg = new GradientDrawable();
    micBg.setShape(GradientDrawable.OVAL);
    micBg.setColor(ACCENT_CYAN);
    ivVoiceIcon.setBackground(micBg);
    ivVoiceIcon.setImageDrawable(new Glyph(Glyph.MIC, Color.WHITE));
    ivVoiceIcon.setPadding(dp(16), dp(16), dp(16), dp(16));
    LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(64), dp(64));
    ivLp.topMargin = dp(16);
    ivLp.bottomMargin = dp(12);
    card.addView(ivVoiceIcon, ivLp);

    // Status: "تحدث الآن..."
    tvVoiceStatus = text(18, ACCENT_CYAN, "sans-serif-bold");
    tvVoiceStatus.setText(R.string.voice_listening);
    tvVoiceStatus.setGravity(Gravity.CENTER);
    card.addView(tvVoiceStatus, new LinearLayout.LayoutParams(-1, -2));

    // Live Recognized Text: "..."
    tvVoiceCapturedText = text(22, TXT_PRIMARY, "sans-serif-black");
    tvVoiceCapturedText.setText("...");
    tvVoiceCapturedText.setGravity(Gravity.CENTER);
    LinearLayout.LayoutParams capLp = new LinearLayout.LayoutParams(-1, -2);
    capLp.topMargin = dp(10);
    capLp.bottomMargin = dp(6);
    card.addView(tvVoiceCapturedText, capLp);

    // Action Feedback: e.g. "تم تشغيل المكيف"
    tvVoiceActionFeedback = text(16, ACCENT_AMBER, "sans-serif-bold");
    tvVoiceActionFeedback.setText("");
    tvVoiceActionFeedback.setGravity(Gravity.CENTER);
    card.addView(tvVoiceActionFeedback, new LinearLayout.LayoutParams(-1, -2));

    // Quick Command Hints at bottom
    TextView hints = text(13, TXT_MUTED, "sans-serif");
    hints.setText("الأوامر: شغّل/اطفي المكيف · ارفع/نزل الحرارة · علي/وطي الصوت · وديني على... · افتح الخرائط/الموسيقى");
    hints.setGravity(Gravity.CENTER);
    hints.setAlpha(0.7f);
    LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(-1, -2);
    hLp.topMargin = dp(14);
    card.addView(hints, hLp);

    FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(dp(640), -2);
    cardLp.gravity = Gravity.CENTER;
    voiceOverlay.addView(card, cardLp);

    root.addView(voiceOverlay, new FrameLayout.LayoutParams(-1, -1));
  }

  void showVoiceOverlay() {
    if (voiceOverlay != null) {
      voiceOverlay.setVisibility(View.VISIBLE);
      tvVoiceStatus.setText(R.string.voice_listening);
      tvVoiceCapturedText.setText("...");
      tvVoiceActionFeedback.setText("");
      if (ivVoiceIcon != null) {
        ivVoiceIcon.setScaleX(1.0f);
        ivVoiceIcon.setScaleY(1.0f);
        GradientDrawable bg = (GradientDrawable) ivVoiceIcon.getBackground();
        if (bg != null) bg.setColor(ACCENT_CYAN);
      }
    }
  }

  void hideVoiceOverlay() {
    stopVoiceAssistantListening();
    if (voiceOverlay != null) {
      voiceOverlay.setVisibility(View.GONE);
    }
  }

  void startMicPulseAnimation() {
    if (micPulseAnim != null) micPulseAnim.cancel();
    if (floatingMicBtn != null) {
      GradientDrawable bg = (GradientDrawable) floatingMicBtn.getBackground();
      if (bg != null) bg.setColor(0xFFEF4444); // Red indicator while listening
    }
    micPulseAnim = ValueAnimator.ofFloat(1.0f, 1.18f, 1.0f);
    micPulseAnim.setDuration(900);
    micPulseAnim.setRepeatCount(ValueAnimator.INFINITE);
    micPulseAnim.addUpdateListener(anim -> {
      if (floatingMicBtn != null) {
        float scale = (float) anim.getAnimatedValue();
        floatingMicBtn.setScaleX(scale);
        floatingMicBtn.setScaleY(scale);
      }
    });
    micPulseAnim.start();
  }

  void stopMicPulseAnimation() {
    if (micPulseAnim != null) {
      micPulseAnim.cancel();
      micPulseAnim = null;
    }
    if (floatingMicBtn != null) {
      floatingMicBtn.setScaleX(1.0f);
      floatingMicBtn.setScaleY(1.0f);
      GradientDrawable bg = (GradientDrawable) floatingMicBtn.getBackground();
      if (bg != null) bg.setColor(ACCENT_CYAN); // Reset to cyan
    }
  }

  void initVoiceCommandEngine() {
    voiceEngine = new VoiceCommandEngine(this);
    voiceEngine.setListener(new VoiceCommandEngine.VoiceEngineListener() {
      @Override
      public void onRecordingStarted() {
        showVoiceOverlay();
        tvVoiceStatus.setText("تحدث الآن...");
        tvVoiceCapturedText.setText("...");
        tvVoiceActionFeedback.setText("");
        startMicPulseAnimation();
      }

      @Override
      public void onRmsChanged(float normalizedLevel) {
        if (ivVoiceIcon != null) {
          float scale = 1.0f + normalizedLevel * 0.35f;
          ivVoiceIcon.setScaleX(scale);
          ivVoiceIcon.setScaleY(scale);
        }
      }

      @Override
      public void onRecordingFinished() {
        stopMicPulseAnimation();
        if (ivVoiceIcon != null) {
          ivVoiceIcon.setScaleX(1.0f);
          ivVoiceIcon.setScaleY(1.0f);
        }
      }

      @Override
      public void onTranscribing() {
        tvVoiceStatus.setText("جارٍ التنفيذ...");
        if (ivVoiceIcon != null) {
          GradientDrawable bg = (GradientDrawable) ivVoiceIcon.getBackground();
          if (bg != null) bg.setColor(ACCENT_BLUE);
        }
      }

      @Override
      public void onTranscriptionSuccess(String recognizedText) {
        handleVoiceCommand(recognizedText);
      }

      @Override
      public void onError(String errorMessage) {
        stopMicPulseAnimation();
        if (ivVoiceIcon != null) {
          ivVoiceIcon.setScaleX(1.0f);
          ivVoiceIcon.setScaleY(1.0f);
          GradientDrawable bg = (GradientDrawable) ivVoiceIcon.getBackground();
          if (bg != null) bg.setColor(ACCENT_RED);
        }
        tvVoiceStatus.setText(errorMessage);
        ui.postDelayed(Home.this::hideVoiceOverlay, 2500);
      }
    });
  }

  void startVoiceAssistantListening() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO_PERMISSION);
        return;
      }
    }

    if (!VoiceCommandEngine.hasApiKey(this)) {
      Toast.makeText(this, "يرجى إدخال مفتاح API أولاً لتشغيل الأوامر الصوتية", Toast.LENGTH_LONG).show();
      showVoiceSettingsDialog();
      return;
    }

    if (voiceEngine != null) {
      if (voiceEngine.isRecording()) {
        voiceEngine.stopRecording();
      } else {
        voiceEngine.startListening();
      }
    }
  }

  void stopVoiceAssistantListening() {
    stopMicPulseAnimation();
    if (voiceEngine != null && voiceEngine.isRecording()) {
      voiceEngine.stopRecording();
    }
  }

  void showVoiceSettingsDialog() {
    AlertDialog.Builder b = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK);
    b.setTitle("إعدادات محرك الصوت العربي");

    LinearLayout layout = new LinearLayout(this);
    layout.setOrientation(LinearLayout.VERTICAL);
    layout.setPadding(dp(24), dp(16), dp(24), dp(16));

    TextView lblProv = text(14, TXT_MUTED, "sans-serif-bold");
    lblProv.setText("مزود خدمة التعرف الصوتي:");
    layout.addView(lblProv);

    final RadioGroup rg = new RadioGroup(this);
    rg.setOrientation(RadioGroup.VERTICAL);
    rg.setPadding(0, dp(6), 0, dp(12));

    final RadioButton rbGemini = new RadioButton(this);
    rbGemini.setText("Gemini 2.5 Flash (افتراضي - سريع ومجاني)");
    rbGemini.setTextColor(TXT_PRIMARY);
    rg.addView(rbGemini);

    final RadioButton rbGroq = new RadioButton(this);
    rbGroq.setText("Groq Whisper (whisper-large-v3-turbo)");
    rbGroq.setTextColor(TXT_PRIMARY);
    rg.addView(rbGroq);

    String currentProv = VoiceCommandEngine.getProvider(this);
    if (VoiceCommandEngine.PROVIDER_GROQ.equals(currentProv)) {
      rbGroq.setChecked(true);
    } else {
      rbGemini.setChecked(true);
    }
    layout.addView(rg);

    TextView lblKey = text(14, TXT_MUTED, "sans-serif-bold");
    lblKey.setText("مفتاح API الخاص بالمزود المحدد:");
    layout.addView(lblKey);

    final String defaultGemini = BuildConfig.DEFAULT_GEMINI_API_KEY != null ? BuildConfig.DEFAULT_GEMINI_API_KEY.trim() : "";
    String currentGemini = VoiceCommandEngine.getPrefs(this).getString(VoiceCommandEngine.PREF_KEY_GEMINI, "");
    String currentGroq = VoiceCommandEngine.getPrefs(this).getString(VoiceCommandEngine.PREF_KEY_GROQ, "");

    final EditText etKey = new EditText(this);
    etKey.setSingleLine(true);
    etKey.setTextColor(TXT_PRIMARY);
    etKey.setHintTextColor(0x77FFFFFF);

    if (rbGroq.isChecked()) {
      etKey.setText(currentGroq);
      etKey.setHint("gsk_...");
    } else {
      if (!currentGemini.isEmpty()) {
        etKey.setText(currentGemini);
      } else if (!defaultGemini.isEmpty()) {
        etKey.setHint("مفتاح النظام الافتراضي مفعّل تلقائياً");
      } else {
        etKey.setHint("AIzaSy...");
      }
    }
    layout.addView(etKey);

    rg.setOnCheckedChangeListener((group, checkedId) -> {
      if (checkedId == rbGroq.getId()) {
        etKey.setHint("gsk_...");
        etKey.setText(VoiceCommandEngine.getPrefs(Home.this).getString(VoiceCommandEngine.PREF_KEY_GROQ, ""));
      } else {
        String saved = VoiceCommandEngine.getPrefs(Home.this).getString(VoiceCommandEngine.PREF_KEY_GEMINI, "");
        if (!saved.isEmpty()) {
          etKey.setText(saved);
        } else if (!defaultGemini.isEmpty()) {
          etKey.setText("");
          etKey.setHint("مفتاح النظام الافتراضي مفعّل تلقائياً");
        } else {
          etKey.setText("");
          etKey.setHint("AIzaSy...");
        }
      }
    });

    TextView tvHelp = text(12, ACCENT_BLUE, "sans-serif");
    tvHelp.setText(!defaultGemini.isEmpty()
        ? "• مفتاح Gemini الافتراضي مفعّل تلقائياً من النظام\n• يمكنك إدخال مفتاح مخصص من aistudio.google.com أو Groq من console.groq.com"
        : "• مفتاح Gemini مجاني بالكامل من: aistudio.google.com\n• مفتاح Groq مجاني من: console.groq.com");
    tvHelp.setPadding(0, dp(10), 0, dp(4));
    layout.addView(tvHelp);

    b.setView(layout);

    b.setPositiveButton(R.string.save, (dialog, which) -> {
      String selProv = rbGroq.isChecked() ? VoiceCommandEngine.PROVIDER_GROQ : VoiceCommandEngine.PROVIDER_GEMINI;
      String inputKey = etKey.getText().toString().trim();
      String geminiKey = VoiceCommandEngine.PROVIDER_GEMINI.equals(selProv) ? inputKey : VoiceCommandEngine.getPrefs(Home.this).getString(VoiceCommandEngine.PREF_KEY_GEMINI, "");
      String groqKey = VoiceCommandEngine.PROVIDER_GROQ.equals(selProv) ? inputKey : VoiceCommandEngine.getPrefs(Home.this).getString(VoiceCommandEngine.PREF_KEY_GROQ, "");
      VoiceCommandEngine.saveSettings(Home.this, selProv, geminiKey, groqKey);
      Toast.makeText(Home.this, "تم حفظ إعدادات الصوت بنجاح", Toast.LENGTH_SHORT).show();
    });

    b.setNegativeButton(R.string.cancel, null);
    b.show();
  }

  void updateVoiceOverlayStatus(String status, String captured) {
    if (tvVoiceStatus != null && status != null) {
      tvVoiceStatus.setText(status);
    }
    if (tvVoiceCapturedText != null && captured != null) {
      tvVoiceCapturedText.setText(captured);
    }
  }

  void updateVoiceOverlayLiveText(String text) {
    if (tvVoiceCapturedText != null && text != null) {
      tvVoiceCapturedText.setText(text);
    }
  }

  void updateVoiceActionFeedback(String feedback) {
    if (tvVoiceActionFeedback != null) {
      tvVoiceActionFeedback.setText(feedback);
    }
    if (ivVoiceIcon != null) {
      GradientDrawable bg = (GradientDrawable) ivVoiceIcon.getBackground();
      if (bg != null) bg.setColor(ACCENT_GREEN);
    }
  }

  static String normalizeArabic(String text) {
    if (text == null) return "";
    String s = text.trim().toLowerCase(Locale.ROOT);
    s = s.replaceAll("[\\u064B-\\u065F\\u0670]", ""); // remove tashkeel
    s = s.replaceAll("[\\u0622\\u0623\\u0625\\u0671]", "\u0627"); // normalize alef
    s = s.replaceAll("\u0626", "\u064A"); // yaa
    s = s.replaceAll("\u0624", "\u0648"); // waw
    s = s.replaceAll("\u0629", "\u0647"); // teh marbuta -> heh
    s = s.replaceAll("\u0649", "\u064A"); // alef maksura -> yaa
    return s.trim();
  }

  void handleVoiceCommand(String rawText) {
    if (rawText == null || rawText.trim().isEmpty()) {
      updateVoiceOverlayStatus(getString(R.string.voice_no_match), null);
      ui.postDelayed(this::hideVoiceOverlay, 1600);
      return;
    }

    String norm = normalizeArabic(rawText);
    updateVoiceOverlayLiveText(rawText);

    // 1. Navigation & Search ("وديني على...", "خذني على...", "الطريق الى...", "ابحث عن...", "انتقل الى...", "وجهني الى...", "روح على...")
    String[] navPrefixes = {"وديني على", "وديني الى", "وديني ل", "خذني على", "خذني الى", "خذني ل",
        "الطريق الى", "الطريق على", "ابحث عن", "انتقل الى", "وجهني الى", "روح على"};
    for (String pfx : navPrefixes) {
      String normPfx = normalizeArabic(pfx);
      if (norm.startsWith(normPfx)) {
        String dest = rawText.substring(Math.min(rawText.length(), pfx.length())).trim();
        if (!dest.isEmpty()) {
          openNavigation(dest);
          updateVoiceActionFeedback("جاري الملاحة إلى: " + dest);
          ui.postDelayed(this::hideVoiceOverlay, 2000);
          return;
        }
      }
    }

    // 2. Car Hardware Controls (Beijing U5 Plus CANBUS)
    // 2.1 Sunroof (السقف)
    if (norm.contains("افتح السقف") || norm.contains("فتح السقف") || norm.contains("حل السقف")
        || norm.contains("افتح فتحه السقف") || norm.contains("فتح فتحه السقف")
        || norm.contains("افتح التنده") || norm.contains("فتح التنده")) {
      CarHardwareController.openSunroof();
      updateVoiceActionFeedback("جاري فتح فتحة السقف ☀️");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("سكر السقف") || norm.contains("اغلق السقف") || norm.contains("قفل السقف")
        || norm.contains("سكر فتحه السقف") || norm.contains("اغلق فتحه السقف")
        || norm.contains("سكر التنده") || norm.contains("قفل التنده")) {
      CarHardwareController.closeSunroof();
      updateVoiceActionFeedback("جاري إغلاق فتحة السقف");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }

    // 2.2 All Windows (جميع الشبابيك بتتابع 300ms)
    if (norm.contains("افتح الشبابيك") || norm.contains("نزل الشبابيك") || norm.contains("افتح كل الشبابيك")
        || norm.contains("نزل كل الشبابيك") || norm.contains("افتح النوافذ") || norm.contains("نزل النوافذ")
        || norm.contains("فتح الشبابيك") || norm.contains("افتح الشباك كلها")) {
      CarHardwareController.openAllWindows();
      updateVoiceActionFeedback("جاري فتح جميع الشبابيك 🪟");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("سكر الشبابيك") || norm.contains("اغلق الشبابيك") || norm.contains("ارفع الشبابيك")
        || norm.contains("سكر كل الشبابيك") || norm.contains("ارفع كل الشبابيك") || norm.contains("قفل الشبابيك")
        || norm.contains("اغلق النوافذ") || norm.contains("ارفع النوافذ") || norm.contains("سكر الشباك كلها")) {
      CarHardwareController.closeAllWindows();
      updateVoiceActionFeedback("جاري إغلاق جميع الشبابيك");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }

    // 2.3 Individual Windows (النوافذ الفردية)
    // Driver Window
    if (norm.contains("شباك السائق") || norm.contains("شباك السواق") || norm.contains("شباكي") || norm.contains("نافذه السائق")) {
      if (norm.contains("افتح") || norm.contains("نزل") || norm.contains("وطي") || norm.contains("فتح")) {
        CarHardwareController.openDriverWindow();
        updateVoiceActionFeedback("جاري فتح شباك السائق");
      } else {
        CarHardwareController.closeDriverWindow();
        updateVoiceActionFeedback("جاري إغلاق شباك السائق");
      }
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Passenger Window
    if (norm.contains("شباك الراكب") || norm.contains("شباك اللي جنبي") || norm.contains("نافذه الراكب")) {
      if (norm.contains("افتح") || norm.contains("نزل") || norm.contains("وطي") || norm.contains("فتح")) {
        CarHardwareController.openPassengerWindow();
        updateVoiceActionFeedback("جاري فتح شباك الراكب");
      } else {
        CarHardwareController.closePassengerWindow();
        updateVoiceActionFeedback("جاري إغلاق شباك الراكب");
      }
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Rear Left Window
    if (norm.contains("خلفي يسار") || norm.contains("ورا يسار") || norm.contains("يسار ورا")) {
      if (norm.contains("افتح") || norm.contains("نزل") || norm.contains("وطي") || norm.contains("شباك")) {
        CarHardwareController.openRearLeftWindow();
        updateVoiceActionFeedback("جاري فتح الشباك الخلفي يسار");
      } else {
        CarHardwareController.closeRearLeftWindow();
        updateVoiceActionFeedback("جاري إغلاق الشباك الخلفي يسار");
      }
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Rear Right Window
    if (norm.contains("خلفي يمين") || norm.contains("ورا يمين") || norm.contains("يمين ورا")) {
      if (norm.contains("افتح") || norm.contains("نزل") || norm.contains("وطي") || norm.contains("شباك")) {
        CarHardwareController.openRearRightWindow();
        updateVoiceActionFeedback("جاري فتح الشباك الخلفي يمين");
      } else {
        CarHardwareController.closeRearRightWindow();
        updateVoiceActionFeedback("جاري إغلاق الشباك الخلفي يمين");
      }
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }

    // 2.4 Doors & Central Lock (الأبواب والسنتر لوك)
    if (norm.contains("قفل الابواب") || norm.contains("اقفل الابواب") || norm.contains("سكر الابواب")
        || norm.contains("اغلق الابواب") || norm.contains("سنتر لوك") || norm.contains("قفل السياره") || norm.contains("سكر السياره")) {
      CarHardwareController.lockDoors();
      updateVoiceActionFeedback("تم قفل أبواب السيارة 🔒");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("افتح الابواب") || norm.contains("فك الابواب") || norm.contains("فتح الابواب")
        || norm.contains("فك القفل") || norm.contains("افتح القفل") || norm.contains("فك سنتر لوك") || norm.contains("افتح سنتر لوك")) {
      CarHardwareController.unlockDoors();
      updateVoiceActionFeedback("تم فتح أبواب السيارة 🔓");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }

    // 2.5 Wipers (مسّاحات الزجاج)
    if (norm.contains("شغل المساحات") || norm.contains("المساحات") || norm.contains("مساحات المطر") || norm.contains("شغل مساحات")) {
      CarHardwareController.startWipers();
      updateVoiceActionFeedback("تم تشغيل مسّاحات الزجاج 🌧️");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("طفي المساحات") || norm.contains("اطفي المساحات") || norm.contains("وقف المساحات") || norm.contains("ايقاف المساحات")) {
      CarHardwareController.stopWipers();
      updateVoiceActionFeedback("تم إيقاف مسّاحات الزجاج");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }

    // 2.6 Car Control Panel trigger
    if (norm.contains("لوحه السياره") || norm.contains("تحكم السياره") || norm.contains("اوامر السياره") || norm.contains("لوحه التحكم")) {
      showCarControlModal();
      updateVoiceActionFeedback("جاري فتح لوحة التحكم بالسيارة 🚗");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }

    // 3. Air Conditioner & Climate (المكيف والتبريد)
    // Max Cold
    if (norm.contains("اقصى تبريد") || norm.contains("اعلى تبريد") || norm.contains("ماكس كولد") || norm.contains("max cold") || norm.contains("تبريد قوي")) {
      CarHardwareController.acMaxCold();
      CarHardwareController.acMaxFan();
      acPower = true;
      acTemp = 16.0f;
      acFan = 7;
      updateAcUi();
      updateVoiceActionFeedback("تم تفعيل أقصى تبريد (MAX COLD) ❄");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Max Fan
    if (norm.contains("اقصى مروحه") || norm.contains("اعلى مروحه") || norm.contains("سرع المروحه للاخر") || norm.contains("مروحه كامله")) {
      CarHardwareController.acMaxFan();
      acPower = true;
      acFan = 7;
      updateAcUi();
      updateVoiceActionFeedback("تم رفع المروحة للأقصى 💨");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Defrost On
    if (norm.contains("شغل ازاله الضباب") || norm.contains("ازاله الضباب") || norm.contains("ديفروست") || norm.contains("شغل الديفروست")) {
      CarHardwareController.acDefrostOn();
      updateVoiceActionFeedback("تم تشغيل إزالة الضباب ♨");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Defrost Off
    if (norm.contains("طفي ازاله الضباب") || norm.contains("ايقاف ازاله الضباب") || norm.contains("وقف الديفروست")) {
      CarHardwareController.acDefrostOff();
      updateVoiceActionFeedback("تم إيقاف إزالة الضباب");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Recirculation On (هواء داخلي)
    if (norm.contains("تدوير الهواء") || norm.contains("هواء داخلي") || norm.contains("قفل الهواء الخارجي")) {
      CarHardwareController.acRecirculationOn();
      updateVoiceActionFeedback("تم تفعيل تدوير الهواء الداخلي 🔄");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Recirculation Off (هواء خارجي)
    if (norm.contains("هواء خارجي") || norm.contains("فتح الهواء الخارجي")) {
      CarHardwareController.acRecirculationOff();
      updateVoiceActionFeedback("تم فتح تدفق الهواء الخارجي");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Turn On AC
    if (norm.contains("شغل المكيف") || norm.contains("افتح المكيف") || norm.contains("تشغيل المكيف")
        || norm.contains("شغل التكييف") || norm.contains("شغل ac") || norm.contains("شغل مكيف")) {
      if (!acPower) toggleAcPower();
      else CarHardwareController.acOn();
      updateVoiceActionFeedback("تم تشغيل المكيف");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Turn Off AC
    if (norm.contains("طفي المكيف") || norm.contains("اطفي المكيف") || norm.contains("اوقف المكيف")
        || norm.contains("وقف المكيف") || norm.contains("سكر المكيف") || norm.contains("اغلق المكيف")
        || norm.contains("طفي التكييف") || norm.contains("طفي ac") || norm.contains("طفي مكيف")) {
      if (acPower) toggleAcPower();
      else CarHardwareController.acPower();
      updateVoiceActionFeedback("تم إيقاف المكيف");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Raise Temp
    if (norm.contains("ارفع الحراره") || norm.contains("علي الحراره") || norm.contains("زيد الحراره")
        || norm.contains("دفي") || norm.contains("حراره اكثر") || norm.contains("ارفع التكييف")) {
      adjustAcTemp(1.0f);
      updateVoiceActionFeedback(String.format(Locale.US, "تم رفع الحرارة إلى %.1f°", acTemp));
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Lower Temp
    if (norm.contains("نزل الحراره") || norm.contains("خفض الحراره") || norm.contains("وطي الحراره")
        || norm.contains("قلل الحراره") || norm.contains("برد") || norm.contains("برد اكثر")) {
      adjustAcTemp(-1.0f);
      updateVoiceActionFeedback(String.format(Locale.US, "تم خفض الحرارة إلى %.1f°", acTemp));
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Raise Fan
    if (norm.contains("زيد المروحه") || norm.contains("قوي المروحه") || norm.contains("علي المروحه")
        || norm.contains("ارفع المروحه") || norm.contains("سرع المروحه") || norm.contains("مروحه اعلى")) {
      adjustAcFan(1);
      updateVoiceActionFeedback("تمت زيادة المروحة إلى " + acFan);
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Lower Fan
    if (norm.contains("نقص المروحه") || norm.contains("خفف المروحه") || norm.contains("وطي المروحه")
        || norm.contains("قلل المروحه") || norm.contains("هدي المروحه") || norm.contains("مروحه اقل")) {
      adjustAcFan(-1);
      updateVoiceActionFeedback("تم تخفيف المروحة إلى " + acFan);
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Open AC Screen
    if (norm.contains("شاشه المكيف") || norm.contains("تطبيق المكيف") || norm.contains("اعدادات المكيف")
        || norm.equals("المكيف") || norm.equals("مكيف")) {
      openCarComponent("com.pateo.bjev.airconditioner",
          "com.pateo.bjev.airconditioner.activity.AirconditionActivity",
          getString(R.string.car_ac));
      updateVoiceActionFeedback("جاري فتح شاشة المكيف");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }

    // 3. Audio / Volume (الصوت)
    // Raise Volume
    if (norm.contains("ارفع الصوت") || norm.contains("علي الصوت") || norm.contains("زيد الصوت")
        || norm.contains("قوي الصوت") || norm.contains("صوت اعلى")) {
      am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
      updateVolumeDisplay();
      updateVoiceActionFeedback("تم رفع مستوى الصوت");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Lower Volume
    if (norm.contains("وطي الصوت") || norm.contains("نزل الصوت") || norm.contains("خفض الصوت")
        || norm.contains("قلل الصوت") || norm.contains("خفف الصوت") || norm.contains("صوت اقل")) {
      am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
      updateVolumeDisplay();
      updateVoiceActionFeedback("تم خفض مستوى الصوت");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Mute Volume
    if (norm.contains("اكتم الصوت") || norm.contains("كتم الصوت") || norm.contains("كتم")
        || norm.contains("صامت") || norm.contains("سكات")) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI);
      } else {
        am.setStreamMute(AudioManager.STREAM_MUSIC, true);
      }
      updateVolumeDisplay();
      updateVoiceActionFeedback("تم كتم الصوت");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }

    // 4. Music Playback (الموسيقى)
    // Next track
    if (norm.contains("التالي") || norm.contains("الاغنيه الجايه") || norm.contains("التراك الجاي")
        || norm.contains("بعده") || norm.contains("اللي بعده") || norm.contains("نكست")) {
      if (mediaCtl != null) mediaCtl.getTransportControls().skipToNext();
      else sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT);
      updateVoiceActionFeedback("الأغنية التالية ⏭");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Previous track
    if (norm.contains("السابق") || norm.contains("الاغنيه السابقه") || norm.contains("اللي قبله")
        || norm.contains("رجع") || norm.contains("القبل")) {
      if (mediaCtl != null) mediaCtl.getTransportControls().skipToPrevious();
      else sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS);
      updateVoiceActionFeedback("الأغنية السابقة ⏮");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Play
    if (norm.contains("شغل الاغاني") || norm.contains("شغل الموسيقى") || norm.contains("استئناف")
        || norm.contains("شغل") || norm.contains("تشغيل") || norm.contains("كمل")) {
      if (mediaCtl != null) mediaCtl.getTransportControls().play();
      else sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY);
      updateVoiceActionFeedback("تشغيل الموسيقى ▶");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    // Pause / Stop
    if (norm.contains("وقف الاغاني") || norm.contains("وقف الموسيقى") || norm.contains("ايقاف مؤقت")
        || norm.contains("وقف") || norm.contains("ايقاف") || norm.contains("اسكت")) {
      if (mediaCtl != null) mediaCtl.getTransportControls().pause();
      else sendMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE);
      updateVoiceActionFeedback("إيقاف الموسيقى ⏸");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }

    // 5. Open Apps (فتح التطبيقات)
    if (norm.contains("الاعدادات") || norm.contains("الضبط")) {
      launchDockSlot(8);
      updateVoiceActionFeedback("جاري فتح الإعدادات...");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("الموسيقى") || norm.contains("الاغاني")) {
      openMusicApp();
      updateVoiceActionFeedback("جاري فتح الموسيقى...");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("الخرائط") || norm.contains("الملاحه") || norm.contains("الجي بي اس")) {
      launchDockSlot(3);
      updateVoiceActionFeedback("جاري فتح الخرائط...");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("يوتيوب")) {
      openAppByPackageOrSearch("com.google.android.youtube", "يوتيوب");
      updateVoiceActionFeedback("جاري فتح يوتيوب...");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("اندرويد اوتو")) {
      launchMirrorApp(0);
      updateVoiceActionFeedback("جاري فتح Android Auto...");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("كار بلاي") || norm.contains("ابل كار بلاي")) {
      launchMirrorApp(1);
      updateVoiceActionFeedback("جاري فتح Apple CarPlay...");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("كار بيت") || norm.contains("كاربيت")) {
      launchMirrorApp(2);
      updateVoiceActionFeedback("جاري فتح CarbitLink...");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("اللانشر الاصلي") || norm.contains("النظام الاصلي") || norm.contains("الشاشه الاصليه") || norm.contains("واجهه السياره")) {
      launchOriginalLauncher();
      updateVoiceActionFeedback("جاري فتح النظام الأصلي...");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }
    if (norm.contains("التطبيقات") || norm.contains("البرامج")) {
      showAppGridModal(0, 0);
      updateVoiceActionFeedback("عرض التطبيقات...");
      ui.postDelayed(this::hideVoiceOverlay, 2000);
      return;
    }

    // Default: If unrecognized command, do maps search
    updateVoiceActionFeedback("جاري البحث: " + rawText);
    ui.postDelayed(() -> {
      hideVoiceOverlay();
      openNavigation(rawText);
    }, 2000);
  }

  void openNavigation(String query) {
    try {
      Uri uri = Uri.parse("google.navigation:q=" + Uri.encode(query));
      Intent i = new Intent(Intent.ACTION_VIEW, uri);
      i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      startActivity(i);
    } catch (Exception e1) {
      try {
        Uri geo = Uri.parse("geo:0,0?q=" + Uri.encode(query));
        Intent i2 = new Intent(Intent.ACTION_VIEW, geo);
        i2.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i2);
      } catch (Exception e2) {
        Toast.makeText(this, "تعذر فتح تطبيق الملاحة", Toast.LENGTH_SHORT).show();
      }
    }
  }

  void openAppByPackageOrSearch(String pkg, String label) {
    if (openCarComponent(pkg, null, null)) return;
    Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
    if (launch != null) {
      launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      startActivity(launch);
      return;
    }
    Toast.makeText(this, getString(R.string.car_app_not_found, label), Toast.LENGTH_SHORT).show();
  }

  void launchOriginalLauncher() {
    if (openCarComponent("com.pateo.bjev.launcher", "com.pateo.bjev.launcher.view.ui.Launcher", null)) return;
    if (openCarComponent("com.pateo.bjev.launcher", null, null)) return;
    if (openCarComponent("com.jancar.launcher", null, null)) return;
    if (openCarComponent("com.android.launcher3", null, null)) return;
    Toast.makeText(this, getString(R.string.car_app_not_found, getString(R.string.original_launcher)), Toast.LENGTH_SHORT).show();
  }

  void openMusicApp() {
    if (mediaCtl != null) {
      if (mediaCtl.getSessionActivity() != null) {
        try {
          mediaCtl.getSessionActivity().send();
          return;
        } catch (Exception ignored) {}
      }
      if (openCarComponent(mediaCtl.getPackageName(), null, null)) return;
    }
    if (openCarComponent("com.pateo.bjev.music", "com.pateo.bjev.music.MainActivity", null)) return;
    if (openCarComponent("com.jancar.music", null, null)) return;
    start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC));
  }

  boolean openCarComponent(String pkg, String cls, String label) {
    if (pkg == null) return false;
    PackageManager pm = getPackageManager();
    try {
      if (!pm.getApplicationInfo(pkg, 0).enabled) return false;
    } catch (Exception e) {
      return false;
    }

    try {
      if (cls != null) {
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.setComponent(new ComponentName(pkg, cls));
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        startActivity(i);
        return true;
      }
    } catch (Exception ignored) {}

    try {
      if (cls != null) {
        Intent i2 = new Intent(Intent.ACTION_MAIN);
        i2.setComponent(new ComponentName(pkg, cls));
        i2.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        startActivity(i2);
        return true;
      }
    } catch (Exception ignored) {}

    try {
      Intent i3 = pm.getLaunchIntentForPackage(pkg);
      if (i3 != null) {
        i3.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        startActivity(i3);
        return true;
      }
    } catch (Exception ignored) {}

    if (label != null) {
      Toast.makeText(this, getString(R.string.car_app_not_found, label), Toast.LENGTH_SHORT).show();
    }
    return false;
  }

  boolean open(String pkg, String cls) {
    return openCarComponent(pkg, cls, null);
  }

  boolean start(Intent i) {
    if (i == null) return false;
    try {
      i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
      startActivity(i);
      return true;
    } catch (Exception e) {
      return false;
    }
  }

  // --------------------------------------------------------------------------
  // Media Playback Integration
  // --------------------------------------------------------------------------

  void startMediaSessionListener() {
    if (msm == null) return;
    try {
      msm.addOnActiveSessionsChangedListener(controllers -> ui.post(this::refreshMediaState), listenerComp);
      refreshMediaState();
    } catch (Exception ignored) {}
  }

  void refreshMediaState() {
    if (msm == null) return;
    try {
      List<MediaController> list = msm.getActiveSessions(listenerComp);
      if (list != null && !list.isEmpty()) {
        mediaCtl = list.get(0);
        mediaCtl.registerCallback(mediaCallback);
        updateMediaMetadata(mediaCtl.getMetadata());
        updatePlaybackState(mediaCtl.getPlaybackState());
        return;
      }
    } catch (Exception ignored) {}

    tvSongTitle.setText(R.string.media_none);
    tvSongArtist.setText("BAIC Infotainment · Bluetooth");
    updatePlayPauseButton(false);
  }

  final MediaController.Callback mediaCallback = new MediaController.Callback() {
    @Override
    public void onMetadataChanged(MediaMetadata m) {
      updateMediaMetadata(m);
    }

    @Override
    public void onPlaybackStateChanged(PlaybackState s) {
      updatePlaybackState(s);
    }
  };

  void updateMediaMetadata(MediaMetadata m) {
    if (m == null) return;
    String title = m.getString(MediaMetadata.METADATA_KEY_TITLE);
    String artist = m.getString(MediaMetadata.METADATA_KEY_ARTIST);
    Bitmap art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
    if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);

    tvSongTitle.setText(TextUtils.isEmpty(title) ? getString(R.string.media_none) : title);
    tvSongArtist.setText(TextUtils.isEmpty(artist) ? "BAIC Infotainment" : artist);
    if (art != null) {
      vinylDisc.setCenterBitmap(art);
    }
  }

  void updatePlaybackState(PlaybackState s) {
    if (s == null) return;
    isPlaying = s.getState() == PlaybackState.STATE_PLAYING;
    updatePlayPauseButton(isPlaying);
    vinylDisc.setSpinning(isPlaying);
  }

  void updatePlayPauseButton(boolean playing) {
    btnPlay.setImageDrawable(new BtnGlyph(playing ? BtnGlyph.PAUSE : BtnGlyph.PLAY));
  }

  void togglePlayPause() {
    if (mediaCtl != null) {
      PlaybackState s = mediaCtl.getPlaybackState();
      if (s != null && s.getState() == PlaybackState.STATE_PLAYING) {
        mediaCtl.getTransportControls().pause();
      } else {
        mediaCtl.getTransportControls().play();
      }
    } else {
      sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
    }
  }

  void sendMediaKey(int keyCode) {
    long now = android.os.SystemClock.uptimeMillis();
    Intent down = new Intent(Intent.ACTION_MEDIA_BUTTON);
    down.putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
    sendOrderedBroadcast(down, null);

    Intent up = new Intent(Intent.ACTION_MEDIA_BUTTON);
    up.putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
    sendOrderedBroadcast(up, null);
  }

  // --------------------------------------------------------------------------
  // GPS Location & Speed Tracking
  // --------------------------------------------------------------------------

  void startLocationUpdates() {
    if (lm == null) return;
    try {
      if (checkCallingOrSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
        if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
          lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 1.0f, this);
        }
        if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
          lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000, 5.0f, this);
        }
      }
    } catch (Exception ignored) {}
  }

  @Override
  public void onLocationChanged(Location loc) {
    if (loc == null) return;
    float spd = loc.hasSpeed() ? (loc.getSpeed() * 3.6f) : 0f;
    if (spd < 1.5f) spd = 0f;
    currentSpeedKmH = spd;
    currentGear = currentSpeedKmH > 0 ? "D" : "P";
    updateGearIndicator();
  }

  @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
  @Override public void onProviderEnabled(String provider) {}
  @Override public void onProviderDisabled(String provider) {}

  // --------------------------------------------------------------------------
  // Broadcast Receivers & Status Updates
  // --------------------------------------------------------------------------

  void startReceivers() {
    IntentFilter tf = new IntentFilter(Intent.ACTION_TIME_TICK);
    tf.addAction(Intent.ACTION_TIME_CHANGED);
    tf.addAction(Intent.ACTION_TIMEZONE_CHANGED);
    registerReceiver(tickReceiver, tf);

    IntentFilter nf = new IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION);
    nf.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
    nf.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
    nf.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
    nf.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
    registerReceiver(networkBtReceiver, nf);

    getContentResolver().registerContentObserver(
        android.provider.Settings.System.CONTENT_URI, true, new ContentObserver(ui) {
          @Override
          public void onChange(boolean selfChange) {
            updateVolumeDisplay();
          }
        });
  }

  final BroadcastReceiver tickReceiver = new BroadcastReceiver() {
    @Override
    public void onReceive(Context context, Intent intent) {
      updateClockAndDate();
    }
  };

  final BroadcastReceiver networkBtReceiver = new BroadcastReceiver() {
    @Override
    public void onReceive(Context context, Intent intent) {
      BluetoothDevice d = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
      if (d != null && BluetoothDevice.ACTION_ACL_CONNECTED.equals(intent.getAction())) {
        btConnectedNames.add(d.getName() != null ? d.getName() : d.getAddress());
      }
      if (d != null && BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(intent.getAction())) {
        btConnectedNames.remove(d.getName() != null ? d.getName() : d.getAddress());
      }
      updateStatusNetwork();
    }
  };

  void updateClockAndDate() {
    if (tvDate == null || tvTime == null) return;
    Date now = new Date();
    SimpleDateFormat df = new SimpleDateFormat("EEE, MMM d", Locale.getDefault());
    SimpleDateFormat tf = new SimpleDateFormat("h:mm a", Locale.getDefault());
    tvDate.setText(df.format(now));
    tvTime.setText(tf.format(now));
  }

  void updateStatusNetwork() {
    if (tvWifiStatus == null || tvBtStatus == null) return;

    boolean wifiOn = wm != null && wm.isWifiEnabled();
    String ssid = null;
    if (wifiOn && wm != null) {
      try {
        WifiInfo wi = wm.getConnectionInfo();
        if (wi != null && wi.getNetworkId() != -1) {
          ssid = wi.getSSID();
          if (ssid != null) ssid = ssid.replace("\"", "");
          if (ssid != null && ssid.contains("unknown ssid")) ssid = null;
        }
      } catch (Exception ignored) {}
    }
    tvWifiStatus.setText(!wifiOn ? getString(R.string.state_off) : ssid != null ? ssid : "Connected");
    ivWifi.setAlpha(!wifiOn || ssid == null ? 0.45f : 1.0f);

    boolean btOn = btAdapter != null && btAdapter.isEnabled();
    String dev = btConnectedNames.isEmpty() ? null : btConnectedNames.iterator().next();
    tvBtStatus.setText(!btOn ? getString(R.string.state_off) : dev != null ? dev : "Ready");
    ivBt.setAlpha(!btOn || dev == null ? 0.45f : 1.0f);
  }

  void updateVolumeDisplay() {
    if (am == null || tvVolStatus == null) return;
    try {
      int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
      int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
      int pct = Math.round((cur / (float) max) * 100);
      tvVolStatus.setText(pct + "%");
    } catch (Exception ignored) {}
  }

  // --------------------------------------------------------------------------
  // Volume Slider Dialog Overlay
  // --------------------------------------------------------------------------

  void showVolumeDialog() {
    if (am == null) return;
    if (volumeOverlay != null) {
      volumeOverlay.setVisibility(View.VISIBLE);
      return;
    }

    volumeOverlay = new FrameLayout(this);
    volumeOverlay.setBackgroundColor(0x88000000);
    volumeOverlay.setOnClickListener(v -> volumeOverlay.setVisibility(View.GONE));

    LinearLayout card = createGlassCard(dp(22));
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(dp(28), dp(24), dp(28), dp(24));

    TextView title = text(16, TXT_PRIMARY, "sans-serif-black");
    title.setText(R.string.volume);
    title.setGravity(Gravity.CENTER);
    card.addView(title);

    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(18), 0, 0);

    ImageView down = new ImageView(this);
    down.setImageDrawable(new Glyph(Glyph.VOL, 0xFF94A3B8));
    down.setPadding(dp(10), dp(10), dp(10), dp(10));
    row.addView(down, new LinearLayout.LayoutParams(dp(44), dp(44)));

    SeekBar sb = new SeekBar(this);
    int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
    int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
    sb.setMax(max);
    sb.setProgress(cur);
    sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
        if (fromUser) {
          am.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0);
          updateVolumeDisplay();
        }
      }
      @Override public void onStartTrackingTouch(SeekBar s) {}
      @Override public void onStopTrackingTouch(SeekBar s) {}
    });
    row.addView(sb, new LinearLayout.LayoutParams(dp(320), -2));

    ImageView up = new ImageView(this);
    up.setImageDrawable(new Glyph(Glyph.VOL, ACCENT_AMBER));
    up.setPadding(dp(10), dp(10), dp(10), dp(10));
    row.addView(up, new LinearLayout.LayoutParams(dp(44), dp(44)));

    down.setOnClickListener(v -> {
      am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0);
      sb.setProgress(am.getStreamVolume(AudioManager.STREAM_MUSIC));
      updateVolumeDisplay();
    });
    up.setOnClickListener(v -> {
      am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0);
      sb.setProgress(am.getStreamVolume(AudioManager.STREAM_MUSIC));
      updateVolumeDisplay();
    });

    card.addView(row);
    card.setOnClickListener(v -> {});

    FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
    volumeOverlay.addView(card, clp);
    root.addView(volumeOverlay, new FrameLayout.LayoutParams(-1, -1));
  }

  // --------------------------------------------------------------------------
  // Beijing U5 Plus Hardware Control Center (CANBUS)
  // --------------------------------------------------------------------------

  void showCarControlModal() {
    final Dialog dialog = new Dialog(this);
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

    float d = density;
    int dp8 = (int) (8 * d), dp12 = (int) (12 * d), dp16 = (int) (16 * d), dp20 = (int) (20 * d);

    LinearLayout container = new LinearLayout(this);
    container.setOrientation(LinearLayout.VERTICAL);
    container.setPadding(dp20, dp16, dp20, dp16);

    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0xF0070B14); // Dark luxury automotive glass
    bg.setCornerRadius(18 * d);
    bg.setStroke((int) (1.5f * d), 0x5538BDF8);
    container.setBackground(bg);

    // 1. Header Row
    LinearLayout header = new LinearLayout(this);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(0, 0, 0, dp12);

    ImageView ivCar = new ImageView(this);
    ivCar.setImageDrawable(new Glyph(Glyph.CAR, ACCENT_BLUE));
    header.addView(ivCar, new LinearLayout.LayoutParams((int) (28 * d), (int) (28 * d)));

    LinearLayout titleBox = new LinearLayout(this);
    titleBox.setOrientation(LinearLayout.VERTICAL);
    titleBox.setPadding((int) (12 * d), 0, 0, 0);

    TextView tvTitle = text(17, TXT_PRIMARY, "sans-serif-bold");
    tvTitle.setText("التحكم في السيارة — Beijing U5 Plus");
    titleBox.addView(tvTitle);

    TextView tvSub = text(11, ACCENT_CYAN, "sans-serif");
    tvSub.setText("أوامر هاردوير مباشرة عبر CANBUS بواسطة Root");
    titleBox.addView(tvSub);

    header.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1.0f));

    // Button to open factory BAIC app
    Button btnBaicApp = new Button(this);
    btnBaicApp.setText("🚗 نظام BAIC الأصلي");
    btnBaicApp.setTextColor(Color.WHITE);
    btnBaicApp.setTextSize(12);
    GradientDrawable baicBg = new GradientDrawable();
    baicBg.setColor(0x350284C7);
    baicBg.setCornerRadius(10 * d);
    baicBg.setStroke((int) (1 * d), 0x6638BDF8);
    btnBaicApp.setBackground(baicBg);
    btnBaicApp.setPadding(dp12, (int) (6 * d), dp12, (int) (6 * d));
    btnBaicApp.setOnClickListener(v -> {
      dialog.dismiss();
      launchDockSlot(0);
    });
    header.addView(btnBaicApp);

    // Close button
    ImageView ivClose = new ImageView(this);
    ivClose.setImageDrawable(new Glyph(Glyph.CLOSE, TXT_MUTED));
    ivClose.setPadding(dp8, dp8, dp8, dp8);
    LinearLayout.LayoutParams clpClose = new LinearLayout.LayoutParams((int) (32 * d), (int) (32 * d));
    clpClose.leftMargin = dp12;
    ivClose.setLayoutParams(clpClose);
    ivClose.setOnClickListener(v -> dialog.dismiss());
    header.addView(ivClose);

    container.addView(header);

    // Divider
    View divider = new View(this);
    divider.setBackgroundColor(0x3338BDF8);
    container.addView(divider, new LinearLayout.LayoutParams(-1, (int) (1 * d)));

    // ScrollView for controls
    ScrollView scroll = new ScrollView(this);
    scroll.setVerticalScrollBarEnabled(false);
    LinearLayout content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    content.setPadding(0, dp12, 0, 0);

    // SECTION 1: Sunroof (فتحة السقف)
    content.addView(createSectionHeader("☀️ فتحة السقف"));
    LinearLayout rowSunroof = new LinearLayout(this);
    rowSunroof.setOrientation(LinearLayout.HORIZONTAL);
    rowSunroof.addView(createCarButton("فتح السقف", 0x3310B981, 0xFF34D399, v -> {
      CarHardwareController.openSunroof();
      Toast.makeText(Home.this, "جاري فتح السقف", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (44 * d), 1.0f));

    View s1 = new View(this);
    rowSunroof.addView(s1, new LinearLayout.LayoutParams(dp12, -1));

    rowSunroof.addView(createCarButton("إغلاق السقف", 0x33EF4444, 0xFFF87171, v -> {
      CarHardwareController.closeSunroof();
      Toast.makeText(Home.this, "جاري إغلاق السقف", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (44 * d), 1.0f));
    content.addView(rowSunroof);

    // SECTION 2: Windows (نوافذ السيارة)
    content.addView(createSectionHeader("🪟 نوافذ السيارة (الشبابيك)"));
    LinearLayout rowAllWindows = new LinearLayout(this);
    rowAllWindows.setOrientation(LinearLayout.HORIZONTAL);
    rowAllWindows.addView(createCarButton("فتح جميع النوافذ (بالتتابع)", 0x330284C7, 0xFF38BDF8, v -> {
      CarHardwareController.openAllWindows();
      Toast.makeText(Home.this, "جاري فتح جميع الشبابيك بتتابع 300ms", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (44 * d), 1.0f));

    View s2 = new View(this);
    rowAllWindows.addView(s2, new LinearLayout.LayoutParams(dp12, -1));

    rowAllWindows.addView(createCarButton("إغلاق جميع النوافذ (بالتتابع)", 0x33EF4444, 0xFFF87171, v -> {
      CarHardwareController.closeAllWindows();
      Toast.makeText(Home.this, "جاري إغلاق جميع الشبابيك بتتابع 300ms", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (44 * d), 1.0f));
    content.addView(rowAllWindows);

    // Individual Windows 4x2
    LinearLayout rowIndivWindows = new LinearLayout(this);
    rowIndivWindows.setOrientation(LinearLayout.HORIZONTAL);
    rowIndivWindows.setPadding(0, dp8, 0, 0);

    // Driver Window
    rowIndivWindows.addView(createWindowControlPair("السائق",
        v -> { CarHardwareController.openDriverWindow(); Toast.makeText(Home.this, "فتح شباك السائق", Toast.LENGTH_SHORT).show(); },
        v -> { CarHardwareController.closeDriverWindow(); Toast.makeText(Home.this, "إغلاق شباك السائق", Toast.LENGTH_SHORT).show(); }),
        new LinearLayout.LayoutParams(0, -2, 1.0f));

    View s3 = new View(this);
    rowIndivWindows.addView(s3, new LinearLayout.LayoutParams(dp8, -1));

    // Passenger Window
    rowIndivWindows.addView(createWindowControlPair("الراكب",
        v -> { CarHardwareController.openPassengerWindow(); Toast.makeText(Home.this, "فتح شباك الراكب", Toast.LENGTH_SHORT).show(); },
        v -> { CarHardwareController.closePassengerWindow(); Toast.makeText(Home.this, "إغلاق شباك الراكب", Toast.LENGTH_SHORT).show(); }),
        new LinearLayout.LayoutParams(0, -2, 1.0f));

    View s4 = new View(this);
    rowIndivWindows.addView(s4, new LinearLayout.LayoutParams(dp8, -1));

    // Rear Left
    rowIndivWindows.addView(createWindowControlPair("خلفي يسار",
        v -> { CarHardwareController.openRearLeftWindow(); Toast.makeText(Home.this, "فتح شباك خلفي يسار", Toast.LENGTH_SHORT).show(); },
        v -> { CarHardwareController.closeRearLeftWindow(); Toast.makeText(Home.this, "إغلاق شباك خلفي يسار", Toast.LENGTH_SHORT).show(); }),
        new LinearLayout.LayoutParams(0, -2, 1.0f));

    View s5 = new View(this);
    rowIndivWindows.addView(s5, new LinearLayout.LayoutParams(dp8, -1));

    // Rear Right
    rowIndivWindows.addView(createWindowControlPair("خلفي يمين",
        v -> { CarHardwareController.openRearRightWindow(); Toast.makeText(Home.this, "فتح شباك خلفي يمين", Toast.LENGTH_SHORT).show(); },
        v -> { CarHardwareController.closeRearRightWindow(); Toast.makeText(Home.this, "إغلاق شباك خلفي يمين", Toast.LENGTH_SHORT).show(); }),
        new LinearLayout.LayoutParams(0, -2, 1.0f));

    content.addView(rowIndivWindows);

    // SECTION 3: Doors & Wipers (الأبواب والمسّاحات)
    content.addView(createSectionHeader("🔒 الأبواب والمسّاحات"));
    LinearLayout rowDoorsWipers = new LinearLayout(this);
    rowDoorsWipers.setOrientation(LinearLayout.HORIZONTAL);

    rowDoorsWipers.addView(createCarButton("قفل الأبواب", 0x33EF4444, 0xFFF87171, v -> {
      CarHardwareController.lockDoors();
      Toast.makeText(Home.this, "تم قفل الأبواب 🔒", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (42 * d), 1.0f));

    View s6 = new View(this);
    rowDoorsWipers.addView(s6, new LinearLayout.LayoutParams(dp8, -1));

    rowDoorsWipers.addView(createCarButton("فتح الأبواب", 0x3310B981, 0xFF34D399, v -> {
      CarHardwareController.unlockDoors();
      Toast.makeText(Home.this, "تم فتح الأبواب 🔓", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (42 * d), 1.0f));

    View s7 = new View(this);
    rowDoorsWipers.addView(s7, new LinearLayout.LayoutParams(dp8, -1));

    rowDoorsWipers.addView(createCarButton("تشغيل المسّاحات", 0x330284C7, 0xFF38BDF8, v -> {
      CarHardwareController.startWipers();
      Toast.makeText(Home.this, "تم تشغيل المسّاحات 🌧️", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (42 * d), 1.0f));

    View s8 = new View(this);
    rowDoorsWipers.addView(s8, new LinearLayout.LayoutParams(dp8, -1));

    rowDoorsWipers.addView(createCarButton("إيقاف المسّاحات", 0x33475569, 0xFFCBD5E1, v -> {
      CarHardwareController.stopWipers();
      Toast.makeText(Home.this, "تم إيقاف المسّاحات", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (42 * d), 1.0f));

    content.addView(rowDoorsWipers);

    // SECTION 4: Fast AC (المكيف السريع)
    content.addView(createSectionHeader("❄️ المكيف والتهوية السريعة"));
    LinearLayout rowFastAc = new LinearLayout(this);
    rowFastAc.setOrientation(LinearLayout.HORIZONTAL);

    rowFastAc.addView(createCarButton("أقصى تبريد (MAX COLD)", 0x400284C7, 0xFF38BDF8, v -> {
      CarHardwareController.acMaxCold();
      CarHardwareController.acMaxFan();
      acPower = true;
      acTemp = 16.0f;
      acFan = 7;
      updateAcUi();
      Toast.makeText(Home.this, "تم تفعيل أقصى تبريد ❄", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (42 * d), 1.2f));

    View s9 = new View(this);
    rowFastAc.addView(s9, new LinearLayout.LayoutParams(dp8, -1));

    rowFastAc.addView(createCarButton("أقصى مروحة (MAX FAN)", 0x33F59E0B, 0xFFFBBF24, v -> {
      CarHardwareController.acMaxFan();
      acPower = true;
      acFan = 7;
      updateAcUi();
      Toast.makeText(Home.this, "تم رفع المروحة للأقصى 💨", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (42 * d), 1.2f));

    View s10 = new View(this);
    rowFastAc.addView(s10, new LinearLayout.LayoutParams(dp8, -1));

    rowFastAc.addView(createCarButton("إزالة الضباب", 0x33EC4899, 0xFFF472B6, v -> {
      CarHardwareController.acDefrostOn();
      Toast.makeText(Home.this, "تم تشغيل إزالة الضباب ♨", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (42 * d), 1.0f));

    View s11 = new View(this);
    rowFastAc.addView(s11, new LinearLayout.LayoutParams(dp8, -1));

    rowFastAc.addView(createCarButton("تدوير داخلي", 0x3310B981, 0xFF34D399, v -> {
      CarHardwareController.acRecirculationOn();
      Toast.makeText(Home.this, "تدوير الهواء الداخلي 🔄", Toast.LENGTH_SHORT).show();
    }), new LinearLayout.LayoutParams(0, (int) (42 * d), 1.0f));

    content.addView(rowFastAc);

    scroll.addView(content);
    container.addView(scroll, new LinearLayout.LayoutParams(-1, (int) (380 * d)));

    dialog.setContentView(container, new ViewGroup.LayoutParams((int) (840 * d), ViewGroup.LayoutParams.WRAP_CONTENT));
    if (dialog.getWindow() != null) {
      dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    }
    dialog.show();
  }

  View createSectionHeader(String title) {
    TextView tv = text(13, ACCENT_BLUE, "sans-serif-bold");
    tv.setText(title);
    tv.setPadding(0, dp(10), 0, dp(6));
    return tv;
  }

  Button createCarButton(String label, int bgColor, int textColor, View.OnClickListener onClick) {
    Button btn = new Button(this);
    btn.setText(label);
    btn.setTextColor(textColor);
    btn.setTextSize(13);
    btn.setTypeface(Typeface.create("sans-serif-bold", Typeface.BOLD));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(bgColor);
    bg.setCornerRadius(dp(10));
    bg.setStroke(dp(1), textColor & 0x55FFFFFF);
    btn.setBackground(bg);
    btn.setOnClickListener(onClick);
    press(btn);
    return btn;
  }

  View createWindowControlPair(String name, View.OnClickListener onOpen, View.OnClickListener onClose) {
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(6), dp(6), dp(6), dp(6));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0x20FFFFFF);
    bg.setCornerRadius(dp(10));
    bg.setStroke(dp(1), 0x22FFFFFF);
    box.setBackground(bg);

    TextView title = text(12, TXT_PRIMARY, "sans-serif-medium");
    title.setText(name);
    title.setGravity(Gravity.CENTER);
    title.setPadding(0, 0, 0, dp(4));
    box.addView(title);

    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);

    Button btnOpen = new Button(this);
    btnOpen.setText("فتح");
    btnOpen.setTextColor(0xFF38BDF8);
    btnOpen.setTextSize(12);
    GradientDrawable obg = new GradientDrawable();
    obg.setColor(0x330284C7);
    obg.setCornerRadius(dp(6));
    btnOpen.setBackground(obg);
    btnOpen.setPadding(0, 0, 0, 0);
    btnOpen.setOnClickListener(onOpen);
    row.addView(btnOpen, new LinearLayout.LayoutParams(0, dp(32), 1.0f));

    View sp = new View(this);
    row.addView(sp, new LinearLayout.LayoutParams(dp(4), -1));

    Button btnClose = new Button(this);
    btnClose.setText("إغلاق");
    btnClose.setTextColor(0xFFF87171);
    btnClose.setTextSize(12);
    GradientDrawable cbg = new GradientDrawable();
    cbg.setColor(0x33EF4444);
    cbg.setCornerRadius(dp(6));
    btnClose.setBackground(cbg);
    btnClose.setPadding(0, 0, 0, 0);
    btnClose.setOnClickListener(onClose);
    row.addView(btnClose, new LinearLayout.LayoutParams(0, dp(32), 1.0f));

    box.addView(row);
    return box;
  }

  // --------------------------------------------------------------------------
  // App Drawer: Filtered for User-Installed Apps Only
  // --------------------------------------------------------------------------

  void openFullAppDrawer() {
    showAppGridModal(-1, -1);
  }

  void openAppPickerForSlot(int type, int slot) {
    showAppGridModal(type, slot);
  }

  void showAppGridModal(final int targetType, final int targetSlot) {
    if (drawerOverlay != null) {
      root.removeView(drawerOverlay);
    }

    drawerOverlay = new FrameLayout(this);
    drawerOverlay.setBackgroundColor(0xCC07090F);
    drawerOverlay.setOnClickListener(v -> drawerOverlay.setVisibility(View.GONE));

    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(36), dp(20), dp(36), dp(20));

    // Header
    LinearLayout head = new LinearLayout(this);
    head.setGravity(Gravity.CENTER_VERTICAL);

    TextView title = text(18, TXT_PRIMARY, "sans-serif-black");
    title.setText(targetType > 0 ? R.string.choose_shortcut_app : R.string.all_apps);
    head.addView(title, new LinearLayout.LayoutParams(0, -2, 1.0f));

    EditText search = new EditText(this);
    search.setHint(R.string.area_search_hint);
    search.setHintTextColor(0x60FFFFFF);
    search.setTextColor(Color.WHITE);
    search.setSingleLine(true);
    search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
    GradientDrawable sb = new GradientDrawable();
    sb.setColor(0x28FFFFFF);
    sb.setCornerRadius(dp(12));
    search.setBackground(sb);
    search.setPadding(dp(16), dp(8), dp(16), dp(8));
    head.addView(search, new LinearLayout.LayoutParams(dp(280), -2));

    ImageView close = new ImageView(this);
    close.setImageDrawable(new Glyph(Glyph.CLOSE, Color.WHITE));
    close.setPadding(dp(10), dp(10), dp(10), dp(10));
    close.setOnClickListener(v -> drawerOverlay.setVisibility(View.GONE));
    head.addView(close, new LinearLayout.LayoutParams(dp(44), dp(44)));
    box.addView(head, new LinearLayout.LayoutParams(-1, -2));

    // Query installed applications
    PackageManager pm = getPackageManager();
    Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PackageManager.MATCH_ALL : 0;
    List<ResolveInfo> raw = pm.queryIntentActivities(q, flags);

    Intent qCar = new Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.CAR_LAUNCHER");
    raw.addAll(pm.queryIntentActivities(qCar, flags));

    final List<AppItem> allApps = new ArrayList<>();
    Set<String> seen = new java.util.HashSet<>();
    for (ResolveInfo ri : raw) {
      if (ri.activityInfo == null || ri.activityInfo.applicationInfo == null) continue;
      String pkg = ri.activityInfo.packageName;
      if (getPackageName().equals(pkg)) continue;

      // Filter: only user-installed apps (non-system)
      boolean isSystem = (ri.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
      if (isSystem && targetType == -1) continue;

      String key = pkg + "/" + ri.activityInfo.name;
      if (!seen.add(key)) continue;

      String l = ri.loadLabel(pm).toString();
      allApps.add(new AppItem(l, pkg, ri.activityInfo.name, ri.loadIcon(pm)));
    }
    Collections.sort(allApps, (a, b) -> a.label.compareToIgnoreCase(b.label));

    if (allApps.isEmpty()) {
      TextView emptyMsg = text(15, TXT_MUTED, "sans-serif");
      emptyMsg.setText(R.string.no_user_apps);
      emptyMsg.setGravity(Gravity.CENTER);
      box.addView(emptyMsg, new LinearLayout.LayoutParams(-1, 0, 1.0f));
    } else {
      final List<AppItem> filteredApps = new ArrayList<>(allApps);
      GridView grid = new GridView(this);
      grid.setNumColumns(7);
      grid.setVerticalSpacing(dp(14));
      grid.setHorizontalSpacing(dp(14));
      grid.setPadding(0, dp(14), 0, dp(14));

      final AppGridAdapter adapter = new AppGridAdapter(filteredApps);
      grid.setAdapter(adapter);

      search.addTextChangedListener(new TextWatcher() {
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
          String filter = s == null ? "" : s.toString().trim().toLowerCase(Locale.getDefault());
          filteredApps.clear();
          for (AppItem ai : allApps) {
            if (filter.isEmpty() || ai.label.toLowerCase(Locale.getDefault()).contains(filter)) {
              filteredApps.add(ai);
            }
          }
          adapter.notifyDataSetChanged();
        }
        @Override public void afterTextChanged(Editable s) {}
      });

      grid.setOnItemClickListener((parent, view, position, id) -> {
        AppItem item = filteredApps.get(position);
        drawerOverlay.setVisibility(View.GONE);
        if (targetType == TYPE_MIRROR) {
          prefs.edit()
              .putString("custom_mirror_pkg_" + targetSlot, item.pkg)
              .putString("custom_mirror_cls_" + targetSlot, item.cls)
              .apply();
          updateCustomMirrorTile(targetSlot, item);
        } else if (targetType == TYPE_DOCK) {
          prefs.edit()
              .putString("custom_dock_pkg_" + targetSlot, item.pkg)
              .putString("custom_dock_cls_" + targetSlot, item.cls)
              .apply();
          Toast.makeText(Home.this, item.label, Toast.LENGTH_SHORT).show();
        } else {
          openCarComponent(item.pkg, item.cls, item.label);
        }
      });

      box.addView(grid, new LinearLayout.LayoutParams(-1, -1));
    }

    box.setOnClickListener(v -> {});
    drawerOverlay.addView(box, new FrameLayout.LayoutParams(-1, -1));
    root.addView(drawerOverlay, new FrameLayout.LayoutParams(-1, -1));
  }

  void updateCustomMirrorTile(int slot, AppItem item) {
    if (slot == 0 && tvMirror0 != null) {
      tvMirror0.setText(item.label);
      ivMirror0.setImageDrawable(item.icon);
    } else if (slot == 1 && tvMirror1 != null) {
      tvMirror1.setText(item.label);
      ivMirror1.setImageDrawable(item.icon);
    } else if (slot == 2 && tvMirror2 != null) {
      tvMirror2.setText(item.label);
      ivMirror2.setImageDrawable(item.icon);
    }
  }

  static class AppItem {
    final String label, pkg, cls;
    final Drawable icon;
    AppItem(String l, String p, String c, Drawable ic) {
      label = l; pkg = p; cls = c; icon = ic;
    }
  }

  class AppGridAdapter extends BaseAdapter {
    final List<AppItem> items;
    AppGridAdapter(List<AppItem> it) { items = it; }
    @Override public int getCount() { return items.size(); }
    @Override public Object getItem(int p) { return items.get(p); }
    @Override public long getItemId(int p) { return p; }
    @Override public View getView(int p, View v, ViewGroup parent) {
      LinearLayout c = (v instanceof LinearLayout) ? (LinearLayout) v : new LinearLayout(Home.this);
      if (v == null) {
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setPadding(dp(6), dp(10), dp(6), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x350B1220);
        bg.setCornerRadius(dp(16));
        c.setBackground(bg);

        ImageView iv = new ImageView(Home.this);
        c.addView(iv, new LinearLayout.LayoutParams(dp(54), dp(54)));

        TextView tv = text(12, TXT_PRIMARY, "sans-serif-medium");
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(6), 0, 0);
        c.addView(tv, new LinearLayout.LayoutParams(-1, -2));
      }
      AppItem item = items.get(p);
      ImageView iv = (ImageView) c.getChildAt(0);
      TextView tv = (TextView) c.getChildAt(1);
      iv.setImageDrawable(item.icon);
      tv.setText(item.label);
      return c;
    }
  }

  // --------------------------------------------------------------------------
  // UI Helpers (Glass Cards, 75% Transparency, Text Shadow)
  // --------------------------------------------------------------------------

  LinearLayout createGlassCard(int cornerRadiusPx) {
    LinearLayout card = new LinearLayout(this);
    GradientDrawable gd = new GradientDrawable();
    gd.setColor(CARD_BG);
    gd.setCornerRadius(cornerRadiusPx);
    gd.setStroke(dp(1), CARD_BORDER);
    card.setBackground(gd);
    return card;
  }

  LinearLayout glassCapsule(int cornerRadiusPx) {
    LinearLayout c = new LinearLayout(this);
    c.setOrientation(LinearLayout.HORIZONTAL);
    c.setGravity(Gravity.CENTER_VERTICAL);
    GradientDrawable gd = new GradientDrawable();
    gd.setColor(CARD_BG);
    gd.setCornerRadius(cornerRadiusPx);
    gd.setStroke(dp(1), CARD_BORDER);
    c.setBackground(gd);
    return c;
  }

  TextView text(int sp, int color, String font) {
    TextView t = new TextView(this);
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
    t.setTextColor(color);
    t.setTypeface(Typeface.create(font, Typeface.NORMAL));
    t.setIncludeFontPadding(false);
    t.setShadowLayer(dp(3), 0, dp(1), 0xCC000000); // 100% readable text shadow over video!
    return t;
  }

  static int dp(float v) {
    return Math.round(v * density);
  }

  void press(View v) {
    v.setOnTouchListener((view, e) -> {
      if (e.getAction() == MotionEvent.ACTION_DOWN) view.setAlpha(0.6f);
      else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) view.setAlpha(1.0f);
      return false;
    });
  }

  // --------------------------------------------------------------------------
  // Custom Views
  // --------------------------------------------------------------------------

  /**
   * Vinyl Disc View for the Music Player
   */
  public class VinylDiscView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float rotationAngle = 0f;
    private boolean isSpinning = false;
    private Bitmap centerBmp = null;

    public VinylDiscView(Context context) {
      super(context);
    }

    public void setSpinning(boolean spin) {
      if (this.isSpinning != spin) {
        this.isSpinning = spin;
        if (spin) post(spinRunnable);
      }
    }

    public void setCenterBitmap(Bitmap b) {
      this.centerBmp = b;
      invalidate();
    }

    final Runnable spinRunnable = new Runnable() {
      @Override public void run() {
        if (!isSpinning) return;
        rotationAngle = (rotationAngle + 2f) % 360f;
        invalidate();
        postDelayed(this, 30);
      }
    };

    @Override
    protected void onDraw(Canvas c) {
      super.onDraw(c);
      float w = getWidth(), h = getHeight();
      float cx = w / 2f, cy = h / 2f, r = Math.min(w, h) / 2f - dp(2);

      c.save();
      c.rotate(rotationAngle, cx, cy);

      p.setStyle(Paint.Style.FILL);
      p.setColor(0xFF141722);
      c.drawCircle(cx, cy, r, p);

      p.setStyle(Paint.Style.STROKE);
      p.setColor(0x22FFFFFF);
      p.setStrokeWidth(dp(1.2f));
      for (float gr = r * 0.55f; gr < r * 0.92f; gr += dp(4)) {
        c.drawCircle(cx, cy, gr, p);
      }

      p.setStyle(Paint.Style.FILL);
      p.setColor(ACCENT_CYAN);
      c.drawCircle(cx, cy, r * 0.38f, p);

      p.setColor(0xFF0B0E14);
      c.drawCircle(cx, cy, r * 0.09f, p);

      c.restore();
    }
  }

  /**
   * Vector Drawing Engine for UI Icons
   */
  public static class Glyph extends Drawable {
    public static final int WIFI = 0, BT = 1, VOL = 2, BATTERY = 3, MIC = 4,
        AC = 5, CAR = 6, PHONE = 7, NAV = 8, DASHCAM = 9,
        MEDIA = 10, RADIO = 11, VIDEO = 12, GEAR = 13, APPS = 14,
        ROAD = 15, FLAG = 16, SPEED = 17, ANDROID_AUTO = 18, CARPLAY = 19,
        CARBITLINK = 20, CLOSE = 21, POWER = 22, FAN = 23, UPDATE = 24;

    final int kind;
    final int color;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public Glyph(int k, int c) {
      kind = k;
      color = c;
    }

    @Override
    public void draw(Canvas c) {
      float w = getBounds().width(), h = getBounds().height();
      float x = getBounds().left, y = getBounds().top;
      p.setColor(color);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);

      switch (kind) {
        case WIFI:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.1f);
          float cx = x + w / 2, cy = y + h * 0.8f;
          c.drawArc(new RectF(cx - w * 0.4f, cy - w * 0.7f, cx + w * 0.4f, cy + w * 0.1f), 205, 130, false, p);
          c.drawArc(new RectF(cx - w * 0.25f, cy - w * 0.55f, cx + w * 0.25f, cy - w * 0.05f), 205, 130, false, p);
          p.setStyle(Paint.Style.FILL);
          c.drawCircle(cx, cy - h * 0.05f, w * 0.08f, p);
          break;

        case BT:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.11f);
          Path bp = new Path();
          bp.moveTo(x + w * 0.5f, y + h * 0.15f);
          bp.lineTo(x + w * 0.5f, y + h * 0.85f);
          bp.lineTo(x + w * 0.78f, y + h * 0.65f);
          bp.lineTo(x + w * 0.22f, y + h * 0.35f);
          bp.moveTo(x + w * 0.22f, y + h * 0.65f);
          bp.lineTo(x + w * 0.78f, y + h * 0.35f);
          bp.lineTo(x + w * 0.5f, y + h * 0.15f);
          c.drawPath(bp, p);
          break;

        case VOL:
          p.setStyle(Paint.Style.FILL);
          Path vp = new Path();
          vp.moveTo(x + w * 0.18f, y + h * 0.38f);
          vp.lineTo(x + w * 0.38f, y + h * 0.38f);
          vp.lineTo(x + w * 0.62f, y + h * 0.18f);
          vp.lineTo(x + w * 0.62f, y + h * 0.82f);
          vp.lineTo(x + w * 0.38f, y + h * 0.62f);
          vp.lineTo(x + w * 0.18f, y + h * 0.62f);
          vp.close();
          c.drawPath(vp, p);
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.09f);
          c.drawArc(new RectF(x + w * 0.45f, y + h * 0.25f, x + w * 0.85f, y + h * 0.75f), -45, 90, false, p);
          break;

        case BATTERY:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.1f);
          c.drawRoundRect(new RectF(x + w * 0.1f, y + h * 0.25f, x + w * 0.82f, y + h * 0.75f), dp(2), dp(2), p);
          p.setStyle(Paint.Style.FILL);
          c.drawRoundRect(new RectF(x + w * 0.82f, y + h * 0.4f, x + w * 0.92f, y + h * 0.6f), dp(1), dp(1), p);
          c.drawRect(x + w * 0.2f, y + h * 0.35f, x + w * 0.68f, y + h * 0.65f, p);
          break;

        case MIC:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.1f);
          c.drawRoundRect(new RectF(x + w * 0.34f, y + h * 0.15f, x + w * 0.66f, y + h * 0.58f), w * 0.16f, w * 0.16f, p);
          c.drawArc(new RectF(x + w * 0.22f, y + h * 0.25f, x + w * 0.78f, y + h * 0.7f), 0, 180, false, p);
          c.drawLine(x + w * 0.5f, y + h * 0.7f, x + w * 0.5f, y + h * 0.88f, p);
          c.drawLine(x + w * 0.32f, y + h * 0.88f, x + w * 0.68f, y + h * 0.88f, p);
          break;

        case AC:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.08f);
          float acX = x + w / 2, acY = y + h / 2, acR = w * 0.36f;
          for (int i = 0; i < 3; i++) {
            double a = Math.PI / 3 * i;
            float dx = (float) Math.cos(a) * acR, dy = (float) Math.sin(a) * acR;
            c.drawLine(acX - dx, acY - dy, acX + dx, acY + dy, p);
            float px1 = acX + dx * 0.65f, py1 = acY + dy * 0.65f;
            float px2 = acX - dx * 0.65f, py2 = acY - dy * 0.65f;
            c.drawLine(px1, py1, px1 - dy * 0.32f, py1 + dx * 0.32f, p);
            c.drawLine(px1, py1, px1 + dy * 0.32f, py1 - dx * 0.32f, p);
            c.drawLine(px2, py2, px2 - dy * 0.32f, py2 + dx * 0.32f, p);
            c.drawLine(px2, py2, px2 + dy * 0.32f, py2 - dx * 0.32f, p);
          }
          p.setStyle(Paint.Style.FILL);
          c.drawCircle(acX, acY, w * 0.08f, p);
          break;

        case CAR:
          p.setStyle(Paint.Style.FILL);
          Path carp = new Path();
          carp.moveTo(x + w * 0.16f, y + h * 0.56f);
          carp.lineTo(x + w * 0.28f, y + h * 0.34f);
          carp.lineTo(x + w * 0.72f, y + h * 0.34f);
          carp.lineTo(x + w * 0.84f, y + h * 0.56f);
          carp.close();
          c.drawPath(carp, p);
          c.drawRoundRect(new RectF(x + w * 0.1f, y + h * 0.54f, x + w * 0.9f, y + h * 0.74f), h * 0.08f, h * 0.08f, p);
          p.setColor(0xFF1E1B4B);
          c.drawCircle(x + w * 0.26f, y + h * 0.74f, w * 0.1f, p);
          c.drawCircle(x + w * 0.74f, y + h * 0.74f, w * 0.1f, p);
          break;

        case PHONE:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.1f);
          Path pp = new Path();
          pp.moveTo(x + w * 0.25f, y + h * 0.35f);
          pp.quadTo(x + w * 0.35f, y + h * 0.2f, x + w * 0.5f, y + h * 0.25f);
          pp.lineTo(x + w * 0.4f, y + h * 0.45f);
          pp.lineTo(x + w * 0.55f, y + h * 0.6f);
          pp.lineTo(x + w * 0.75f, y + h * 0.5f);
          pp.quadTo(x + w * 0.8f, y + h * 0.65f, x + w * 0.65f, y + h * 0.75f);
          pp.quadTo(x + w * 0.3f, y + h * 0.7f, x + w * 0.25f, y + h * 0.35f);
          c.drawPath(pp, p);
          break;

        case NAV:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.09f);
          c.drawCircle(x + w * 0.5f, y + h * 0.5f, w * 0.38f, p);
          p.setStyle(Paint.Style.FILL);
          Path np = new Path();
          np.moveTo(x + w * 0.5f, y + h * 0.2f);
          np.lineTo(x + w * 0.66f, y + h * 0.75f);
          np.lineTo(x + w * 0.5f, y + h * 0.62f);
          np.lineTo(x + w * 0.34f, y + h * 0.75f);
          np.close();
          c.drawPath(np, p);
          break;

        case DASHCAM:
          p.setStyle(Paint.Style.FILL);
          c.drawRoundRect(new RectF(x + w * 0.12f, y + h * 0.28f, x + w * 0.68f, y + h * 0.74f), dp(3), dp(3), p);
          Path dpPath = new Path();
          dpPath.moveTo(x + w * 0.68f, y + h * 0.4f);
          dpPath.lineTo(x + w * 0.88f, y + h * 0.28f);
          dpPath.lineTo(x + w * 0.88f, y + h * 0.72f);
          dpPath.lineTo(x + w * 0.68f, y + h * 0.6f);
          dpPath.close();
          c.drawPath(dpPath, p);
          break;

        case MEDIA:
          p.setStyle(Paint.Style.FILL);
          c.drawCircle(x + w * 0.32f, y + h * 0.72f, w * 0.13f, p);
          c.drawCircle(x + w * 0.72f, y + h * 0.62f, w * 0.13f, p);
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.08f);
          c.drawLine(x + w * 0.43f, y + h * 0.72f, x + w * 0.43f, y + h * 0.28f, p);
          c.drawLine(x + w * 0.83f, y + h * 0.62f, x + w * 0.83f, y + h * 0.18f, p);
          p.setStrokeWidth(w * 0.11f);
          c.drawLine(x + w * 0.43f, y + h * 0.24f, x + w * 0.83f, y + h * 0.14f, p);
          break;

        case RADIO:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.09f);
          c.drawLine(x + w * 0.25f, y + h * 0.32f, x + w * 0.75f, y + h * 0.15f, p);
          c.drawRoundRect(new RectF(x + w * 0.12f, y + h * 0.32f, x + w * 0.88f, y + h * 0.82f), dp(3), dp(3), p);
          p.setStyle(Paint.Style.FILL);
          c.drawCircle(x + w * 0.36f, y + h * 0.57f, w * 0.14f, p);
          c.drawRect(x + w * 0.58f, y + h * 0.48f, x + w * 0.78f, y + h * 0.66f, p);
          break;

        case VIDEO:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.09f);
          c.drawRoundRect(new RectF(x + w * 0.12f, y + h * 0.22f, x + w * 0.88f, y + h * 0.78f), dp(3), dp(3), p);
          p.setStyle(Paint.Style.FILL);
          Path vidP = new Path();
          vidP.moveTo(x + w * 0.42f, y + h * 0.36f);
          vidP.lineTo(x + w * 0.65f, y + h * 0.5f);
          vidP.lineTo(x + w * 0.42f, y + h * 0.64f);
          vidP.close();
          c.drawPath(vidP, p);
          break;

        case GEAR:
          float gcx = x + w / 2, gcy = y + h / 2;
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.14f);
          c.drawCircle(gcx, gcy, w * 0.22f, p);
          p.setStrokeWidth(w * 0.1f);
          for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i;
            c.drawLine(gcx + (float) Math.cos(a) * w * 0.22f, gcy + (float) Math.sin(a) * w * 0.22f,
                gcx + (float) Math.cos(a) * w * 0.38f, gcy + (float) Math.sin(a) * w * 0.38f, p);
          }
          break;

        case APPS:
          p.setStyle(Paint.Style.FILL);
          float rad = w * 0.08f;
          for (int rIndex = 0; rIndex < 3; rIndex++) {
            for (int cIndex = 0; cIndex < 3; cIndex++) {
              c.drawCircle(x + w * (0.25f + cIndex * 0.25f), y + h * (0.25f + rIndex * 0.25f), rad, p);
            }
          }
          break;

        case ANDROID_AUTO:
          p.setStyle(Paint.Style.FILL);
          Path aap = new Path();
          aap.moveTo(x + w * 0.5f, y + h * 0.2f);
          aap.lineTo(x + w * 0.78f, y + h * 0.75f);
          aap.lineTo(x + w * 0.5f, y + h * 0.6f);
          aap.lineTo(x + w * 0.22f, y + h * 0.75f);
          aap.close();
          c.drawPath(aap, p);
          break;

        case CARPLAY:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.09f);
          c.drawRoundRect(new RectF(x + w * 0.15f, y + h * 0.22f, x + w * 0.85f, y + h * 0.78f), dp(3), dp(3), p);
          c.drawCircle(x + w * 0.5f, y + h * 0.5f, w * 0.14f, p);
          break;

        case CARBITLINK:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.1f);
          c.drawRoundRect(new RectF(x + w * 0.18f, y + h * 0.32f, x + w * 0.52f, y + h * 0.68f), dp(4), dp(4), p);
          c.drawRoundRect(new RectF(x + w * 0.48f, y + h * 0.32f, x + w * 0.82f, y + h * 0.68f), dp(4), dp(4), p);
          break;

        case CLOSE:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.12f);
          c.drawLine(x + w * 0.25f, y + h * 0.25f, x + w * 0.75f, y + h * 0.75f, p);
          c.drawLine(x + w * 0.75f, y + h * 0.25f, x + w * 0.25f, y + h * 0.75f, p);
          break;

        case POWER:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.12f);
          c.drawArc(new RectF(x + w * 0.2f, y + h * 0.2f, x + w * 0.8f, y + h * 0.8f), -135, 270, false, p);
          c.drawLine(x + w * 0.5f, y + h * 0.14f, x + w * 0.5f, y + h * 0.48f, p);
          break;

        case FAN:
          p.setStyle(Paint.Style.FILL);
          float fcx = x + w / 2, fcy = y + h / 2;
          for (int i = 0; i < 4; i++) {
            c.save();
            c.rotate(i * 90f, fcx, fcy);
            Path fp = new Path();
            fp.moveTo(fcx, fcy);
            fp.quadTo(fcx + w * 0.22f, fcy - h * 0.14f, fcx + w * 0.36f, fcy - h * 0.05f);
            fp.quadTo(fcx + w * 0.2f, fcy + h * 0.12f, fcx, fcy);
            fp.close();
            c.drawPath(fp, p);
            c.restore();
          }
          c.drawCircle(fcx, fcy, w * 0.1f, p);
          break;

        case UPDATE:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.11f);
          RectF arcRect = new RectF(x + w * 0.18f, y + h * 0.18f, x + w * 0.82f, y + h * 0.82f);
          c.drawArc(arcRect, 45, 275, false, p);
          p.setStyle(Paint.Style.FILL);
          float ax = x + w * 0.72f, ay = y + h * 0.32f;
          Path arrow = new Path();
          arrow.moveTo(ax, ay - h * 0.14f);
          arrow.lineTo(ax + w * 0.14f, ay + h * 0.04f);
          arrow.lineTo(ax - w * 0.08f, ay + h * 0.04f);
          arrow.close();
          c.drawPath(arrow, p);
          break;
      }
    }

    @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
    @Override public void setColorFilter(android.graphics.ColorFilter colorFilter) { p.setColorFilter(colorFilter); }
    @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
  }

  /**
   * Transport Controls Vector Glyphs (Prev, Play, Pause, Next)
   */
  public static class BtnGlyph extends Drawable {
    public static final int PREV = 0, PLAY = 1, PAUSE = 2, NEXT = 3;
    final int kind;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BtnGlyph(int k) {
      kind = k;
      p.setColor(Color.WHITE);
    }

    @Override
    public void draw(Canvas c) {
      float w = getBounds().width(), h = getBounds().height();
      float x = getBounds().left, y = getBounds().top;
      p.setStyle(Paint.Style.FILL);

      if (kind == PLAY) {
        Path path = new Path();
        path.moveTo(x + w * 0.34f, y + h * 0.24f);
        path.lineTo(x + w * 0.74f, y + h * 0.5f);
        path.lineTo(x + w * 0.34f, y + h * 0.76f);
        path.close();
        c.drawPath(path, p);
      } else if (kind == PAUSE) {
        c.drawRoundRect(new RectF(x + w * 0.3f, y + h * 0.25f, x + w * 0.44f, y + h * 0.75f), dp(2), dp(2), p);
        c.drawRoundRect(new RectF(x + w * 0.56f, y + h * 0.25f, x + w * 0.7f, y + h * 0.75f), dp(2), dp(2), p);
      } else if (kind == PREV) {
        Path path = new Path();
        path.moveTo(x + w * 0.65f, y + h * 0.26f);
        path.lineTo(x + w * 0.36f, y + h * 0.5f);
        path.lineTo(x + w * 0.65f, y + h * 0.74f);
        path.close();
        c.drawPath(path, p);
        c.drawRect(x + w * 0.24f, y + h * 0.26f, x + w * 0.32f, y + h * 0.74f, p);
      } else if (kind == NEXT) {
        Path path = new Path();
        path.moveTo(x + w * 0.35f, y + h * 0.26f);
        path.lineTo(x + w * 0.64f, y + h * 0.5f);
        path.lineTo(x + w * 0.35f, y + h * 0.74f);
        path.close();
        c.drawPath(path, p);
        c.drawRect(x + w * 0.68f, y + h * 0.26f, x + w * 0.76f, y + h * 0.74f, p);
      }
    }

    @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
    @Override public void setColorFilter(android.graphics.ColorFilter colorFilter) { p.setColorFilter(colorFilter); }
    @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
  }
}
