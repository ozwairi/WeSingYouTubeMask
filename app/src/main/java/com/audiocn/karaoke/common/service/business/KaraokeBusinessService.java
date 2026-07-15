package com.audiocn.karaoke.common.service.business;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import com.audiocn.karaoke.bridge.BridgeState;

public class KaraokeBusinessService extends Service {
    private final Binder binder = new Binder();
    @Override public void onCreate() { super.onCreate(); BridgeState.lastCommand = "businessSDK service created"; }
    @Override public IBinder onBind(Intent intent) { BridgeState.lastCommand = "businessSDK bound: " + intent; return binder; }
}
