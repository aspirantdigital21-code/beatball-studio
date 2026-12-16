package com.pxr.beatball.export

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pxr.beatball.MainActivity
import com.pxr.beatball.R
import kotlinx.coroutines.*
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.math.roundToInt

/** Coordinates background MP4 rendering & file downloads so tasks survive app switching & screen lock. */
object ExportController {
    sealed class State {
        data object Idle : State()
        data class Running(val progress: Float, val title: String) : State()
        data class Done(val uri: Uri, val customTarget: Boolean) : State()
        data class Failed(val message: String) : State()
        data object Cancelled : State()
    }

    internal data class PendingJob(
        val request: VideoExporter.Request,
        val targetUri: Uri?,
        val title: String
    )

    @Volatile
    var state: State = State.Idle
        private set

    @Volatile
    internal var pending: PendingJob? = null

    private val audioLeases=HashMap<String,Int>()
    private val deferredDeletes=HashSet<String>()
    @Synchronized private fun leaseAudio(uri:Uri?){
        if(uri?.scheme=="file")uri.path?.let{audioLeases[it]=(audioLeases[it]?:0)+1}
    }
    @Synchronized internal fun finishAudioLease(uri:Uri?){
        if(uri?.scheme!="file")return
        val path=uri.path?:return
        val n=audioLeases[path]?:return
        if(n>1)audioLeases[path]=n-1 else {
            audioLeases.remove(path)
            if(deferredDeletes.remove(path))java.io.File(path).delete()
        }
    }
    @Synchronized fun releaseGeneratedAudio(file:java.io.File?){
        val path=file?.absolutePath?:return
        if((audioLeases[path]?:0)>0)deferredDeletes.add(path) else file.delete()
    }

    private val listeners = CopyOnWriteArraySet<(State) -> Unit>()
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val isRunning: Boolean get() = state is State.Running

    fun addListener(listener: (State) -> Unit) {
        listeners.add(listener)
        listener(state)
    }

    fun removeListener(listener: (State) -> Unit) {
        listeners.remove(listener)
    }

    internal fun update(newState: State) {
        state = newState
        mainScope.launch {
            for (l in listeners) l(newState)
        }
    }

    fun startMp4Export(context: Context, request: VideoExporter.Request, targetUri: Uri? = null, label: String = "") {
        if (isRunning) return
        val title = label.ifBlank { context.getString(R.string.export_mp4) }
        leaseAudio(request.audioUri)
        pending = PendingJob(request, targetUri, title)
        update(State.Running(0f, title))
        val intent = Intent(context.applicationContext, ExportService::class.java).apply {
            action = ExportService.ACTION_START
        }
        try { ContextCompat.startForegroundService(context.applicationContext, intent) }
        catch(e:Exception) { pending=null; finishAudioLease(request.audioUri); update(State.Failed(e.message ?: "Unable to start export service")) }
    }

    fun cancel(context: Context) {
        val intent = Intent(context.applicationContext, ExportService::class.java).apply {
            action = ExportService.ACTION_CANCEL
        }
        context.applicationContext.startService(intent)
    }
}

class ExportService : Service() {
    companion object {
        const val ACTION_START = "com.pxr.beatball.action.START_EXPORT"
        const val ACTION_CANCEL = "com.pxr.beatball.action.CANCEL_EXPORT"
        private const val CHANNEL_ID = "beatball_bg_export"
        private const val NOTIF_PROGRESS_ID = 4101
        private const val NOTIF_DONE_ID = 4102
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var activeJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var manager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                val job=activeJob
                if(job!=null && job.isActive) job.cancel()
                else {
                    ExportController.pending?.let{ExportController.finishAudioLease(it.request.audioUri)}
                    ExportController.pending=null
                    ExportController.update(ExportController.State.Cancelled)
                    stopSelfClean()
                }
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val jobSpec = ExportController.pending
                if (jobSpec == null) {
                    stopSelfClean()
                    return START_NOT_STICKY
                }
                ExportController.pending = null
                startForegroundCompat(buildProgressNotification(jobSpec.title, 0))
                runExportJob(jobSpec)
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_PROGRESS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_PROGRESS_ID, notification)
        }
    }

    private fun runExportJob(spec: ExportController.PendingJob) {
        activeJob?.cancel()
        acquireWakeLock()
        activeJob = serviceScope.launch {
            var lastPercent = -1
            try {
                val onProg: (Float) -> Unit = { progress ->
                    val pct = (progress * 100f).roundToInt().coerceIn(0, 100)
                    if (pct != lastPercent) {
                        lastPercent = pct
                        ExportController.update(ExportController.State.Running(progress, spec.title))
                        manager.notify(NOTIF_PROGRESS_ID, buildProgressNotification(spec.title, pct))
                    }
                }
                val uri = if (spec.targetUri != null) {
                    VideoExporter.exportToUri(applicationContext, spec.targetUri, spec.request, onProg)
                } else {
                    VideoExporter.export(applicationContext, spec.request, onProg)
                }
                currentCoroutineContext().ensureActive()
                ExportController.update(ExportController.State.Done(uri, spec.targetUri != null))
                postCompletionNotification(uri, spec.targetUri != null)
            } catch (e: CancellationException) {
                ExportController.update(ExportController.State.Cancelled)
            } catch (e: Exception) {
                val msg = e.message ?: "Export error"
                ExportController.update(ExportController.State.Failed(msg))
                postErrorNotification(msg)
            } finally {
                ExportController.finishAudioLease(spec.request.audioUri)
                releaseWakeLock()
                stopSelfClean()
            }
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "beatball:export").apply {
                setReferenceCounted(false)
                acquire(15 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
            wakeLock = null
        }
    }

    private fun stopSelfClean() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.bg_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.bg_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(this, 10, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun cancelPendingIntent(): PendingIntent {
        val intent = Intent(this, ExportService::class.java).apply { action = ACTION_CANCEL }
        return PendingIntent.getService(this, 11, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun buildProgressNotification(title: String, percent: Int): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(getString(R.string.exporting, percent))
            .setProgress(100, percent, percent <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppPendingIntent())
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(android.R.string.cancel), cancelPendingIntent())
            .build()
    }

    private fun postCompletionNotification(uri: Uri, customTarget: Boolean) {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pi = PendingIntent.getActivity(this, 12, viewIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(if (customTarget) R.string.asset_saved else R.string.exported))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        manager.notify(NOTIF_DONE_ID, notif)
    }

    private fun postErrorNotification(message: String) {
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.export_error, message))
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent())
            .build()
        manager.notify(NOTIF_DONE_ID, notif)
    }

    override fun onDestroy() {
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }
}
