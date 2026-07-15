# WeSing YouTube Mask — A v0.4

This build uses the Binder transactions recovered from WeSing 1.3.0.080.66:

- registerBuiltinMicKaraokeClient: 26
- startBuiltInMicKaraokeModeWithCallback: 28
- stopBuiltInMicKaraokeMode: 14
- sendBuffer(byte[]): 4
- unregisterBuiltinMicKaraokeClient: 27
- sourceId: 101
- client SDK version: 500004

It mirrors the visible WeSing package/components and requests Android AudioPlaybackCapture for the installed official YouTube package UID. The screen reports capture bytes, Binder send results, and start callback transactions.

The original WeSing must be uninstalled for this package identity to install. Keep the pulled original APK for restoration.
