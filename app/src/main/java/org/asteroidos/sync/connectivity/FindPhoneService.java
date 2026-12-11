/*
 * AsteroidOSSync
 * Copyright (c) 2026 AsteroidOS
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package org.asteroidos.sync.connectivity;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import org.asteroidos.sync.R;
import org.asteroidos.sync.asteroid.IAsteroidDevice;
import org.asteroidos.sync.utils.AsteroidUUIDS;

import java.util.HashMap;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public class FindPhoneService implements IConnectivityService {
    public static final String TAG = "FindPhoneService";
    private static final String NOTIFICATION_CHANNEL_ID = "findphoneservice_channel_id_01";
    private static final int NOTIFICATION_ID = 2727;
    private static final String ACTION_STOP_RINGING = "org.asteroidos.sync.action.STOP_RINGING";
    private static final long RING_TIMEOUT_MS = TimeUnit.MINUTES.toMillis(1);

    private final Context mCtx;
    private final NotificationManager mNM;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private MediaPlayer mPlayer;
    private boolean mReceiverRegistered = false;

    private final BroadcastReceiver mStopReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            stopRinging();
        }
    };

    private final Runnable mTimeout = this::stopRinging;

    public FindPhoneService(Context ctx, IAsteroidDevice device) {
        this.mCtx = ctx;
        mNM = (NotificationManager) mCtx.getSystemService(Context.NOTIFICATION_SERVICE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel notificationChannel = new NotificationChannel(NOTIFICATION_CHANNEL_ID, "Find Phone Service", NotificationManager.IMPORTANCE_HIGH);
            notificationChannel.setDescription(mCtx.getString(R.string.find_phone));
            mNM.createNotificationChannel(notificationChannel);
        }

        device.registerCallback(AsteroidUUIDS.FINDPHONE_RING_CHAR, data -> {
            if (data == null || data.length < 1) {
                return;
            }
            int value = data[0] & 0xFF;
            Log.d(TAG, "Find phone characteristic value: " + value);
            // The watch only sends commands: 1 starts a new ring, 0 stops it.
            // The phone owns looping, timing out and letting the user stop it.
            if (value == 1) {
                startRinging();
            } else if (value == 0) {
                stopRinging();
            }
        });
    }

    private synchronized void startRinging() {
        try {
            if (mPlayer == null) {
                Uri alertUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                if (alertUri == null) {
                    alertUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
                }
                if (alertUri == null) {
                    Log.e(TAG, "No ringtone available for find phone");
                    return;
                }
                MediaPlayer player = new MediaPlayer();
                player.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build());
                player.setDataSource(mCtx, alertUri);
                // Loop explicitly instead of relying on the sound file.
                player.setLooping(true);
                player.prepare();
                mPlayer = player;
            }
            if (!mPlayer.isPlaying()) {
                mPlayer.start();
            }
            mHandler.removeCallbacks(mTimeout);
            mHandler.postDelayed(mTimeout, RING_TIMEOUT_MS);
            showNotification();
        } catch (Exception e) {
            Log.e(TAG, "Error playing ringtone for find phone", e);
            stopRinging();
        }
    }

    private synchronized void stopRinging() {
        mHandler.removeCallbacks(mTimeout);
        if (mPlayer != null) {
            try {
                if (mPlayer.isPlaying()) {
                    mPlayer.stop();
                }
            } catch (IllegalStateException e) {
                Log.e(TAG, "Error stopping ringtone for find phone", e);
            }
            mPlayer.release();
            mPlayer = null;
        }
        mNM.cancel(NOTIFICATION_ID);
        if (mReceiverRegistered) {
            mCtx.unregisterReceiver(mStopReceiver);
            mReceiverRegistered = false;
        }
    }

    private void showNotification() {
        if (!mReceiverRegistered) {
            ContextCompat.registerReceiver(mCtx, mStopReceiver, new IntentFilter(ACTION_STOP_RINGING), ContextCompat.RECEIVER_NOT_EXPORTED);
            mReceiverRegistered = true;
        }

        Intent stopIntent = new Intent(ACTION_STOP_RINGING).setPackage(mCtx.getPackageName());
        PendingIntent stopPendingIntent = PendingIntent.getBroadcast(mCtx, 0, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new NotificationCompat.Builder(mCtx, NOTIFICATION_CHANNEL_ID)
                .setContentTitle(mCtx.getString(R.string.find_phone))
                .setContentText(mCtx.getString(R.string.find_phone_ringing))
                .setSmallIcon(R.drawable.ic_ring_volume)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setOngoing(true)
                .setLocalOnly(true)
                .addAction(0, mCtx.getString(R.string.stop), stopPendingIntent)
                .build();
        mNM.notify(NOTIFICATION_ID, notification);
    }

    @Override
    public void sync() {}

    @Override
    public void unsync() {
        // Keep ringing when the connection drops: the phone is usually at the
        // edge of the range when it is being looked for. The timeout stops it.
    }

    @Override
    public HashMap<UUID, Direction> getCharacteristicUUIDs() {
        HashMap<UUID, Direction> chars = new HashMap<>();
        chars.put(AsteroidUUIDS.FINDPHONE_RING_CHAR, Direction.FROM_WATCH);
        return chars;
    }

    @Override
    public UUID getServiceUUID() {
        return AsteroidUUIDS.FINDPHONE_SERVICE_UUID;
    }
}
