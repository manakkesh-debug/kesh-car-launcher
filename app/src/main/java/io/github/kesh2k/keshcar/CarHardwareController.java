package io.github.kesh2k.keshcar;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Hardware CANBUS Controller for Beijing U5 Plus.
 * Executes direct hardware service calls via root (su -c) on background threads.
 */
public class CarHardwareController {

  public static final String TAG = "CarControl";

  // Base service command prefix
  private static final String SERVICE_CALL_PREFIX = "/system/bin/service call qg.canbus ";

  // 1. Sunroof Commands
  public static final String CMD_SUNROOF_OPEN = SERVICE_CALL_PREFIX + "60 i32 1 i32 4 i32 5 i32 2";
  public static final String CMD_SUNROOF_CLOSE = SERVICE_CALL_PREFIX + "60 i32 1 i32 4 i32 5 i32 1";

  // 2. Windows Commands (Open: i32 1 / Close: i32 0)
  public static final String CMD_WINDOW_DRIVER_OPEN = SERVICE_CALL_PREFIX + "60 i32 1 i32 0 i32 1 i32 1";
  public static final String CMD_WINDOW_DRIVER_CLOSE = SERVICE_CALL_PREFIX + "60 i32 1 i32 0 i32 1 i32 0";

  public static final String CMD_WINDOW_PASSENGER_OPEN = SERVICE_CALL_PREFIX + "60 i32 1 i32 1 i32 2 i32 1";
  public static final String CMD_WINDOW_PASSENGER_CLOSE = SERVICE_CALL_PREFIX + "60 i32 1 i32 1 i32 2 i32 0";

  public static final String CMD_WINDOW_REAR_LEFT_OPEN = SERVICE_CALL_PREFIX + "60 i32 1 i32 2 i32 3 i32 1";
  public static final String CMD_WINDOW_REAR_LEFT_CLOSE = SERVICE_CALL_PREFIX + "60 i32 1 i32 2 i32 3 i32 0";

  public static final String CMD_WINDOW_REAR_RIGHT_OPEN = SERVICE_CALL_PREFIX + "60 i32 1 i32 3 i32 4 i32 1";
  public static final String CMD_WINDOW_REAR_RIGHT_CLOSE = SERVICE_CALL_PREFIX + "60 i32 1 i32 3 i32 4 i32 0";

  // 3. Doors & Wipers
  public static final String CMD_DOORS_LOCK = SERVICE_CALL_PREFIX + "60 i32 1 i32 8 i32 9 i32 1";
  public static final String CMD_DOORS_UNLOCK = SERVICE_CALL_PREFIX + "60 i32 1 i32 8 i32 9 i32 0";

  public static final String CMD_WIPERS_START = SERVICE_CALL_PREFIX + "60 i32 1 i32 6 i32 7 i32 1";
  public static final String CMD_WIPERS_STOP = SERVICE_CALL_PREFIX + "60 i32 1 i32 6 i32 7 i32 0";

  // 4. Air Conditioning (service call qg.canbus 31 ...)
  public static final String CMD_AC_ON = SERVICE_CALL_PREFIX + "31 i32 1 i32 4 i32 5 i32 1";
  public static final String CMD_AC_POWER = SERVICE_CALL_PREFIX + "31 i32 1 i32 0 i32 1 i32 0";

  public static final String CMD_AC_TEMP_UP = SERVICE_CALL_PREFIX + "31 i32 1 i32 13 i32 14 i32 1";
  public static final String CMD_AC_TEMP_DOWN = SERVICE_CALL_PREFIX + "31 i32 1 i32 14 i32 15 i32 1";

  public static final String CMD_AC_FAN_UP = SERVICE_CALL_PREFIX + "31 i32 1 i32 15 i32 16 i32 1";
  public static final String CMD_AC_FAN_DOWN = SERVICE_CALL_PREFIX + "31 i32 1 i32 16 i32 17 i32 1";

  public static final String CMD_AC_MAX_COLD = SERVICE_CALL_PREFIX + "31 i32 1 i32 7 i32 8 i32 16";
  public static final String CMD_AC_MAX_FAN = SERVICE_CALL_PREFIX + "31 i32 1 i32 4 i32 5 i32 8";

