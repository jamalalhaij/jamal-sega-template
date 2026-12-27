package com.jamalmods.sor3

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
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
        private const val MASK_B = 1 shl 0
        private const val MASK_A = 1 shl 1
        private const val MASK_MODE = 1 shl 2
        private const val MASK_START = 1 shl 3
        private const val MASK_UP = 1 shl 4
        private const val MASK_DOWN = 1 shl 5
        private const val MASK_LEFT = 1 shl 6
        private const val MASK_RIGHT = 1 shl 7
        private const val MASK_C = 1 shl 8
        private const val MASK_X = 1 shl 9
        private const val MASK_Y = 1 shl 10
        private const val MASK_Z = 1 shl 11
        private const val DPAD_ALL_MASK = MASK_UP or MASK_DOWN or MASK_LEFT or MASK_RIGHT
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
    private var dpadMask = 0
    private var audioTrack: AudioTrack? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_game)

        val surfaceView = findViewById<SurfaceView>(R.id.gameSurface)
        surfaceView.holder.addCallback(this)

        // تفعيل السحب الحر على الأسهم (يدعم الانتقال بين الاتجاهات بدون رفع الإصبع + الزوايا)
        setupDpadSlide(findViewById(R.id.dpadContainer))

        // أزرار سيجا 6-button (A, B, C, X, Y, Z)
        setupButton(R.id.btnB, MASK_B)
        setupButton(R.id.btnA, MASK_A)
        setupButton(R.id.btnC, MASK_C)
        setupButton(R.id.btnX, MASK_X)
        setupButton(R.id.btnY, MASK_Y)
        setupButton(R.id.btnZ, MASK_Z)

        // MODE و START
        setupButton(R.id.btnMode, MASK_MODE)
        setupButton(R.id.btnStart, MASK_START)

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
        val builder = AudioTrack.Builder()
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
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }

        audioTrack = builder.build()
        audioTrack?.play()
    }

    // دالة تُستدعى مباشرة من C++ لإرسال الصوت بأقل تأخير ممكن
    fun writeAudio(samples: ShortArray, count: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            audioTrack?.write(samples, 0, count, AudioTrack.WRITE_NON_BLOCKING)
        } else {
            audioTrack?.write(samples, 0, count)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDpadSlide(dpadView: View) {
        dpadView.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_POINTER_DOWN -> {
                    val cx = v.width / 2f
                    val cy = v.height / 2f
                    val dx = event.x - cx
                    val dy = event.y - cy
                    val deadZone = v.width * 0.12f

                    var newDpad = 0
                    if (dx < -deadZone) newDpad = newDpad or MASK_LEFT
                    if (dx > deadZone) newDpad = newDpad or MASK_RIGHT
                    if (dy < -deadZone) newDpad = newDpad or MASK_UP
                    if (dy > deadZone) newDpad = newDpad or MASK_DOWN

                    if (newDpad != dpadMask) {
                        dpadMask = newDpad
                        inputMask = (inputMask and DPAD_ALL_MASK.inv()) or dpadMask
                        nativeSetInput(inputMask)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dpadMask = 0
                    inputMask = inputMask and DPAD_ALL_MASK.inv()
                    nativeSetInput(inputMask)
                }
            }
            true
        }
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
