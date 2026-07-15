package com.audiocn.karaoke.bridge;

public final class BridgeState {
    public static volatile String youtubePackage = "Not detected";
    public static volatile String title = "—";
    public static volatile String artist = "—";
    public static volatile String playback = "Unknown";
    public static volatile String miniKaraoke = "Not connected";
    public static volatile String karaokeMode = "Not started";
    public static volatile String startCallback = "None";
    public static volatile String captureTarget = "All USAGE_MEDIA";
    public static volatile String capture = "STOPPED";
    public static volatile long capturedBytes = 0;
    public static volatile long sentBytes = 0;
    public static volatile int captureLevel = 0;
    public static volatile int lastSendResult = 0;
    public static volatile String lastCommand = "None";
    public static volatile String error = "None";
    private BridgeState() {}
}
