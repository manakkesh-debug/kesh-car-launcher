package io.github.kesh2k.keshcar;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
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
 * True Fullscreen 1920x720 @ 160dpi (Android 9 / SDK 28).
 */
public class Home extends Activity implements LocationListener {

  static final int BG_COLOR = 0xFF0B0E14;
  static final int CARD_BG = 0x38151A28;
  static final int CARD_BORDER = 0x24FFFFFF;
  static final int ACCENT_CYAN = 0xFF06B6D4;
  static final int ACCENT_BLUE = 0xFF38BDF8;
  static final int ACCENT_RED = 0xFFEF4444;
  static final int ACCENT_AMBER = 0xFFF59E0B;
  static final int ACCENT_GREEN = 0xFF10B981;
  static final int TXT_PRIMARY = 0xFFF8FAFC;
  static final int TXT_MUTED = 0x99CBD5E1;

  static float density = 1.0f;

  final Handler ui = new Handler(Looper.getMainLooper());
  SharedPreferences prefs;

  // Root and dialog overlays
  FrameLayout root;
  FrameLayout drawerOverlay;
  FrameLayout volumeOverlay;
  ImageView floatingMicBtn;

  // Top Bar elements
  TextView tvDate, tvTime, tvWifiStatus, tvBtStatus, tvVolStatus, tvBatteryStatus;
  ImageView ivWifi, ivBt, ivVol;

  // Vertical Gear indicator (P R N D)
  TextView gearP, gearR, gearN, gearD;
  String currentGear = "P";
  float currentSpeedKmH = 0f;

  // 3 Vertical Mirroring shortcuts
  View tileAndroidAuto, tileCarPlay, tileCarbitLink;
  TextView tvMirror0, tvMirror1, tvMirror2;
  ImageView ivMirror0, ivMirror1, ivMirror2;

  // Hero Car elements
  ImageView carImg;
  HeroCarView heroCarView;

  // Music Player elements
  VinylDiscView vinylDisc;
  TextView tvSongTitle, tvSongArtist;
  View musicProgress;
  ImageView btnPrev, btnPlay, btnNext;
  MediaSessionManager msm;
  MediaController mediaCtl;
  ComponentName listenerComp;
  boolean isPlaying = false;

