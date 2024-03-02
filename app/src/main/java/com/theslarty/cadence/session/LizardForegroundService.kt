package com.theslarty.cadence.session

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.theslarty.cadence.R
import com.theslarty.cadence.ui.MainActivity


class LizardForegroundService : Service() {

    init {
        Log.d("LIZARD", "CONSTRUCTOR!!!")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("LIZARD", "ONE!!!")

        // Perform any initialization here
        startForegroundService()

        Log.d("LIZARD", "TWO!!!")

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    private fun startForegroundService() {

        Log.d("LIZARD", "THREE!!!")
        val notificationIntent = Intent(this, MainActivity::class.java)

        Log.d("LIZARD", "FOUR!!!")
        val pendingIntent = PendingIntent.getActivity(this, 0, notificationIntent,
            PendingIntent.FLAG_IMMUTABLE)
        Log.d("LIZARD", "FIVE!!!")

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Cadence Is Running")
            .setTicker("Cadence Is Running")
            .setContentTitle("Cadence Is Running")
            .setSmallIcon(R.drawable.ic_home_black_24dp)
            .setContentIntent(pendingIntent)
            .build()

//        mNotifyManager = mActivity.getSystemService(NOTIFICATION_SERVICE) as NotificationManager
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) createChannel(mNotifyManager)
//        mBuilder = NotificationCompat.Builder(mActivity, "YOUR_TEXT_HERE")
//            .setSmallIcon(android.R.drawable.stat_sys_download)
//            .setColor(ContextCompat.getColor(mActivity, R.color.colorNotification))
//            .setContentTitle(YOUR_TITLE_HERE).setContentText(YOUR_DESCRIPTION_HERE)
//        mNotifyManager.notify(mFile.getId().hashCode(), mBuilder.build())


        Log.d("LIZARD", "SIX!!!")

        startForeground(ONGOING_NOTIFICATION_ID, notification)

        Log.d("LIZARD", "SEVEN!!!")
    }

    companion object {
        const val CHANNEL_ID = "ForegroundServiceChannel"
        private const val ONGOING_NOTIFICATION_ID = 1
    }
}
