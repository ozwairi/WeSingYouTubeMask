package com.audiocn.karaoke.bridge;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

public class YouTubeNotificationService extends NotificationListenerService {
    @Override public void onListenerConnected() { YouTubeController.refresh(this, this); }
    @Override public void onNotificationPosted(StatusBarNotification sbn) { YouTubeController.refresh(this, this); }
    @Override public void onNotificationRemoved(StatusBarNotification sbn) { YouTubeController.refresh(this, this); }
}