  public static final String CMD_AC_DEFROST_ON = SERVICE_CALL_PREFIX + "31 i32 1 i32 8 i32 9 i32 1";
  public static final String CMD_AC_DEFROST_OFF = SERVICE_CALL_PREFIX + "31 i32 1 i32 8 i32 9 i32 0";

  public static final String CMD_AC_RECIRC_ON = SERVICE_CALL_PREFIX + "31 i32 1 i32 10 i32 11 i32 1";
  public static final String CMD_AC_RECIRC_OFF = SERVICE_CALL_PREFIX + "31 i32 1 i32 10 i32 11 i32 2";

  private static final ExecutorService executor = Executors.newSingleThreadExecutor();
  private static final Handler mainHandler = new Handler(Looper.getMainLooper());

  public interface CommandCallback {
    void onResult(boolean success, String message);
  }

  // --------------------------------------------------------------------------
  // Core Execution Methods
  // --------------------------------------------------------------------------

  public static void executeCommand(final String cmd) {
    executeCommand(cmd, null);
  }

  public static void executeCommand(final String cmd, final CommandCallback callback) {
    executor.execute(() -> {
      Log.d(TAG, "Executing: " + cmd);
      Process process = null;
      BufferedReader reader = null;
      try {
        process = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
        reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
          sb.append(line).append("\n");
        }
        int exitCode = process.waitFor();
        String result = sb.toString().trim();
        boolean success = (exitCode == 0);

        if (success) {
          Log.i(TAG, "Success (exit " + exitCode + "): " + result);
        } else {
          Log.w(TAG, "Exit code " + exitCode + ": " + result);
        }

        if (callback != null) {
          mainHandler.post(() -> callback.onResult(success, result));
        }
      } catch (Exception e) {
        Log.e(TAG, "Execution failed for [" + cmd + "]: " + e.getMessage(), e);
        if (callback != null) {
          mainHandler.post(() -> callback.onResult(false, e.getMessage()));
        }
      } finally {
        if (reader != null) {
          try { reader.close(); } catch (Exception ignored) {}
        }
        if (process != null) {
          process.destroy();
        }
      }
    });
  }

  private static boolean executeCommandSync(String cmd) {
    Log.d(TAG, "Executing sync: " + cmd);
    Process process = null;
    try {
      process = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
      int exitCode = process.waitFor();
      Log.i(TAG, "Sync result (exit " + exitCode + ")");
      return exitCode == 0;
    } catch (Exception e) {
      Log.e(TAG, "Sync execution failed for [" + cmd + "]: " + e.getMessage(), e);
      return false;
    } finally {
      if (process != null) {
        process.destroy();
      }
    }
  }

  // --------------------------------------------------------------------------
  // Sunroof Control
  // --------------------------------------------------------------------------

  public static void openSunroof() {
    executeCommand(CMD_SUNROOF_OPEN);
  }

  public static void closeSunroof() {
    executeCommand(CMD_SUNROOF_CLOSE);
  }

  // --------------------------------------------------------------------------
  // Individual Windows Control
  // --------------------------------------------------------------------------

  public static void openDriverWindow() {
    executeCommand(CMD_WINDOW_DRIVER_OPEN);
  }

  public static void closeDriverWindow() {
    executeCommand(CMD_WINDOW_DRIVER_CLOSE);
  }

  public static void openPassengerWindow() {
    executeCommand(CMD_WINDOW_PASSENGER_OPEN);
  }

  public static void closePassengerWindow() {
    executeCommand(CMD_WINDOW_PASSENGER_CLOSE);
  }

  public static void openRearLeftWindow() {
    executeCommand(CMD_WINDOW_REAR_LEFT_OPEN);
  }

  public static void closeRearLeftWindow() {
    executeCommand(CMD_WINDOW_REAR_LEFT_CLOSE);
  }

  public static void openRearRightWindow() {
    executeCommand(CMD_WINDOW_REAR_RIGHT_OPEN);
  }

  public static void closeRearRightWindow() {
    executeCommand(CMD_WINDOW_REAR_RIGHT_CLOSE);
  }

  // --------------------------------------------------------------------------
  // Sequential Multi-Window Control (300ms Delay to protect CANBUS)
  // --------------------------------------------------------------------------

  public static void openAllWindows() {
    openAllWindows(null);
  }

  public static void openAllWindows(final CommandCallback callback) {
    executor.execute(() -> {
      Log.i(TAG, "Executing openAllWindows with 300ms sequential delay");
      String[] cmds = {
          CMD_WINDOW_DRIVER_OPEN,
          CMD_WINDOW_PASSENGER_OPEN,
          CMD_WINDOW_REAR_LEFT_OPEN,
          CMD_WINDOW_REAR_RIGHT_OPEN
      };
      boolean allOk = true;
      for (int i = 0; i < cmds.length; i++) {
        boolean ok = executeCommandSync(cmds[i]);
        if (!ok) allOk = false;
        if (i < cmds.length - 1) {
          try {
            Thread.sleep(300);
          } catch (InterruptedException ignored) {}
        }
      }
      final boolean finalOk = allOk;
      if (callback != null) {
        mainHandler.post(() -> callback.onResult(finalOk, finalOk ? "All windows opened" : "Partial failure"));
      }
    });
  }

  public static void closeAllWindows() {
    closeAllWindows(null);
  }

  public static void closeAllWindows(final CommandCallback callback) {
    executor.execute(() -> {
      Log.i(TAG, "Executing closeAllWindows with 300ms sequential delay");
      String[] cmds = {
          CMD_WINDOW_DRIVER_CLOSE,
          CMD_WINDOW_PASSENGER_CLOSE,
          CMD_WINDOW_REAR_LEFT_CLOSE,
          CMD_WINDOW_REAR_RIGHT_CLOSE
      };
      boolean allOk = true;
      for (int i = 0; i < cmds.length; i++) {
        boolean ok = executeCommandSync(cmds[i]);
        if (!ok) allOk = false;
        if (i < cmds.length - 1) {
          try {
            Thread.sleep(300);
          } catch (InterruptedException ignored) {}
        }
      }
      final boolean finalOk = allOk;
      if (callback != null) {
        mainHandler.post(() -> callback.onResult(finalOk, finalOk ? "All windows closed" : "Partial failure"));
      }
    });
  }

  // --------------------------------------------------------------------------
  // Doors & Wipers
  // --------------------------------------------------------------------------

  public static void lockDoors() {
    executeCommand(CMD_DOORS_LOCK);
  }

  public static void unlockDoors() {
    executeCommand(CMD_DOORS_UNLOCK);
  }

  public static void startWipers() {
    executeCommand(CMD_WIPERS_START);
  }

  public static void stopWipers() {
    executeCommand(CMD_WIPERS_STOP);
  }

  // --------------------------------------------------------------------------
  // Air Conditioning (AC)
  // --------------------------------------------------------------------------

  public static void acOn() {
    executeCommand(CMD_AC_ON);
  }

  public static void acPower() {
    executeCommand(CMD_AC_POWER);
  }

  public static void acTempUp() {
    executeCommand(CMD_AC_TEMP_UP);
  }

  public static void acTempDown() {
    executeCommand(CMD_AC_TEMP_DOWN);
  }

  public static void acFanUp() {
    executeCommand(CMD_AC_FAN_UP);
  }

  public static void acFanDown() {
    executeCommand(CMD_AC_FAN_DOWN);
  }

  public static void acMaxCold() {
    executeCommand(CMD_AC_MAX_COLD);
  }

  public static void acMaxFan() {
    executeCommand(CMD_AC_MAX_FAN);
  }

  public static void acDefrostOn() {
    executeCommand(CMD_AC_DEFROST_ON);
  }

  public static void acDefrostOff() {
    executeCommand(CMD_AC_DEFROST_OFF);
  }

  public static void acRecirculationOn() {
    executeCommand(CMD_AC_RECIRC_ON);
  }

  public static void acRecirculationOff() {
    executeCommand(CMD_AC_RECIRC_OFF);
  }
}
