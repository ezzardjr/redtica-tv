package com.redtica.tv

import android.content.Context
import android.graphics.Color
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.RawResourceDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * Animación de inicio: video de RedTica (con audio) a pantalla completa.
 * Al terminar se difumina y deja ver el canal que ya cargó por detrás.
 * Cualquier tecla la salta (con el mismo difuminado).
 */
@UnstableApi
class IntroView(context: Context, private val isExit: Boolean = false, private val onDone: () -> Unit) : FrameLayout(context) {

    private var finished = false
    private var fading = false
    private val player = ExoPlayer.Builder(context).build()
    private val view = PlayerView(context).apply {
        useController = false
        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        setShutterBackgroundColor(Color.BLACK)
        this.player = this@IntroView.player
    }

    init {
        setBackgroundColor(Color.BLACK)
        isClickable = true
        addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        setOnClickListener { skip() }
    }

    fun start() {
        player.setMediaItem(MediaItem.fromUri(RawResourceDataSource.buildRawResourceUri(pickVideo())))
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                // Se espera al final real del video (voz completa); queda el último cuadro y se difumina
                if (state == Player.STATE_ENDED) { if (isExit) finish() else postDelayed({ fadeOut(1200) }, 400) }
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) { fadeOut(300) }
        })
        player.prepare()
        player.playWhenReady = true
        // Seguridad: el video dura ~10 s; si a los 14 s no terminó, no dejar la pantalla tapada
        postDelayed({ fadeOut(600) }, 14_000)
        postDelayed(stallCheck, 3_000)
    }

    /** TV con poco procesador: si el video deja de avanzar 2 s, se quita la animación. */
    private var lastPos = -1L
    private var stalledMs = 0L
    private val stallCheck: Runnable = object : Runnable {
        override fun run() {
            if (finished || fading) return
            val pos = player.currentPosition
            if (player.playbackState != Player.STATE_ENDED && pos == lastPos) stalledMs += 500 else stalledMs = 0
            lastPos = pos
            if (stalledMs >= 2_000) { fadeOut(500); return }
            postDelayed(this, 500)
        }
    }

    /** 4K si la pantalla es 4K y el decodificador lo soporta; 720p en TV de 720p; si no, 1080p. */
    private fun pickVideo(): Int {
        val k = screenIs4k() && decoderSupports4k()
        val low = screenMax() in 1..1900   // TV de 720p: video liviano
        return if (isExit) (if (k) R.raw.salida_4k else if (low) R.raw.salida_720 else R.raw.salida_1080)
        else (if (k) R.raw.intro_4k else if (low) R.raw.intro_720 else R.raw.intro_1080)
    }

    private fun screenMax(): Int = try {
        if (Build.VERSION.SDK_INT >= 23) {
            @Suppress("DEPRECATION")
            val d = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
            (d.supportedModes + d.mode).maxOf { maxOf(it.physicalWidth, it.physicalHeight) }
        } else 0
    } catch (e: Exception) { 0 }

    private fun screenIs4k(): Boolean = try {
        if (Build.VERSION.SDK_INT >= 23) {
            @Suppress("DEPRECATION")
            val d = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
            val best = (d.supportedModes + d.mode).maxOf { maxOf(it.physicalWidth, it.physicalHeight) }
            best >= 3800
        } else false
    } catch (e: Exception) { false }

    private fun decoderSupports4k(): Boolean = try {
        val f = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, 3840, 2160)
        f.setInteger(MediaFormat.KEY_FRAME_RATE, 24)
        MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(f) != null
    } catch (e: Exception) { false }

    /** Tecla del control: salta la animación. */
    fun skip() = fadeOut(if (isExit) 300 else 500)

    private fun fadeOut(ms: Long) {
        if (fading || finished) return
        fading = true
        animate().alpha(0f).setDuration(ms)
            .setUpdateListener { player.volume = alpha }
            .withEndAction { finish() }.start()
    }

    fun finish() {
        if (finished) return
        finished = true
        removeCallbacks(null)
        player.release()
        (parent as? android.view.ViewGroup)?.removeView(this)
        onDone()
    }
}
