package com.jamalmods.sor3

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

class GameActivity : AppCompatActivity(), SurfaceHolder.Callback {

    companion object {
        init {
            System.loadLibrary("retro_bridge")
        }
    }

    private external fun nativeLoadCore(corePath: String, filesDir: String): Boolean
    private external fun nativeLoadRom(romPath: String): Int
    private external fun nativeRunFrame()
    private external fun nativeSetSurface(surface: Surface?)
    private external fun nativeSetInput(mask: Int)
    private external fun nativeRelease()

    private var gameThread: Thread? = null
    @Volatile
    private var isRunning = false
    private var inputMask = 0
    private var audioTrack: AudioTrack? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_game)

        val surfaceView = findViewById<SurfaceView>(R.id.gameSurface)
        surfaceView.holder.addCallback(this)

        // الأسهم
        setupButton(R.id.btnUp, 1 shl 4)
        setupButton(R.id.btnDown, 1 shl 5)
        setupButton(R.id.btnLeft, 1 shl 6)
        setupButton(R.id.btnRight, 1 shl 7)

        // أزرار سيجا 6-button (A, B, C, X, Y, Z)
        setupButton(R.id.btnB, 1 shl 0)
        setupButton(R.id.btnA, 1 shl 1)
        setupButton(R.id.btnC, 1 shl 8)
        setupButton(R.id.btnX, 1 shl 9)
        setupButton(R.id.btnY, 1 shl 10)
        setupButton(R.id.btnZ, 1 shl 11)

        // MODE و START
        setupButton(R.id.btnMode, 1 shl 2)
        setupButton(R.id.btnStart, 1 shl 3)

        findViewById<Button>(R.id.btnMenu).setOnClickListener {
            finish()
        }

        val romFile = copyRomIfNeeded()
        val corePath = "${applicationInfo.nativeLibraryDir}/libgenesis_plus_gx.so"
        if (!nativeLoadCore(corePath, filesDir.absolutePath)) {
            Toast.makeText(this, "تعذر تشغيل النواة", Toast.LENGTH_LONG).show()
            return
        }

        val sampleRate = nativeLoadRom(romFile.absolutePath)
        if (sampleRate <= 0) {
            Toast.makeText(this, "تعذر تشغيل الروم", Toast.LENGTH_LONG).show()
            return
        }
        initAudio(sampleRate)
    }

    private fun initAudio(sampleRate: Int) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        audioTrack?.play()
    }

    // دالة تُستدعى مباشرة من C++ لإرسال الصوت
    fun writeAudio(samples: ShortArray, count: Int) {
        audioTrack?.write(samples, 0, count)
    }

    private fun copyRomIfNeeded(): File {
        val romFile = File(filesDir, "game.md")
        if (!romFile.exists()) {
            assets.open("game.md").use { input ->
                FileOutputStream(romFile).use { output ->
                    input.copyTo(output)
                }
            }
        }
        return romFile
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupButton(buttonId: Int, bitMask: Int) {
        val btn = findViewById<Button>(buttonId)
        btn.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    inputMask = inputMask or bitMask
                    nativeSetInput(inputMask)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_UP -> {
                    inputMask = inputMask and bitMask.inv()
                    nativeSetInput(inputMask)
                }
            }
            false
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        nativeSetSurface(holder.surface)
        if (!isRunning) {
            isRunning = true
            gameThread = Thread {
                val frameTimeNs = 16_666_667L
                while (isRunning) {
                    val start = System.nanoTime()
                    nativeRunFrame()
                    val elapsed = System.nanoTime() - start
                    val sleepMs = (frameTimeNs - elapsed) / 1_000_000L
                    if (sleepMs > 0) {
                        try { Thread.sleep(sleepMs) } catch (_: InterruptedException) {}
                    }
                }
            }.apply { start() }
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        nativeSetSurface(holder.surface)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        isRunning = false
        nativeSetSurface(null)
    }

    override fun onDestroy() {
        isRunning = false
        gameThread?.join(500)
        audioTrack?.stop()
        audioTrack?.release()
        audioTrack = null
        nativeRelease()
        super.onDestroy()
    }
}
