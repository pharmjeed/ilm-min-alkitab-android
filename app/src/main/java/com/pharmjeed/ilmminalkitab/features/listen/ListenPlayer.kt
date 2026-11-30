package com.pharmjeed.ilmminalkitab.features.listen

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.pharmjeed.ilmminalkitab.IlmApplication
import com.pharmjeed.ilmminalkitab.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/**
 * «مشغّل الصوت»: plays the tracks of [ListenPlan] one after another over the whole section — the phone's voice
 * (android.speech.tts) for the words, Alafasy's recitation (Media3 ExoPlayer) for the ayat — and goes on in the
 * background, with the media notification of [ListenService], where «السابق» / «التالي» move by track. It remembers where
 * it stopped. This is the queue controller (the iOS `ListenPlayer`); everything runs on the main thread.
 */
object ListenPlayer {
    // MARK: observable state (the screen, the mini bar and the media session read it)

    var playing by mutableStateOf(false); private set

    /** A session was started (the bar above the tabs shows). */
    var active by mutableStateOf(false); private set
    var track by mutableStateOf<ListenTrack?>(null); private set
    var cursor by mutableStateOf<ListenCursor?>(null); private set
    var trackCount by mutableIntStateOf(0); private set

    /** Fetching an ayah's recitation. */
    var waiting by mutableStateOf(false); private set

    /** The tracks of a unit are being prepared. */
    var loading by mutableStateOf(false); private set

    /** A recitation could not be fetched (no internet) and was skipped, or the phone has no Arabic voice. */
    var notice by mutableStateOf<String?>(null)

    private enum class Kind { None, Speech, Recitation }

    private const val CURSOR_KEY = "listen.cursor"
    private const val CHANNEL_NOTE_ASKED = "listen.notif.asked"

    private val ctx: Context get() = IlmApplication.context
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var tracks: List<ListenTrack> = emptyList()
    private var part = 0
    private val ayahs = ArrayDeque<Pair<Int, Int>>()
    private var current = Kind.None

    /** Bumped on every jump, so a callback of what was playing before is ignored. */
    private var generation = 0
    private var loadJob: Job? = null
    private var prefetchJob: Job? = null

    // speech
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsFailed = false
    private var waitingForTts = false
    private var pieces: List<String> = emptyList()
    private var pieceIdx = 0
    private var utteranceCounter = 0
    private var currentUtterance = ""

    /** A pause between two pieces of speech is pending (it will continue by itself). */
    private var advancePending = false

    /** The pause ended while the player was paused: continue on resume. */
    private var advanceDeferred = false

    // recitation
    private var exo: ExoPlayer? = null
    private var exoFile: File? = null

