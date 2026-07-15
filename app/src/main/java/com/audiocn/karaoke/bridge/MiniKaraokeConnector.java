package com.audiocn.karaoke.bridge;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import java.util.Arrays;

/** Raw Binder client reconstructed from the WeSing 1.3.0.080.66 APK. */
public final class MiniKaraokeConnector {
    private static final String ACTION = "byd.intent.action.MICROPHONE_SERVICE";
    private static final String SERVICE_PACKAGE = "com.byd.minikaraoke";
    private static final String DESCRIPTOR = "com.byd.minikaraoke.IMicrophoneService";
    private static final int SOURCE_ID = 101; // exact source id used by WeSing
    private static final int SDK_VERSION = 500004;
    private static final int TX_SEND_BUFFER = 4;
    private static final int TX_START_MODE = 13;
    private static final int TX_START_MODE_WITH_CALLBACK = 28;
    private static final int TX_STOP_MODE = 14;
    private static final int TX_GET_MODE = 17;
    private static final int TX_IS_SUPPORTED = 18;
    private static final int TX_REGISTER_CLIENT = 26;
    private static final int TX_UNREGISTER_CLIENT = 27;

    private static volatile MiniKaraokeConnector shared;
    private final Context context;
    private final IBinder clientToken = new Binder();
    private volatile IBinder remote;
    private volatile boolean bound;
    private volatile boolean registered;

    public MiniKaraokeConnector(Context context) {
        this.context = context.getApplicationContext();
        shared = this;
    }

