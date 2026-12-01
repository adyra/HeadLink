package dev.caraalink.mirror

import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.CheckBox
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import dev.caraalink.R
import dev.caraalink.service.UsbLinkForegroundService
import dev.caraalink.settings.AppSettings

/**
 * Invisible activity that first warns to mirror only when parked (until "Don't show again"),
 * then shows Android's "Start recording or casting" prompt and hands the answer to the car
 * service. Android asks again every time mirroring starts. Requests from the phone app and from
 * the car's Show phone screen button both come through here.
 */
class MirrorRequestActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cancelAsk(this)
        if (savedInstanceState != null) return
        if (AppSettings.skipMirrorWarning(this)) askForCapture() else showParkedWarning()
    }

    private fun showParkedWarning() {
        val pad = (20 * resources.displayMetrics.density).toInt()
        val dontAsk = CheckBox(this).apply { setText(R.string.mirror_warn_dont_show) }
        val box = FrameLayout(this).apply {
            setPadding(pad, pad / 2, pad, 0)
            addView(dontAsk)
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(R.string.mirror_warn_title)
            .setMessage(R.string.mirror_warn_body)
            .setView(box)
            .setPositiveButton(R.string.mirror_warn_ok) { _, _ ->
                if (dontAsk.isChecked) AppSettings.setSkipMirrorWarning(this, true)
                askForCapture()
            }
            .setNegativeButton(R.string.home_cancel) { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun askForCapture() {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), REQUEST_CODE)
    }

    @Deprecated("Plain Activity; the result API needs ComponentActivity")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CODE && resultCode == RESULT_OK && data != null) {
            startService(
                Intent(this, UsbLinkForegroundService::class.java)
                    .setAction(UsbLinkForegroundService.ACTION_MIRROR_GRANTED)
                    .putExtra(UsbLinkForegroundService.EXTRA_RESULT_CODE, resultCode)
                    .putExtra(UsbLinkForegroundService.EXTRA_RESULT_DATA, data),
            )
        }
        finish()
    }

    companion object {
        private const val REQUEST_CODE = 41
        private const val CHANNEL_ID = "mirror"
        private const val NOTIFICATION_ID = 6

        /**
         * Asks for screen capture from wherever the request came from (the phone app or a tap on
         * the car). Android may block an activity start from the background, so a notification
         * that opens the same prompt goes up too.
         */
        fun ask(context: Context) {
            val intent = Intent(context, MirrorRequestActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.mirror_channel), NotificationManager.IMPORTANCE_HIGH),
            )
            val n = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_bridge)
                .setContentTitle(context.getString(R.string.mirror_ask_title))
                .setContentText(context.getString(R.string.mirror_ask_body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(context, NOTIFICATION_ID, intent, PendingIntent.FLAG_IMMUTABLE))
                .build()
            runCatching { manager.notify(NOTIFICATION_ID, n) }
        }

        fun cancelAsk(context: Context) {
            runCatching { context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID) }
        }
    }
}
