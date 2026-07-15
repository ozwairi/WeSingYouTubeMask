package com.audiocn.karaoke;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.audiocn.karaoke.bridge.BridgeState;
import com.audiocn.karaoke.bridge.MiniKaraokeConnector;
import com.audiocn.karaoke.bridge.YouTubeAudioCaptureService;
import com.audiocn.karaoke.bridge.YouTubeController;

public class MainActivity extends Activity {
    private static final int REQ_CAPTURE = 901;
    private TextView status;
    private MiniKaraokeConnector connector;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable updater = new Runnable() {
        @Override public void run() { render(); handler.postDelayed(this, 700); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        connector = new MiniKaraokeConnector(this);
        buildUi();
        createMaskSession();
        connector.connect();
        handler.post(updater);
    }

    private void createMaskSession() {
        try {
            android.media.session.MediaSession session = new android.media.session.MediaSession(this, "mediaMusic");
            session.setActive(true);
            session.setPlaybackState(new android.media.session.PlaybackState.Builder()
                    .setState(android.media.session.PlaybackState.STATE_PAUSED, 0, 1f).build());
            SessionHolder.session = session;
        } catch (Throwable t) { BridgeState.error = "mediaMusic: " + t; }
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(36, 24, 36, 36);
        TextView title = new TextView(this);
        title.setText("WeSing YouTube Mask — A v0.4");
        title.setTextSize(28);
        title.setTextColor(Color.BLACK);
        box.addView(title);
        status = new TextView(this);
        status.setTextSize(18);
        status.setTextColor(Color.DKGRAY);
        box.addView(status);
        box.addView(button("1. Open notification access", v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        box.addView(button("2. Open official YouTube", v -> openYouTube()));
        box.addView(button("3. Refresh YouTube session", v -> YouTubeController.refresh(this, null)));
        box.addView(button("4. Connect BYD MiniKaraoke", v -> connector.connect()));
        box.addView(button("5. Start BYD Karaoke mode", v -> connector.startKaraokeMode()));
        box.addView(button("6. Start official YouTube audio capture", v -> requestCapture()));
        box.addView(button("Stop capture / Karaoke mode", v -> stopCapture()));
        box.addView(button("Play", v -> YouTubeController.play()));
        box.addView(button("Pause", v -> YouTubeController.pause()));
        box.addView(button("Next", v -> YouTubeController.next()));
        scroll.addView(box);
        setContentView(scroll);
    }

    private Button button(String text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setOnClickListener(listener);
        return button;
    }

    private void openYouTube() {
        for (String pkg : new String[]{"com.android.youtube.premium", "com.byd.youtube", "com.android.youtube.music.premium"}) {
            Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                BridgeState.lastCommand = "Opened " + pkg;
                return;
            }
        }
        BridgeState.error = "No official YouTube launch activity found";
    }

    private void requestCapture() {
        try {
            MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            startActivityForResult(manager.createScreenCaptureIntent(), REQ_CAPTURE);
        } catch (Throwable t) { BridgeState.error = "Capture request: " + t; }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_CAPTURE) return;
        if (resultCode != RESULT_OK || data == null) { BridgeState.capture = "USER DENIED"; return; }
        Intent service = new Intent(this, YouTubeAudioCaptureService.class)
                .setAction(YouTubeAudioCaptureService.ACTION_START)
                .putExtra(YouTubeAudioCaptureService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(YouTubeAudioCaptureService.EXTRA_RESULT_DATA, data);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service); else startService(service);
    }

    private void stopCapture() {
        startService(new Intent(this, YouTubeAudioCaptureService.class).setAction(YouTubeAudioCaptureService.ACTION_STOP));
        connector.stopKaraokeMode();
    }

    private void render() {
        status.setText(
                "Package mask: " + getPackageName() +
                "\nYouTube: " + BridgeState.youtubePackage +
                "\nTitle: " + BridgeState.title +
                "\nArtist: " + BridgeState.artist +
                "\nPlayback: " + BridgeState.playback +
                "\nMiniKaraoke: " + BridgeState.miniKaraoke +
                "\nKaraoke mode: " + BridgeState.karaokeMode +
                "\nStart callback: " + BridgeState.startCallback +
                "\nCapture target: " + BridgeState.captureTarget +
                "\nCapture: " + BridgeState.capture +
                "\nCaptured bytes: " + BridgeState.capturedBytes +
                "\nSent bytes: " + BridgeState.sentBytes +
                "\nLast send result: " + BridgeState.lastSendResult +
                "\nPCM level: " + BridgeState.captureLevel +
                "\nLast command: " + BridgeState.lastCommand +
                "\nError: " + BridgeState.error +
                "\n\nExact WeSing Binder contract: sourceId=101, SDK=500004, startWithCallback transaction=28, sendBuffer transaction=4."
        );
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(updater);
        connector.disconnect();
        if (SessionHolder.session != null) SessionHolder.session.release();
        super.onDestroy();
    }

    public static final class SessionHolder {
        public static android.media.session.MediaSession session;
    }
}