    public static MiniKaraokeConnector getShared() { return shared; }
    public static synchronized MiniKaraokeConnector getOrCreate(Context context) {
        if (shared == null) shared = new MiniKaraokeConnector(context);
        return shared;
    }

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder service) {
            remote = service;
            bound = true;
            try {
                String descriptor = service.getInterfaceDescriptor();
                BridgeState.miniKaraoke = "Connected: " + name.flattenToShortString() + " [" + descriptor + "]";
                registerClient();
                boolean supported = isSupported();
                BridgeState.miniKaraoke += ", supported=" + supported;
            } catch (Throwable t) {
                BridgeState.error = "MiniKaraoke connect: " + t;
            }
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            remote = null; bound = false; registered = false;
            BridgeState.miniKaraoke = "Disconnected";
        }
    };

    public synchronized void connect() {
        if (bound && remote != null) return;
        try {
            Intent i = new Intent(ACTION).setPackage(SERVICE_PACKAGE);
            i.putExtra("extra_calling_package_name", context.getPackageName());
            i.putExtra("extra_sdk_version_code", SDK_VERSION);
            boolean ok = context.bindService(i, connection, Context.BIND_AUTO_CREATE);
            BridgeState.miniKaraoke = ok ? "Binding requested" : "bindService returned false";
        } catch (Throwable t) { BridgeState.error = "MiniKaraoke bind: " + t; }
    }

    private void registerClient() throws RemoteException {
        IBinder r = requireRemote();
        Parcel data = Parcel.obtain(); Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeString("{\"pkg\":\"" + context.getPackageName() + "\",\"vcode\":" + SDK_VERSION + "}");
            data.writeInt(SOURCE_ID);
            data.writeStrongBinder(clientToken);
            if (!r.transact(TX_REGISTER_CLIENT, data, reply, 0)) throw new RemoteException("register transact=false");
            reply.readException(); registered = true;
            BridgeState.miniKaraoke = "Registered sourceId=" + SOURCE_ID;
        } finally { reply.recycle(); data.recycle(); }
    }

    public synchronized void startKaraokeMode() {
        try {
            if (remote == null) { connect(); BridgeState.karaokeMode = "Waiting for service"; return; }
            if (!registered) registerClient();
            StartModeCallback callback = new StartModeCallback();
            Parcel data = Parcel.obtain(); Parcel reply = Parcel.obtain();
            try {
                data.writeInterfaceToken(DESCRIPTOR);
                data.writeInt(SOURCE_ID);
                data.writeStrongBinder(callback);
                if (!requireRemote().transact(TX_START_MODE_WITH_CALLBACK, data, reply, 0)) {
                    throw new RemoteException("startWithCallback transact=false");
                }
                reply.readException();
            } finally { reply.recycle(); data.recycle(); }
            BridgeState.karaokeMode = "START REQUESTED sourceId=" + SOURCE_ID + ", tx=28";
        } catch (Throwable t) { BridgeState.karaokeMode = "START FAILED"; BridgeState.error = "start mode: " + t; }
    }

    public synchronized void stopKaraokeMode() {
        try { if (remote != null) transactIntVoid(TX_STOP_MODE, SOURCE_ID); BridgeState.karaokeMode = "STOPPED"; }
        catch (Throwable t) { BridgeState.error = "stop mode: " + t; }
    }

    public int sendPcm(byte[] pcm, int length) {
        if (pcm == null || length <= 0 || remote == null || !registered) return -1001;
        byte[] payload = length == pcm.length ? pcm : Arrays.copyOf(pcm, length);
        Parcel data = Parcel.obtain(); Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR); data.writeByteArray(payload);
            if (!remote.transact(TX_SEND_BUFFER, data, reply, 0)) return -1002;
            reply.readException(); int result = reply.readInt();
            BridgeState.lastSendResult = result; BridgeState.sentBytes += length;
            return result;
        } catch (Throwable t) { BridgeState.error = "sendBuffer: " + t; return -1003; }
        finally { reply.recycle(); data.recycle(); }
    }

    public int getMode() throws RemoteException {
        Parcel data=Parcel.obtain(), reply=Parcel.obtain();
        try { data.writeInterfaceToken(DESCRIPTOR); requireRemote().transact(TX_GET_MODE,data,reply,0); reply.readException(); return reply.readInt(); }
        finally { reply.recycle(); data.recycle(); }
    }
    public boolean isSupported() throws RemoteException {
        Parcel data=Parcel.obtain(), reply=Parcel.obtain();
        try { data.writeInterfaceToken(DESCRIPTOR); requireRemote().transact(TX_IS_SUPPORTED,data,reply,0); reply.readException(); return reply.readInt()!=0; }
        finally { reply.recycle(); data.recycle(); }
    }
    private void transactIntVoid(int code,int value) throws RemoteException {
        Parcel data=Parcel.obtain(), reply=Parcel.obtain();
        try { data.writeInterfaceToken(DESCRIPTOR); data.writeInt(value); if(!requireRemote().transact(code,data,reply,0)) throw new RemoteException("transact=false code="+code); reply.readException(); }
        finally { reply.recycle(); data.recycle(); }
    }
    private IBinder requireRemote() throws RemoteException { IBinder r=remote; if(r==null) throw new RemoteException("service not connected"); return r; }

    private static final class StartModeCallback extends Binder implements android.os.IInterface {
        private static final String CALLBACK_DESCRIPTOR = "com.byd.minikaraoke.api.IStartKaraokeModeCallback";
        StartModeCallback() { attachInterface(this, CALLBACK_DESCRIPTOR); }
        @Override public IBinder asBinder() { return this; }
        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(CALLBACK_DESCRIPTOR);
                return true;
            }
            try {
                data.enforceInterface(CALLBACK_DESCRIPTOR);
                StringBuilder values = new StringBuilder();
                while (data.dataAvail() >= 4) {
                    if (values.length() > 0) values.append(',');
                    values.append(data.readInt());
                }
                BridgeState.startCallback = "code=" + code + " values=[" + values + "]";
                if (reply != null) reply.writeNoException();
                return true;
            } catch (Throwable t) {
                BridgeState.startCallback = "code=" + code + " parse=" + t;
                if (reply != null) reply.writeNoException();
                return true;
            }
        }
    }

    public synchronized void disconnect() {
        stopKaraokeMode();
        if (remote != null && registered) {
            Parcel data=Parcel.obtain(), reply=Parcel.obtain();
            try { data.writeInterfaceToken(DESCRIPTOR); data.writeStrongBinder(clientToken); remote.transact(TX_UNREGISTER_CLIENT,data,reply,0); reply.readException(); }
            catch(Throwable ignored) {} finally { reply.recycle(); data.recycle(); }
        }
        if (bound) try { context.unbindService(connection); } catch(Throwable ignored) {}
        remote=null; bound=false; registered=false;
    }
}
