@file:OptIn(UnstableApi::class)

package com.pharmjeed.ilmminalkitab.features.listen

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Looper
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.SimpleBasePlayer.MediaItemData
import androidx.media3.common.SimpleBasePlayer.State
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.pharmjeed.ilmminalkitab.MainActivity
import com.pharmjeed.ilmminalkitab.R
import java.io.ByteArrayOutputStream

/**
 * The foreground media service of «مشغّل الصوت»: owns the media session whose player is [ListenSessionPlayer] (a view of
 * [ListenPlayer]), so the lock screen / notification shows the name or the sunnah with «السابق» · «تشغيل/إيقاف» · «التالي»,
 * and playback goes on with the phone locked or the app in the background.
 */
class ListenService : MediaSessionService() {
    private var session: MediaSession? = null
    private var sessionPlayer: ListenSessionPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val p = ListenSessionPlayer()
        sessionPlayer = p
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).setData(Uri.parse("ilm://more/listen")).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaSession.Builder(this, p).setSessionActivity(open).build()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(CHANNEL_ID)
                .setChannelName(R.string.listen_channel_name)
                .build()
                .also { it.setSmallIcon(R.drawable.ic_listen_notification) },
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        // swiping the app away stops the listening unless it is playing (then it goes on, as a music player does)
        if (!ListenPlayer.playing) {
            ListenPlayer.stop()
            stopSelf()
        }
    }

    override fun onDestroy() {
        session?.release()
        session = null
        sessionPlayer?.release()
        sessionPlayer = null
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "ilm_listen"
    }
}

/**
 * A media3 [Player] that mirrors [ListenPlayer]: one playlist of the previous / current / next track so the system
 * buttons «السابق» and «التالي» are offered, and every command goes to the queue controller.
 */
private class ListenSessionPlayer : SimpleBasePlayer(Looper.getMainLooper()) {
    private val onChange: () -> Unit = { invalidateState() }

    init {
        ListenPlayer.addListener(onChange)
    }

    override fun getState(): State {
        val commands = Player.Commands.Builder()
            .addAll(
                Player.COMMAND_PLAY_PAUSE, Player.COMMAND_STOP, Player.COMMAND_GET_METADATA,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM, Player.COMMAND_GET_TIMELINE,
                Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_MEDIA_ITEM,
            )
            .build()
        val t = ListenPlayer.track
        val c = ListenPlayer.cursor
        if (!ListenPlayer.active || t == null || c == null) {
            return State.Builder().setAvailableCommands(commands).setPlaybackState(Player.STATE_IDLE).build()
        }
        val items = ArrayList<MediaItemData>()
        if (ListenPlayer.hasPrevious()) items.add(placeholder("previous"))
        val currentIndex = items.size
        items.add(currentItem(t, c))
        if (ListenPlayer.hasNext()) items.add(placeholder("next"))
        return State.Builder()
            .setAvailableCommands(commands)
            .setPlayWhenReady(ListenPlayer.playing, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackState(if (ListenPlayer.waiting || ListenPlayer.loading) Player.STATE_BUFFERING else Player.STATE_READY)
            .setPlaylist(items)
            .setCurrentMediaItemIndex(currentIndex)
            .setContentPositionMs(0)
            .build()
    }

    private fun currentItem(t: ListenTrack, c: ListenCursor): MediaItemData {
        val meta = MediaMetadata.Builder()
            .setTitle(t.title)
            .setArtist(t.subtitle)
            .setAlbumTitle("علم من الكتاب")
            .setTrackNumber(c.track + 1)
            .setTotalTrackCount(ListenPlayer.trackCount)
            .setArtworkData(ListenArtwork.png(t.title), MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .build()
        val uid = "${c.kind.raw}/${c.unit}/${c.track}"
        return MediaItemData.Builder(uid)
            .setMediaItem(MediaItem.Builder().setMediaId(uid).setMediaMetadata(meta).build())
            .setMediaMetadata(meta)
            .setIsSeekable(false)
            .setDurationUs(C.TIME_UNSET)
            .build()
    }

    private fun placeholder(id: String): MediaItemData {
        val meta = MediaMetadata.Builder().setIsPlayable(true).setIsBrowsable(false).build()
        return MediaItemData.Builder("placeholder/$id")
            .setMediaItem(MediaItem.Builder().setMediaId("placeholder/$id").setMediaMetadata(meta).build())
            .setMediaMetadata(meta)
            .setIsSeekable(false)
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) ListenPlayer.resume() else ListenPlayer.pause()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        val currentIndex = if (ListenPlayer.hasPrevious()) 1 else 0
        when {
            mediaItemIndex > currentIndex -> ListenPlayer.next()
            mediaItemIndex < currentIndex -> ListenPlayer.previous()
            else -> ListenPlayer.restartTrack()
        }
        return Futures.immediateVoidFuture()
    }

    override fun handleStop(): ListenableFuture<*> {
        ListenPlayer.stop()
        return Futures.immediateVoidFuture()
    }

    override fun handleRelease(): ListenableFuture<*> {
        ListenPlayer.removeListener(onChange)
        return Futures.immediateVoidFuture()
    }
}

/** The square on the lock screen's player: the name (or the sunnah) in gold on the night colour. */
private object ListenArtwork {
    private val cache = LinkedHashMap<String, ByteArray>()

    fun png(title: String): ByteArray {
        cache[title]?.let { return it }
        val size = 300
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#0D1F1F"))
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4A449")
            textSize = if (title.length > 24) 28f * 1.5f else 44f * 1.2f
            isFakeBoldText = true
        }
        val width = size - 48
        val layout = StaticLayout.Builder.obtain(title, 0, title.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(4)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(24f, (size - layout.height) / 2f)
        layout.draw(canvas)
        canvas.restore()
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        val bytes = out.toByteArray()
        if (cache.size > 30) cache.clear()
        cache[title] = bytes
        return bytes
    }
}
