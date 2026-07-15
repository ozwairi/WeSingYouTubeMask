package com.audiocn.karaoke.bridge;

import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.service.notification.NotificationListenerService;
import java.util.List;

public final class YouTubeController {
    private static final String[] PACKAGES = {"com.android.youtube.premium", "com.android.youtube.music.premium", "com.byd.youtube"};
    private static volatile MediaController controller;
    private YouTubeController() {}

    public static void refresh(Context context, NotificationListenerService listener) {
        try {
            MediaSessionManager manager = (MediaSessionManager) context.getSystemService(Context.MEDIA_SESSION_SERVICE);
            List<MediaController> controllers = manager.getActiveSessions(listener == null ? null : new android.content.ComponentName(context, listener.getClass()));
            for (MediaController c : controllers) {
                for (String pkg : PACKAGES) {
                    if (pkg.equals(c.getPackageName())) {
                        controller = c;
                        BridgeState.youtubePackage = pkg;
                        update(c);
                        c.registerCallback(new MediaController.Callback() {
                            @Override public void onMetadataChanged(MediaMetadata metadata) { update(c); }
                            @Override public void onPlaybackStateChanged(PlaybackState state) { update(c); }
                        });
                        return;
                    }
                }
            }
            BridgeState.youtubePackage = "No active YouTube MediaSession";
        } catch (Throwable t) {
            BridgeState.error = "Session: " + t;
        }
    }

    private static void update(MediaController c) {
        MediaMetadata md = c.getMetadata();
        PlaybackState ps = c.getPlaybackState();
        if (md != null) {
            CharSequence title = md.getDescription().getTitle();
            CharSequence subtitle = md.getDescription().getSubtitle();
            BridgeState.title = title == null ? "—" : title.toString();
            BridgeState.artist = subtitle == null ? "—" : subtitle.toString();
        }
        BridgeState.playback = ps == null ? "Unknown" : String.valueOf(ps.getState());
    }

    public static void play() { if (controller != null) controller.getTransportControls().play(); }
    public static void pause() { if (controller != null) controller.getTransportControls().pause(); }
    public static void next() { if (controller != null) controller.getTransportControls().skipToNext(); }

    public static String findInstalledPackage(android.content.Context context) {
        for (String pkg : new String[]{"com.android.youtube.premium", "com.byd.youtube", "com.android.youtube.music.premium"}) {
            try { context.getPackageManager().getApplicationInfo(pkg, 0); return pkg; }
            catch (Throwable ignored) {}
        }
        return null;
    }
}