    // system
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private var controller: ListenableFuture<MediaController>? = null
    private var focusRequest: AudioFocusRequest? = null
    private var resumeOnFocusGain = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var noisyRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (playing) pause()
        }
    }

    /** Where the reader stopped last time. */
    val saved: ListenCursor? get() = ListenCursor.decode(Prefs.string(CURSOR_KEY))

    /** The media session (service) follows the player through this. */
    fun addListener(l: () -> Unit) { listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    private fun fire() { for (l in listeners) l() }

    // MARK: starting

    fun start(c: ListenCursor) {
        prepareSession()
        active = true
        notice = null
        fire()
        launchLoad { load(c.kind, c.unit, c.track) }
    }

    /** From a name's page: the name from its first track. */
    fun startName(id: Int) {
        val u = ListenPlan.nameUnit(id) ?: return
        start(ListenCursor(ListenKind.Names, u, 0))
    }

    /** From a sunnah's page: its state, at this sunnah. */
    fun startSunnah(fp: String, stateId: Int) {
        val u = ListenPlan.stateUnit(stateId) ?: return
        prepareSession()
        active = true
        notice = null
        fire()
        launchLoad {
            loading = true
            fire()
            val list = ListenPlan.tracks(ListenKind.Sunan, u)
            val view = runCatching { com.pharmjeed.ilmminalkitab.packs.SunanStore.item(fp, stateId) }.getOrNull()
            val fpTitle = view?.let { com.pharmjeed.ilmminalkitab.features.sunan.SunanText.easyParts(it.item.easy).first }
            val i = list.indexOfFirst { it.title == fpTitle }.coerceAtLeast(0)
            loading = false
            if (list.isEmpty()) { stop(); return@launchLoad }
            setUnit(ListenKind.Sunan, u, list)
            play(i)
        }
    }

    private fun launchLoad(block: suspend () -> Unit) {
        loadJob?.cancel()
        loadJob = scope.launch { block() }
    }

    private suspend fun load(kind: ListenKind, unit: Int, track: Int) {
        loading = true
        fire()
        var u = unit
        var list: List<ListenTrack> = emptyList()
        val n = ListenPlan.unitCount(kind)
        // a unit without tracks (not loaded): the next one
        while (u < n) {
            list = ListenPlan.tracks(kind, u)
            if (list.isNotEmpty()) break
            u += 1
        }
        loading = false
        if (list.isEmpty()) { stop(); return }
        setUnit(kind, u, list)
        play(if (track < 0) list.size - 1 else minOf(track, list.size - 1))
    }

    private fun setUnit(kind: ListenKind, unit: Int, list: List<ListenTrack>) {
        tracks = list
        trackCount = list.size
        cursor = ListenCursor(kind, unit, 0)
    }

    // MARK: moving

    fun next() {
        val c = cursor ?: return
        if (c.track + 1 < tracks.size) { play(c.track + 1); return }
        nextUnit()
    }

    fun previous() {
        val c = cursor ?: return
        if (c.track > 0) { play(c.track - 1); return }
        previousUnit(atEnd = true)
    }

    /** Whether there is something after / before the current track (the lock screen buttons). */
    fun hasNext(): Boolean {
        val c = cursor ?: return false
        return c.track + 1 < tracks.size || c.unit + 1 < ListenPlan.unitCount(c.kind)
    }

    fun hasPrevious(): Boolean {
        val c = cursor ?: return false
        return c.track > 0 || c.unit > 0
    }

    fun nextUnit() {
        val c = cursor ?: return
        if (c.unit + 1 >= ListenPlan.unitCount(c.kind)) { stop(); return }
        haltSound()
        launchLoad { load(c.kind, c.unit + 1, 0) }
    }

    fun previousUnit(atEnd: Boolean = false) {
        val c = cursor ?: return
        if (c.unit <= 0) return
        haltSound()
        launchLoad { load(c.kind, c.unit - 1, if (atEnd) -1 else 0) }
    }

    /** Restarts the current track from its beginning. */
    fun restartTrack() {
        val c = cursor ?: return
        play(c.track)
    }

    fun toggle() { if (playing) pause() else resume() }

    fun pause() {
        when (current) {
            Kind.Speech -> { currentUtterance = ""; tts?.stop() }
            Kind.Recitation -> exo?.pause()
            Kind.None -> {}
        }
        playing = false
        abandonFocus()
        releaseWake()
        fire()
    }

    fun resume() {
        if (!active) {
            saved?.let { start(it) }
            return
        }
        if (ttsFailed) reinitTts()
        resumeOnFocusGain = false
        requestFocus()
        acquireWake()
        playing = true
        when (current) {
            Kind.Speech -> when {
                advancePending -> {} // the pause between two pieces ends by itself
                advanceDeferred -> { advanceDeferred = false; continueSpeech(generation) }
                else -> speakPiece(generation)
            }
            Kind.Recitation -> exo?.let { if (it.mediaItemCount > 0) it.play() }
            Kind.None -> cursor?.let { if (!loading) play(it.track) }
        }
        fire()
    }

    fun stop() {
        loadJob?.cancel()
        prefetchJob?.cancel()
        haltSound()
        playing = false
        active = false
        loading = false
        track = null
        abandonFocus()
        releaseWake()
        if (noisyRegistered) {
            runCatching { ctx.unregisterReceiver(noisyReceiver) }
            noisyRegistered = false
        }
        fire()
        controller?.let { MediaController.releaseFuture(it) }
        controller = null
    }

    // MARK: playing

    private fun play(i: Int) {
        val c = cursor ?: return
        if (i !in tracks.indices) return
        haltSound()
        cursor = c.copy(track = i)
        track = tracks[i]
        part = 0
        playing = true
        requestFocus()
        acquireWake()
        Prefs.putString(CURSOR_KEY, cursor!!.encode())
        prefetch(i)
        fire()
        playPart(generation)
    }

    private fun haltSound() {
        generation += 1
        current = Kind.None
        ayahs.clear()
        waiting = false
        advancePending = false
        advanceDeferred = false
        waitingForTts = false
        currentUtterance = ""
        handler.removeCallbacksAndMessages(null)
        tts?.stop()
        exo?.let { it.stop(); it.clearMediaItems() }
    }

    private fun playPart(gen: Int) {
        if (gen != generation) return
        val t = track ?: return
        if (part >= t.parts.size) { next(); return }
        when (val p = t.parts[part]) {
            is ListenPart.Say -> {
                current = Kind.Speech
                pieces = Speech.pieces(p.text)
                pieceIdx = 0
                if (pieces.isEmpty()) { partDone(gen); return }
                speakPiece(gen)
            }
            is ListenPart.Ayat -> {
                current = Kind.Recitation
                ayahs.clear()
                for (a in p.from..maxOf(p.from, p.to)) ayahs.addLast(p.surah to a)
                playAyah(gen)
            }
        }
    }

    private fun partDone(gen: Int) {
        if (gen != generation) return
        part += 1
        playPart(gen)
    }

    // MARK: speech

    private fun speakPiece(gen: Int) {
        if (gen != generation || current != Kind.Speech) return
        if (!playing) return
        if (pieceIdx >= pieces.size) { partDone(gen); return }
        if (ttsFailed) {
            // no Arabic voice: stop at the words (the notice says why) instead of racing through the section
            playing = false
            abandonFocus()
            releaseWake()
            fire()
            return
        }
        val engine = tts
        if (engine == null || !ttsReady) {
            waitingForTts = true
            ensureTts()
            return
        }
        utteranceCounter += 1
        val id = "u$utteranceCounter"
        currentUtterance = id
        val r = engine.speak(pieces[pieceIdx], TextToSpeech.QUEUE_FLUSH, null, id)
        if (r != TextToSpeech.SUCCESS) {
            currentUtterance = ""
            pieceFinished(gen) // the piece could not be spoken: go on
        }
    }

    /** One piece of speech ended (on the main thread). */
    private fun pieceFinished(gen: Int) {
        if (gen != generation || current != Kind.Speech) return
        currentUtterance = ""
        pieceIdx += 1
        val last = pieceIdx >= pieces.size
        advancePending = true
        handler.postDelayed({
            advancePending = false
            if (gen != generation) return@postDelayed
            if (!playing) advanceDeferred = true else continueSpeech(gen)
        }, if (last) 250L else 60L)
    }

    private fun continueSpeech(gen: Int) {
        if (gen != generation) return
        if (pieceIdx >= pieces.size) partDone(gen) else speakPiece(gen)
    }

    private fun ensureTts() {
        if (tts != null) return
        ttsReady = false
        ttsFailed = false
        tts = TextToSpeech(ctx) { status -> handler.post { onTtsInit(status) } }
    }

    private fun reinitTts() {
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
        ttsFailed = false
        ensureTts()
    }

    private fun onTtsInit(status: Int) {
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) { ttsUnavailable(); return }
        val r = engine.setLanguage(Locale.forLanguageTag("ar"))
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) { ttsUnavailable(); return }
        // the best installed Arabic voice, one that works without the internet first
        runCatching {
            val best = engine.voices?.filter { it.locale.language == "ar" }
                ?.maxWithOrNull(compareBy<android.speech.tts.Voice>({ !it.isNetworkConnectionRequired }, { it.quality }))
            if (best != null) engine.setVoice(best)
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
        )
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { utteranceEnded(utteranceId) }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { utteranceEnded(utteranceId) }
            override fun onError(utteranceId: String?, errorCode: Int) { utteranceEnded(utteranceId) }
        })
        ttsReady = true
        if (waitingForTts) {
            waitingForTts = false
            speakPiece(generation)
        }
    }

    private fun utteranceEnded(id: String?) {
        handler.post { if (id != null && id == currentUtterance) pieceFinished(generation) }
    }

    private fun ttsUnavailable() {
        ttsFailed = true
        notice = "لا يتوفر في جوالك صوت عربي لقراءة الكلام. ثبّت صوتًا عربيًا من إعدادات الجهاز ثم اضغط تشغيل."
        if (waitingForTts) {
            waitingForTts = false
            speakPiece(generation)
        } else {
            fire()
        }
    }

    // MARK: recitation

    private fun exoPlayer(): ExoPlayer {
        exo?.let { return it }
        val p = ExoPlayer.Builder(ctx)
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
                false, // the focus is held by this controller for the whole session
            )
            .build()
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && current == Kind.Recitation) playAyah(generation)
            }

            override fun onPlayerError(error: PlaybackException) {
                if (current != Kind.Recitation) return
                exoFile?.let { Recitations.forget(it) }
                notice = "تعذّر تشغيل تلاوة آية، فتُخطّيت."
                playAyah(generation)
            }
        })
        exo = p
        return p
    }

    private fun playAyah(gen: Int) {
        if (gen != generation) return
        val next = ayahs.removeFirstOrNull()
        if (next == null) { partDone(gen); return }
        val (s, a) = next
        current = Kind.Recitation
        scope.launch {
            if (Recitations.stored(s, a) == null) { waiting = true; fire() }
            val file = Recitations.file(s, a)
            if (gen != generation) return@launch
            waiting = false
            if (file == null) {
                notice = "تعذّر تحميل تلاوة آية دون إنترنت، فتُخطّيت."
                fire()
                playAyah(gen)
                return@launch
            }
            exoFile = file
            val p = exoPlayer()
            p.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            p.prepare()
            p.playWhenReady = playing
            fire()
        }
    }

    /** The ayat of this track and the next two, fetched ahead. */
    private fun prefetch(from: Int) {
        val list = tracks.subList(from, minOf(from + 3, tracks.size)).flatMap { it.ayat }
        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            for ((s, a) in list) if (!Recitations.has(s, a)) Recitations.file(s, a)
        }
    }

    // MARK: the system

    private fun prepareSession() {
        if (ttsFailed) reinitTts() else ensureTts()
        requestFocus()
        acquireWake()
        if (!noisyRegistered) {
            ContextCompat.registerReceiver(ctx, noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
            noisyRegistered = true
        }
        if (controller == null) {
            // binding to the service makes the media session (and its notification) follow this player
            controller = runCatching {
                MediaController.Builder(ctx, SessionToken(ctx, ComponentName(ctx, ListenService::class.java))).buildAsync()
            }.getOrNull()
        }
    }

    private fun requestFocus() {
        if (focusRequest != null) return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener({ change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS -> { resumeOnFocusGain = false; if (playing) pause() }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> if (playing) { resumeOnFocusGain = true; pause() }
                    AudioManager.AUDIOFOCUS_GAIN -> if (resumeOnFocusGain) { resumeOnFocusGain = false; if (active && !playing) resume() }
                    else -> {}
                }
            }, handler)
            .build()
        focusRequest = req
        am.requestAudioFocus(req)
    }

    private fun abandonFocus() {
        val req = focusRequest ?: return
        focusRequest = null
        if (!resumeOnFocusGain) (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(req)
        else focusRequest = req // paused by a short interruption: keep waiting for the focus to return
    }

    private fun acquireWake() {
        val w = wakeLock ?: (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ilm:listen").also { it.setReferenceCounted(false); wakeLock = it }
        if (!w.isHeld) w.acquire(6 * 60 * 60 * 1000L)
    }

    private fun releaseWake() {
        wakeLock?.let { if (it.isHeld) it.release() }
    }

    /** Whether the notification permission was already asked once. */
    var notificationAsked: Boolean
        get() = Prefs.bool(CHANNEL_NOTE_ASKED)
        set(v) = Prefs.putBool(CHANNEL_NOTE_ASKED, v)
}

/** Text -> pieces of a size the phone's voice reads comfortably (a sentence or a few), so pause and resume are quick. */
internal object Speech {
    private val sentenceEnd = Regex("(?<=[.!?؟])\\s+")

    fun pieces(text: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        for (s in text.split(sentenceEnd)) {
            val t = s.trim()
            if (t.isEmpty()) continue
            if (sb.isNotEmpty() && sb.length + 1 + t.length > 280) { out.add(sb.toString()); sb.setLength(0) }
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(t)
            while (sb.length > 600) {
                var cut = sb.lastIndexOf(" ", 450)
                if (cut < 100) cut = 450
                out.add(sb.substring(0, cut).trim())
                sb.delete(0, cut)
                while (sb.isNotEmpty() && sb[0] == ' ') sb.deleteCharAt(0)
            }
        }
        if (sb.isNotBlank()) out.add(sb.toString().trim())
        return out
    }
}
