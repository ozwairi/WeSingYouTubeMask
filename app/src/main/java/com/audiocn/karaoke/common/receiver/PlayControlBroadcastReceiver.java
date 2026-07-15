package com.audiocn.karaoke.common.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.audiocn.karaoke.bridge.BridgeState;
import com.audiocn.karaoke.bridge.YouTubeController;

public class PlayControlBroadcastReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        String action = intent.getStringExtra("com.karaoke.intent.extra.ACTION_TYPE");
        if (action == null) action = intent.getStringExtra("ACTION_TYPE");
        BridgeState.lastCommand = String.valueOf(action);
        if ("player_pause".equals(action)) YouTubeController.pause();
        else if ("player_resume".equals(action)) YouTubeController.play();
    }
}
