package com.audiocn.karaoke.bridge;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;

public final class YouTubeAudioCaptureService extends Service {
    public static final String ACTION_START = "mask.capture.START";
    public static final String ACTION_STOP = "mask.capture.STOP";
    public static final String EXTRA_RESULT_CODE = "resultCode";
    public static final String EXTRA_RESULT_DATA = "resultData";
    private volatile boolean running;
    private AudioRecord record;
    private MediaProjection projection;
    private Thread worker;

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(new NotificationChannel("capture","YouTube capture",NotificationManager.IMPORTANCE_LOW));
        Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "capture") : new Notification.Builder(this);
        Notification n = nb.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("WeSing mask")
                .setContentText("Preparing official YouTube audio capture").build();
        startForeground(44,n);
    }

    @Override public int onStartCommand(Intent i,int flags,int id) {
        if (i==null) return START_NOT_STICKY;
        if (ACTION_STOP.equals(i.getAction())) { stopCapture(); stopSelf(); return START_NOT_STICKY; }
        if (ACTION_START.equals(i.getAction())) {
            int code=i.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED);
            Intent data=i.getParcelableExtra(EXTRA_RESULT_DATA);
            startCapture(code,data);
        }
        return START_STICKY;
    }

    private synchronized void startCapture(int code, Intent data) {
        stopCapture();
        try {
            MediaProjectionManager m=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
            projection=m.getMediaProjection(code,data);
            if (projection==null) throw new IllegalStateException("MediaProjection unavailable");
            AudioPlaybackCaptureConfiguration.Builder captureBuilder =
                    new AudioPlaybackCaptureConfiguration.Builder(projection)
                            .addMatchingUsage(AudioAttributes.USAGE_MEDIA);
            String targetPackage = YouTubeController.findInstalledPackage(this);
            if (targetPackage != null) {
                try {
                    int uid = getPackageManager().getApplicationInfo(targetPackage, 0).uid;
                    captureBuilder.addMatchingUid(uid);
                    BridgeState.captureTarget = targetPackage + " uid=" + uid;
                } catch (Throwable t) {
                    BridgeState.captureTarget = "USAGE_MEDIA fallback: " + t;
                }
            }
            AudioPlaybackCaptureConfiguration cfg = captureBuilder.build();
            int rate=48000, channel=AudioFormat.CHANNEL_IN_STEREO, enc=AudioFormat.ENCODING_PCM_16BIT;
            int min=AudioRecord.getMinBufferSize(rate,channel,enc);
            AudioFormat fmt=new AudioFormat.Builder().setSampleRate(rate).setChannelMask(channel).setEncoding(enc).build();
            record=new AudioRecord.Builder().setAudioFormat(fmt).setBufferSizeInBytes(Math.max(min*4,32768))
                    .setAudioPlaybackCaptureConfig(cfg).build();
            record.startRecording();
            running=true;
            MiniKaraokeConnector connector = MiniKaraokeConnector.getOrCreate(this);
            if (connector != null) connector.startKaraokeMode();
            BridgeState.capture="RUNNING — official YouTube playback capture";
            worker=new Thread(() -> loop(rate),"YT-AudioCapture"); worker.start();
        } catch(Throwable t) {
            BridgeState.capture="FAILED"; BridgeState.error="Audio capture: "+t;
        }
    }

    private void loop(int rate) {
        byte[] b=new byte[16384]; long bytes=0,last=SystemClock.elapsedRealtime();
        while(running && record!=null) {
            int n=record.read(b,0,b.length,AudioRecord.READ_BLOCKING);
            if(n>0) {
                bytes+=n; BridgeState.capturedBytes=bytes; BridgeState.captureLevel=rms16(b,n);
                MiniKaraokeConnector connector = MiniKaraokeConnector.getOrCreate(this);
                if (connector != null) connector.sendPcm(b,n);
            }
            else if(n<0) BridgeState.error="AudioRecord read="+n;
            long now=SystemClock.elapsedRealtime();
            if(now-last>1000) { BridgeState.capture="RUNNING — "+bytes+" bytes, level="+BridgeState.captureLevel; last=now; }
        }
    }
    private static int rms16(byte[] b,int n) { long sum=0; int c=0; for(int i=0;i+1<n;i+=2){int v=(short)((b[i]&255)|(b[i+1]<<8));sum+=(long)v*v;c++;} return c==0?0:(int)Math.sqrt(sum/(double)c); }
    private synchronized void stopCapture(){ running=false; MiniKaraokeConnector connector=MiniKaraokeConnector.getShared(); if(connector!=null) connector.stopKaraokeMode(); if(record!=null){try{record.stop();}catch(Throwable ignored){} record.release(); record=null;} if(projection!=null){projection.stop();projection=null;} BridgeState.capture="STOPPED"; }
    @Override public void onDestroy(){stopCapture();super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}