  // Odometer elements
  TextView tvTotalDistance, tvTripDistance, tvTopSpeed;
  float totalKm = 12450.0f;
  float tripKm = 0.0f;
  float maxSpeedKm = 0.0f;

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
  Location lastLoc;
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
    totalKm = prefs.getFloat("total_km", 12450.0f);
    tripKm = prefs.getFloat("trip_km", 0.0f);
    maxSpeedKm = prefs.getFloat("max_speed_km", 0.0f);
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
    startLocationUpdates();
    startMediaSessionListener();
    startReceivers();
    updateVolumeDisplay();
    updateClockAndDate();
    updateStatusNetwork();
    updateOdometerViews();
    updateAcUi();
  }

  @Override
  protected void onResume() {
    super.onResume();
    immersive();
    updateVolumeDisplay();
    updateStatusNetwork();
    refreshMediaState();
    updateAcUi();
  }

  @Override
  public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (hasFocus) {
      immersive();
    }
  }

  @Override
  public void onBackPressed() {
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
  // Master Layout Builder (100% Fullscreen, Weighted Distribution)
  // --------------------------------------------------------------------------

  View buildDashboard() {
    root = new FrameLayout(this);
    root.setBackgroundColor(BG_COLOR);

    // Dynamic background subtle ambient glow
    View ambientGlow1 = createGlowView(0x2E06B6D4, dp(600));
    FrameLayout.LayoutParams lpG1 = new FrameLayout.LayoutParams(dp(600), dp(600));
    lpG1.gravity = Gravity.TOP | Gravity.START;
    lpG1.leftMargin = -dp(200);
    lpG1.topMargin = -dp(200);
    root.addView(ambientGlow1, lpG1);

    View ambientGlow2 = createGlowView(0x2238BDF8, dp(600));
    FrameLayout.LayoutParams lpG2 = new FrameLayout.LayoutParams(dp(600), dp(600));
    lpG2.gravity = Gravity.BOTTOM | Gravity.END;
    lpG2.rightMargin = -dp(180);
    lpG2.bottomMargin = -dp(180);
    root.addView(ambientGlow2, lpG2);

    // Main layout container: True Fullscreen (No 72dp padding!)
    LinearLayout main = new LinearLayout(this);
    main.setOrientation(LinearLayout.VERTICAL);
    main.setPadding(dp(12), dp(6), dp(12), dp(6));
    root.addView(main, new FrameLayout.LayoutParams(-1, -1));

    // 1. Top Bar (height: 44dp)
    main.addView(buildTopBar(), new LinearLayout.LayoutParams(-1, dp(44)));

    // 2. Middle Row: Takes 100% remaining height via layout_weight = 1
    LinearLayout middleRow = buildMiddleStageRow();
    LinearLayout.LayoutParams mrLp = new LinearLayout.LayoutParams(-1, 0, 1.0f);
    mrLp.topMargin = dp(6);
    mrLp.bottomMargin = dp(6);
    main.addView(middleRow, mrLp);

    // 3. Bottom Dock Bar (height: 74dp)
    main.addView(buildBottomDockBar(), new LinearLayout.LayoutParams(-1, dp(74)));

    // 4. Floating Circular Mic Button (Draggable, Touch Movable)
    buildFloatingMicButton();

    return root;
  }

  // --------------------------------------------------------------------------
  // 1. Top Bar
  // --------------------------------------------------------------------------

  View buildTopBar() {
    LinearLayout top = new LinearLayout(this);
    top.setOrientation(LinearLayout.HORIZONTAL);
    top.setGravity(Gravity.CENTER_VERTICAL);

    // Left: BAIC CONNECT + Battery Status
    LinearLayout leftBox = new LinearLayout(this);
    leftBox.setGravity(Gravity.CENTER_VERTICAL);

    TextView baicTxt = text(17, ACCENT_RED, "sans-serif-black");
    baicTxt.setText("BAIC ");
    leftBox.addView(baicTxt);

    TextView connectTxt = text(17, ACCENT_BLUE, "sans-serif-black");
    connectTxt.setText("CONNECT");
    connectTxt.setLetterSpacing(0.08f);
    leftBox.addView(connectTxt);

    // Battery / System Voltage Capsule
    LinearLayout battCapsule = glassCapsule(dp(14));
    battCapsule.setPadding(dp(10), dp(3), dp(10), dp(3));
    LinearLayout.LayoutParams bcp = new LinearLayout.LayoutParams(-2, -2);
    bcp.leftMargin = dp(14);
    battCapsule.setLayoutParams(bcp);

    ImageView ivBatt = new ImageView(this);
    ivBatt.setImageDrawable(new Glyph(Glyph.BATTERY, 0xFF38BDF8));
    battCapsule.addView(ivBatt, new LinearLayout.LayoutParams(dp(16), dp(16)));

    tvBatteryStatus = text(12, TXT_PRIMARY, "sans-serif-medium");
    tvBatteryStatus.setText("14.2 V");
    tvBatteryStatus.setPadding(dp(6), 0, 0, 0);
    battCapsule.addView(tvBatteryStatus);
    leftBox.addView(battCapsule);

    top.addView(leftBox, new LinearLayout.LayoutParams(dp(440), -1));

    // Center: Date & Time
    LinearLayout centerBox = new LinearLayout(this);
    centerBox.setOrientation(LinearLayout.VERTICAL);
    centerBox.setGravity(Gravity.CENTER);

    tvDate = text(12, TXT_MUTED, "sans-serif");
    tvDate.setGravity(Gravity.CENTER);
    centerBox.addView(tvDate);

    tvTime = text(20, TXT_PRIMARY, "sans-serif-medium");
    tvTime.setGravity(Gravity.CENTER);
    centerBox.addView(tvTime);

    LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -1, 1);
    top.addView(centerBox, cp);

    // Right: Status Badges (Wi-Fi, Bluetooth, Volume)
    LinearLayout rightBox = new LinearLayout(this);
    rightBox.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);

    // Wi-Fi Pill
    LinearLayout wifiPill = glassCapsule(dp(14));
    wifiPill.setPadding(dp(10), dp(5), dp(12), dp(5));
    ivWifi = new ImageView(this);
    ivWifi.setImageDrawable(new Glyph(Glyph.WIFI, ACCENT_CYAN));
    wifiPill.addView(ivWifi, new LinearLayout.LayoutParams(dp(18), dp(18)));
    tvWifiStatus = text(12, TXT_PRIMARY, "sans-serif-medium");
    tvWifiStatus.setText("Wi-Fi");
    tvWifiStatus.setPadding(dp(6), 0, 0, 0);
    wifiPill.addView(tvWifiStatus);
    wifiPill.setOnClickListener(v -> start(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)));
    press(wifiPill);
    rightBox.addView(wifiPill);

    // Bluetooth Pill
    LinearLayout btPill = glassCapsule(dp(14));
    btPill.setPadding(dp(10), dp(5), dp(12), dp(5));
    LinearLayout.LayoutParams btlp = new LinearLayout.LayoutParams(-2, -2);
    btlp.leftMargin = dp(10);
    btPill.setLayoutParams(btlp);
    ivBt = new ImageView(this);
    ivBt.setImageDrawable(new Glyph(Glyph.BT, ACCENT_BLUE));
    btPill.addView(ivBt, new LinearLayout.LayoutParams(dp(18), dp(18)));
    tvBtStatus = text(12, TXT_PRIMARY, "sans-serif-medium");
    tvBtStatus.setText("Bluetooth");
    tvBtStatus.setPadding(dp(6), 0, 0, 0);
    btPill.addView(tvBtStatus);
    btPill.setOnClickListener(v -> {
      if (!open("com.jancar.bluetooth", "com.jancar.bluetooth.activity.MainActivity"))
        start(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
    });
    press(btPill);
    rightBox.addView(btPill);

    // Volume Pill
    LinearLayout volPill = glassCapsule(dp(14));
    volPill.setPadding(dp(10), dp(5), dp(12), dp(5));
    LinearLayout.LayoutParams volp = new LinearLayout.LayoutParams(-2, -2);
    volp.leftMargin = dp(10);
    volPill.setLayoutParams(volp);
    ivVol = new ImageView(this);
    ivVol.setImageDrawable(new Glyph(Glyph.VOL, 0xFFF59E0B));
    volPill.addView(ivVol, new LinearLayout.LayoutParams(dp(18), dp(18)));
    tvVolStatus = text(12, TXT_PRIMARY, "sans-serif-medium");
    tvVolStatus.setText("Vol");
    tvVolStatus.setPadding(dp(6), 0, 0, 0);
    volPill.addView(tvVolStatus);
    volPill.setOnClickListener(v -> showVolumeDialog());
    press(volPill);
    rightBox.addView(volPill);

    top.addView(rightBox, new LinearLayout.LayoutParams(dp(440), -1));
    return top;
  }

  // --------------------------------------------------------------------------
  // 2. Middle Row: Left Column (PRND + 3 Mirrors), Center (Car + Music), Right (Odometer)
  // --------------------------------------------------------------------------

  LinearLayout buildMiddleStageRow() {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);

    // Left Column: PRND bar + 3 Mirroring shortcuts (width: 190dp)
    LinearLayout leftCol = buildLeftControlsColumn();
    row.addView(leftCol, new LinearLayout.LayoutParams(dp(190), -1));

    // Center Column: Expanded Hero Car Card (top) + Music Player Card (bottom)
    LinearLayout centerCol = buildCenterStageColumn();
    LinearLayout.LayoutParams ccp = new LinearLayout.LayoutParams(0, -1, 1.0f);
    ccp.leftMargin = dp(10);
    ccp.rightMargin = dp(10);
    row.addView(centerCol, ccp);

    // Right Column: Odometer Card (width: 420dp)
    View odoCard = buildOdometerCard();
    row.addView(odoCard, new LinearLayout.LayoutParams(dp(420), -1));

    return row;
  }

  LinearLayout buildLeftControlsColumn() {
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.HORIZONTAL);

    // Slim vertical PRND bar (width: 42dp)
    LinearLayout prndBar = createGlassCard(dp(14));
    prndBar.setOrientation(LinearLayout.VERTICAL);
    prndBar.setGravity(Gravity.CENTER_HORIZONTAL);
    prndBar.setPadding(dp(4), dp(8), dp(4), dp(8));

    gearP = createGearBadge("P");
    gearR = createGearBadge("R");
    gearN = createGearBadge("N");
    gearD = createGearBadge("D");

    prndBar.addView(gearP, new LinearLayout.LayoutParams(dp(34), 0, 1.0f));
    prndBar.addView(gearR, new LinearLayout.LayoutParams(dp(34), 0, 1.0f));
    prndBar.addView(gearN, new LinearLayout.LayoutParams(dp(34), 0, 1.0f));
    prndBar.addView(gearD, new LinearLayout.LayoutParams(dp(34), 0, 1.0f));

    gearP.setOnClickListener(v -> setGear("P"));
    gearR.setOnClickListener(v -> setGear("R"));
    gearN.setOnClickListener(v -> setGear("N"));
    gearD.setOnClickListener(v -> setGear("D"));

    col.addView(prndBar, new LinearLayout.LayoutParams(dp(42), -1));

    // 3 Mirroring shortcuts vertical column beside PRND (width: 0, weight: 1)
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
    TextView v = text(13, TXT_PRIMARY, "sans-serif-black");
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
      gd.setColor(0x20FFFFFF);
      tv.setTextColor(0x80FFFFFF);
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
    c.addView(iv, new LinearLayout.LayoutParams(dp(46), dp(46)));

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

  LinearLayout buildCenterStageColumn() {
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);

    // Expanded Hero Car Card (takes weight = 1)
    View carCard = buildHeroCarCard();
    col.addView(carCard, new LinearLayout.LayoutParams(-1, 0, 1.0f));

    // Music Player Card (height: 132dp)
    View musicCard = buildMusicPlayerCard();
    LinearLayout.LayoutParams mclp = new LinearLayout.LayoutParams(-1, dp(132));
    mclp.topMargin = dp(8);
    col.addView(musicCard, mclp);

    return col;
  }

  View buildHeroCarCard() {
    heroCarView = new HeroCarView(this);
    heroCarView.setClipChildren(false);

    carImg = new ImageView(this);
    carImg.setImageResource(R.drawable.beijing_u5_plus);
    carImg.setAdjustViewBounds(true);
    carImg.setScaleType(ImageView.ScaleType.FIT_CENTER);

    FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER);
    clp.topMargin = dp(20);
    clp.bottomMargin = dp(6);
    clp.leftMargin = dp(24);
    clp.rightMargin = dp(24);
    heroCarView.addView(carImg, clp);

    LinearLayout header = new LinearLayout(this);
    header.setOrientation(LinearLayout.VERTICAL);
    header.setGravity(Gravity.CENTER);
    FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    hlp.topMargin = dp(12);
    heroCarView.addView(header, hlp);

    TextView title = text(13, TXT_PRIMARY, "sans-serif-black");
    title.setText("BEIJING U5 PLUS");
    title.setLetterSpacing(0.16f);
    title.setGravity(Gravity.CENTER);
    header.addView(title);

    TextView sub = text(11, ACCENT_BLUE, "sans-serif-medium");
    sub.setText("BAIC MOTOR · 1.5L CVT");
    sub.setLetterSpacing(0.08f);
    sub.setGravity(Gravity.CENTER);
    header.addView(sub);

    return heroCarView;
  }

  View buildMusicPlayerCard() {
    LinearLayout card = createGlassCard(dp(16));
    card.setOrientation(LinearLayout.HORIZONTAL);
    card.setGravity(Gravity.CENTER_VERTICAL);
    card.setPadding(dp(16), dp(10), dp(16), dp(10));

    vinylDisc = new VinylDiscView(this);
    card.addView(vinylDisc, new LinearLayout.LayoutParams(dp(76), dp(76)));

    LinearLayout rightCol = new LinearLayout(this);
    rightCol.setOrientation(LinearLayout.VERTICAL);
    rightCol.setPadding(dp(16), 0, 0, 0);

    tvSongTitle = text(15, TXT_PRIMARY, "sans-serif-medium");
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

    LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, dp(4));
    tp.topMargin = dp(8);
    tp.bottomMargin = dp(6);
    rightCol.addView(track, tp);

    LinearLayout ctrls = new LinearLayout(this);
    ctrls.setOrientation(LinearLayout.HORIZONTAL);
    ctrls.setGravity(Gravity.CENTER_VERTICAL);

    btnPrev = new ImageView(this);
    btnPrev.setImageDrawable(new BtnGlyph(BtnGlyph.PREV));
    btnPrev.setPadding(dp(6), dp(6), dp(6), dp(6));
    btnPrev.setOnClickListener(v -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS));
    ctrls.addView(btnPrev, new LinearLayout.LayoutParams(dp(36), dp(36)));

    btnPlay = new ImageView(this);
    GradientDrawable pbg = new GradientDrawable();
    pbg.setShape(GradientDrawable.OVAL);
    pbg.setColor(ACCENT_CYAN);
    btnPlay.setBackground(pbg);
    btnPlay.setImageDrawable(new BtnGlyph(BtnGlyph.PLAY));
    btnPlay.setPadding(dp(9), dp(9), dp(9), dp(9));
    btnPlay.setOnClickListener(v -> togglePlayPause());
    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(40), dp(40));
    bp.leftMargin = dp(14);
    bp.rightMargin = dp(14);
    ctrls.addView(btnPlay, bp);

    btnNext = new ImageView(this);
    btnNext.setImageDrawable(new BtnGlyph(BtnGlyph.NEXT));
    btnNext.setPadding(dp(6), dp(6), dp(6), dp(6));
    btnNext.setOnClickListener(v -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT));
    ctrls.addView(btnNext, new LinearLayout.LayoutParams(dp(36), dp(36)));

    rightCol.addView(ctrls);
    card.addView(rightCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

    card.setOnClickListener(v -> openMusicApp());
    press(card);
    return card;
  }

  View buildOdometerCard() {
    LinearLayout card = createGlassCard(dp(20));
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(dp(20), dp(16), dp(20), dp(16));
    card.setGravity(Gravity.CENTER_VERTICAL);

    // 1. Total Distance
    LinearLayout r1 = buildOdoRow(Glyph.ROAD, getString(R.string.total_distance));
    tvTotalDistance = (TextView) r1.getTag();
    card.addView(r1, new LinearLayout.LayoutParams(-1, 0, 1.0f));

    card.addView(createHorizontalDivider());

    // 2. Trip Distance
    LinearLayout r2 = buildOdoRow(Glyph.FLAG, getString(R.string.trip_distance));
    tvTripDistance = (TextView) r2.getTag();
    r2.setOnLongClickListener(v -> {
      resetTripStats();
      return true;
    });
    card.addView(r2, new LinearLayout.LayoutParams(-1, 0, 1.0f));

    card.addView(createHorizontalDivider());

    // 3. Top Speed
    LinearLayout r3 = buildOdoRow(Glyph.SPEED, getString(R.string.top_speed));
    tvTopSpeed = (TextView) r3.getTag();
    card.addView(r3, new LinearLayout.LayoutParams(-1, 0, 1.0f));

    return card;
  }

  LinearLayout buildOdoRow(int glyphKind, String label) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);

    ImageView iv = new ImageView(this);
    GradientDrawable bg = new GradientDrawable();
    bg.setShape(GradientDrawable.OVAL);
    bg.setColor(0x2206B6D4);
    iv.setBackground(bg);
    iv.setImageDrawable(new Glyph(glyphKind, ACCENT_CYAN));
    iv.setPadding(dp(11), dp(11), dp(11), dp(11));
    row.addView(iv, new LinearLayout.LayoutParams(dp(44), dp(44)));

    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(dp(16), 0, 0, 0);

    TextView lbl = text(11, TXT_MUTED, "sans-serif-medium");
    lbl.setText(label);
    lbl.setLetterSpacing(0.08f);
    col.addView(lbl);

    TextView val = text(18, TXT_PRIMARY, "sans-serif-black");
    val.setText("--");
    col.addView(val);

    row.addView(col, new LinearLayout.LayoutParams(-1, -2));
    row.setTag(val);
    return row;
  }

  View createHorizontalDivider() {
    View div = new View(this);
    div.setBackgroundColor(0x18FFFFFF);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(1));
    lp.topMargin = dp(6);
    lp.bottomMargin = dp(6);
    div.setLayoutParams(lp);
    return div;
  }

  // --------------------------------------------------------------------------
  // 3. Floating Circular Mic Button (Draggable, Touch Movable)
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

      @Override
      public boolean onTouch(View view, MotionEvent event) {
        switch (event.getAction()) {
          case MotionEvent.ACTION_DOWN:
            dX = view.getX() - event.getRawX();
            dY = view.getY() - event.getRawY();
            startX = view.getX();
            startY = view.getY();
            startTime = System.currentTimeMillis();
            view.setAlpha(0.7f);
            return true;

          case MotionEvent.ACTION_MOVE:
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
            view.setAlpha(1.0f);
            float dist = (float) Math.hypot(view.getX() - startX, view.getY() - startY);
            if (dist < dp(10) && (System.currentTimeMillis() - startTime) < 400) {
              launchVoiceAssistant();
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
      float defY = root.getHeight() - dp(140);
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
      if (slot == 9) {
        openFullAppDrawer();
      } else {
        launchDockSlot(slot);
      }
    });

    if (slot != 9) {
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
    ubg.setColor(0x2806B6D4);
    ubg.setStroke(dp(1), 0x5006B6D4);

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
    bg.setColor(0x33FFFFFF);
    bg.setCornerRadius(dp(8));
    btn.setBackground(bg);
    btn.setLayoutParams(new LinearLayout.LayoutParams(dp(28), dp(28)));
    btn.setOnClickListener(action);
    press(btn);
    return btn;
  }

  View createAcSeparator() {
    View sep = new View(this);
    sep.setBackgroundColor(0x30FFFFFF);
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
    sendAcTemp(acTemp);
    updateAcUi();
  }

  void adjustAcFan(int delta) {
    if (!acPower) {
      acPower = true;
      sendAcPower(true);
    }
    acFan = Math.max(1, Math.min(7, acFan + delta));
    sendAcFan(acFan);
    updateAcUi();
  }

  void sendAcPower(boolean on) {
    prefs.edit().putBoolean("ac_power", on).apply();
    // Hook ready for qg.canbus commands
  }

  void sendAcTemp(float temp) {
    prefs.edit().putFloat("ac_temp", temp).apply();
    // Hook ready for qg.canbus commands
  }

  void sendAcFan(int fan) {
    prefs.edit().putInt("ac_fan", fan).apply();
    // Hook ready for qg.canbus commands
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

  void launchVoiceAssistant() {
    try {
      Intent i = new Intent(Intent.ACTION_VOICE_COMMAND);
      i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      startActivity(i);
    } catch (Exception e1) {
      try {
        Intent i2 = new Intent(RecognizerIntent.ACTION_WEB_SEARCH);
        i2.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i2);
      } catch (Exception e2) {
        try {
          Intent i3 = new Intent("android.intent.action.VOICE_ASSIST");
          i3.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
          startActivity(i3);
        } catch (Exception e3) {
          Toast.makeText(this, getString(R.string.car_app_not_found, getString(R.string.voice_assistant)), Toast.LENGTH_SHORT).show();
        }
      }
    }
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
  // GPS Location & Odometer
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

    if (spd > maxSpeedKm) {
      maxSpeedKm = spd;
      prefs.edit().putFloat("max_speed_km", maxSpeedKm).apply();
    }

    if (lastLoc != null) {
      float meters = lastLoc.distanceTo(loc);
      if (meters > 2 && meters < 1000) {
        float km = meters / 1000f;
        tripKm += km;
        totalKm += km;
        prefs.edit().putFloat("trip_km", tripKm).putFloat("total_km", totalKm).apply();
      }
    }
    lastLoc = loc;

    currentGear = currentSpeedKmH > 0 ? "D" : "P";
    updateGearIndicator();
    updateOdometerViews();
  }

  @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
  @Override public void onProviderEnabled(String provider) {}
  @Override public void onProviderDisabled(String provider) {}

  void updateOdometerViews() {
    if (tvTotalDistance != null) {
      tvTotalDistance.setText(String.format(Locale.US, "%,.1f KM", totalKm));
    }
    if (tvTripDistance != null) {
      tvTripDistance.setText(String.format(Locale.US, "%.1f KM", tripKm));
    }
    if (tvTopSpeed != null) {
      tvTopSpeed.setText(String.format(Locale.US, "%d KM/H", Math.round(maxSpeedKm)));
    }
  }

  void resetTripStats() {
    new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
        .setTitle(R.string.reset_trip)
        .setMessage(R.string.trip_distance)
        .setPositiveButton(R.string.save, (dialog, which) -> {
          tripKm = 0.0f;
          maxSpeedKm = 0.0f;
          prefs.edit().putFloat("trip_km", 0f).putFloat("max_speed_km", 0f).apply();
          updateOdometerViews();
        })
        .setNegativeButton(R.string.cancel, null)
        .show();
  }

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
    head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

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
        bg.setColor(0x22FFFFFF);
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
  // UI Helpers (Glass Cards, Typography, dp converter)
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
    gd.setColor(0x25FFFFFF);
    gd.setCornerRadius(cornerRadiusPx);
    gd.setStroke(dp(1), 0x22FFFFFF);
    c.setBackground(gd);
    return c;
  }

  TextView text(int sp, int color, String font) {
    TextView t = new TextView(this);
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
    t.setTextColor(color);
    t.setTypeface(Typeface.create(font, Typeface.NORMAL));
    t.setIncludeFontPadding(false);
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

  View createGlowView(int color, int sizePx) {
    View v = new View(this);
    GradientDrawable gd = new GradientDrawable();
    gd.setShape(GradientDrawable.OVAL);
    gd.setGradientType(GradientDrawable.RADIAL_GRADIENT);
    gd.setGradientRadius(sizePx / 2f);
    gd.setColors(new int[]{color, 0x00000000});
    v.setBackground(gd);
    return v;
  }

  // --------------------------------------------------------------------------
  // Custom Views
  // --------------------------------------------------------------------------

  /**
   * Hero Car Banner View: Night city gradient background + Headlight glow effect
   */
  public class HeroCarView extends FrameLayout {
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint beamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public HeroCarView(Context context) {
      super(context);
      setWillNotDraw(false);
      GradientDrawable gd = new GradientDrawable();
      gd.setCornerRadius(dp(20));
      gd.setColor(CARD_BG);
      gd.setStroke(dp(1), CARD_BORDER);
      setBackground(gd);
    }

    @Override
    protected void onDraw(Canvas c) {
      super.onDraw(c);
      float w = getWidth(), h = getHeight();
      if (w <= 0 || h <= 0) return;

      bgPaint.setShader(new LinearGradient(0, 0, 0, h,
          new int[]{0x4010172A, 0x1A090D18, 0x50090D18}, null, Shader.TileMode.CLAMP));
      c.drawRect(0, 0, w, h, bgPaint);

      float beamX = w * 0.76f;
      float beamY = h * 0.62f;
      beamPaint.setShader(new RadialGradient(beamX, beamY, w * 0.35f,
          new int[]{0x4538BDF8, 0x1A06B6D4, 0x00000000}, null, Shader.TileMode.CLAMP));
      c.drawCircle(beamX, beamY, w * 0.35f, beamPaint);
    }
  }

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
      p.setColor(0x18FFFFFF);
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
        CARBITLINK = 20, CLOSE = 21, POWER = 22, FAN = 23;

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

        case ROAD:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.09f);
          c.drawLine(x + w * 0.25f, y + h * 0.82f, x + w * 0.42f, y + h * 0.18f, p);
          c.drawLine(x + w * 0.75f, y + h * 0.82f, x + w * 0.58f, y + h * 0.18f, p);
          p.setStrokeWidth(w * 0.06f);
          c.drawLine(x + w * 0.5f, y + h * 0.3f, x + w * 0.5f, y + h * 0.42f, p);
          c.drawLine(x + w * 0.5f, y + h * 0.56f, x + w * 0.5f, y + h * 0.75f, p);
          break;

        case FLAG:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.09f);
          c.drawLine(x + w * 0.25f, y + h * 0.15f, x + w * 0.25f, y + h * 0.85f, p);
          p.setStyle(Paint.Style.FILL);
          Path flg = new Path();
          flg.moveTo(x + w * 0.25f, y + h * 0.18f);
          flg.lineTo(x + w * 0.75f, y + h * 0.36f);
          flg.lineTo(x + w * 0.25f, y + h * 0.54f);
          flg.close();
          c.drawPath(flg, p);
          break;

        case SPEED:
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(w * 0.09f);
          c.drawArc(new RectF(x + w * 0.15f, y + h * 0.15f, x + w * 0.85f, y + h * 0.85f), 140, 260, false, p);
          c.drawLine(x + w * 0.5f, y + h * 0.5f, x + w * 0.72f, y + h * 0.32f, p);
          p.setStyle(Paint.Style.FILL);
          c.drawCircle(x + w * 0.5f, y + h * 0.5f, w * 0.08f, p);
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
