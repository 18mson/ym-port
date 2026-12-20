package com.ymport

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.ytm_core.CoreSingModel
import uniffi.ytm_core.CoreSingStatus
import uniffi.ytm_core.singCancelDownload
import uniffi.ytm_core.singDownloadModel
import uniffi.ytm_core.singGetStatus
import uniffi.ytm_core.singInit
import uniffi.ytm_core.singModels
import uniffi.ytm_core.singRemoveDownload
import uniffi.ytm_core.singSeparateSegment
import uniffi.ytm_core.singSetModel
import uniffi.ytm_core.singUnload
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/** The models' segment length at 44.1 kHz (both MDX-Net models: 1024 * (256 - 1)). */
internal const val SING_SEG_44K = 261120

/** Segment length in frames at [rate] Hz, scaling the models' 44.1 kHz segment. */
internal fun singSegLenAt(rate: Int): Int =
    (SING_SEG_44K.toDouble() * rate / 44_100.0).roundToInt().coerceAtLeast(1024)

/**
 * Raised-cosine fades over [ov] samples at both ends, flat between — upstream
 * `sing::source::ola_window`. Adjacent segments (step = len - ov) fade into each
 * other; overlap-add normalizes by the window sum anyway.
 */
internal fun singOlaWindow(len: Int, ov: Int): FloatArray {
    val w = FloatArray(len) { 1f }
    val n = minOf(ov, len / 2)
    if (n <= 0) return w
    for (i in 0 until n) {
        val v = (0.5 - 0.5 * cos(PI * (i + 0.5) / ov)).toFloat().coerceAtLeast(1e-4f)
        w[i] = v
        w[len - 1 - i] = v
    }
    return w
}

/** Output sample: the mix with [vocalKept] of the vocal left in (`x - gain * vocal`). */
internal fun singMix(mix: Float, vocal: Float, vocalKept: Float): Float =
    mix - (1f - vocalKept.coerceIn(0f, 1f)) * vocal

/** Sing's settings, as persisted (upstream defaults: on-carrying level 30%). */
object SingSettings {
    const val DEFAULT_LEVEL = 30
    const val DEFAULT_MODEL = "kim_vocal_2"

    fun prefs(context: Context) =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun on(context: Context): Boolean = prefs(context).getBoolean("sing_on", false)
    fun level(context: Context): Int =
        prefs(context).getInt("sing_level", DEFAULT_LEVEL).coerceIn(0, 100)
    fun model(context: Context): String =
        prefs(context).getString("sing_model", DEFAULT_MODEL) ?: DEFAULT_MODEL

    fun save(context: Context, on: Boolean, level: Int, model: String) {
        prefs(context).edit()
            .putBoolean("sing_on", on)
            .putInt("sing_level", level.coerceIn(0, 100))
            .putString("sing_model", model)
            .apply()
    }
}

/**
 * The core's in-process Sing engine: ONNX Runtime is bundled in the APK (Gradle
 * `onnxruntime-android`) and loaded here through the Rust core; the model is
 * downloaded on demand like upstream. Every call is blocking/CPU work — keep off
 * the main and audio threads (the preparation thread and settings use it).
 */
object SingEngine {

    @Volatile
    private var initialized = false

    /** Load the bundled ONNX Runtime and point the core at it. Best-effort. */
    fun init(context: Context) {
        if (initialized) return
        try {
            System.loadLibrary("onnxruntime")
        } catch (e: Exception) {
            AppLog.swallowed("sing-load-library", e)
        }
        val libDir = context.applicationInfo.nativeLibraryDir
        val arg = if (libDir != null && File(libDir, "libonnxruntime.so").isFile) libDir else ""
        try {
            initialized = singInit(arg)
            if (!initialized) AppLog.w("sing-init", "core singInit refused the library dir")
        } catch (e: Exception) {
            AppLog.swallowed("sing-init", e)
        }
    }

    fun models(): List<CoreSingModel> = try {
        singModels()
    } catch (e: Exception) {
        AppLog.swallowed("sing-models", e)
        emptyList()
    }

    fun status(): CoreSingStatus? = try {
        singGetStatus()
    } catch (e: Exception) {
        AppLog.swallowed("sing-status", e)
        null
    }

    fun setModel(id: String) {
        try {
            singSetModel(id)
        } catch (e: Exception) {
            AppLog.swallowed("sing-set-model", e)
        }
    }

    /** Blocking until the model download finishes, is cancelled, or fails. */
    fun downloadModel(): CoreSingStatus? = try {
        singDownloadModel()
    } catch (e: Exception) {
        AppLog.swallowed("sing-download", e)
        null
    }

    fun cancelDownload() {
        try {
            singCancelDownload()
        } catch (e: Exception) {
            AppLog.swallowed("sing-cancel", e)
        }
    }

    fun removeDownload(): CoreSingStatus? = try {
        singRemoveDownload()
    } catch (e: Exception) {
        AppLog.swallowed("sing-remove", e)
        null
    }

    fun unload() {
        try {
            singUnload()
        } catch (e: Exception) {
            AppLog.swallowed("sing-unload", e)
        }
    }

    /** Separate one segment (frames at [rate]); returns the vocal's L/R samples. */
    fun separateSegment(rate: Int, left: FloatArray, right: FloatArray): Pair<FloatArray, FloatArray> {
        val res = singSeparateSegment(rate.toLong(), left.toList(), right.toList())
        if (!res.ok) throw IllegalStateException(res.error.ifBlank { "Sing separation failed" })
        return res.left.toFloatArray() to res.right.toFloatArray()
    }
}

/**
 * Makes a Sing-processed copy of a song ahead of playback, the Android shape of
 * upstream's feeder: decode the song (a second copy, via MediaExtractor), cut it
 * into the model's segments (25% overlap), separate each through the core, and
 * overlap-add the vocals into a WAV at the chosen vocal level. Playback of the
 * original carries on meanwhile; the app swaps to the rendered file at the same
 * position once it's ready.
 */
object SingPrep {

    fun cacheDir(context: Context): File = File(context.cacheDir, "sing").apply { mkdirs() }

    /** The rendered file for a track/level/model, or null when not made yet. */
    fun cached(context: Context, trackId: String, level: Int, modelId: String): File? {
        val f = File(cacheDir(context), fileName(trackId, level, modelId))
        return f.takeIf { it.isFile && it.length() > 44 }
    }

    internal fun fileName(trackId: String, level: Int, modelId: String): String {
        val safe = trackId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
        return "$safe-$modelId-$level.wav"
    }

    /**
     * Prepare (or fetch from cache) the Sing render of [sourceUri] for [trackId]
     * at [levelPercent] vocal kept with [modelId]. Null when cancelled; throws on
     * decode/separation failure (the caller then plays the original). Progress is
     * 0..1 across decode (0–0.1), separation (0.1–0.9) and mix (0.9–1).
     */
    suspend fun prepare(
        context: Context,
        trackId: String,
        sourceUri: String,
        levelPercent: Int,
        modelId: String,
        onProgress: (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): File? = withContext(Dispatchers.IO) {
        cached(context, trackId, levelPercent, modelId)?.let { return@withContext it }

        val work = File(cacheDir(context).parentFile, "sing-prep/${fileName(trackId, levelPercent, modelId).removeSuffix(".wav")}")
        work.mkdirs()
        val mixRaw = File(work, "mix.raw")
        val vocRaw = File(work, "vocal.raw")
        val outTmp = File(work, "out.wav")
        try {
            val (rate, frames) = decodeToRaw(context, sourceUri, mixRaw, isCancelled) { p ->
                onProgress(p * 0.1f)
            }
            if (isCancelled()) return@withContext null
            if (frames <= 0) throw IllegalStateException("no audio decoded")
            separateToVocalRaw(mixRaw, vocRaw, rate, frames, isCancelled) { p ->
                onProgress(0.1f + p * 0.8f)
            }
            if (isCancelled()) return@withContext null
            mixToWav(mixRaw, vocRaw, outTmp, rate, levelPercent / 100f, isCancelled) { p ->
                onProgress(0.9f + p * 0.1f)
            }
            if (isCancelled()) return@withContext null
            val dest = File(cacheDir(context), fileName(trackId, levelPercent, modelId))
            if (dest.exists()) dest.delete()
            if (!outTmp.renameTo(dest)) {
                outTmp.copyTo(dest, overwrite = true)
                outTmp.delete()
            }
            // One song's render is enough disk; older renders go.
            cacheDir(context).listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(".wav") && f.absolutePath != dest.absolutePath) f.delete()
            }
            dest
        } catch (e: Cancelled) {
            null
        } catch (e: CancellationException) {
            throw e
        } finally {
            mixRaw.delete()
            vocRaw.delete()
            outTmp.delete()
            work.delete()
        }
    }

    private class Cancelled : Exception("sing preparation cancelled")

    private fun checkCancelled(isCancelled: () -> Boolean) {
        if (isCancelled()) throw Cancelled()
    }

    /** Decode [sourceUri] to interleaved stereo float32 LE in [out]; returns (rate, frames). */
    private fun decodeToRaw(
        context: Context,
        sourceUri: String,
        out: File,
        isCancelled: () -> Boolean,
        onProgress: (Float) -> Unit
    ): Pair<Int, Long> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, Uri.parse(sourceUri), null)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            val fmt = format ?: throw IllegalStateException("no audio track in source")
            extractor.selectTrack(trackIndex)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: throw IllegalStateException("audio track without MIME")
            val dec = MediaCodec.createDecoderByType(mime)
            codec = dec
            dec.configure(fmt, null, null, 0)
            dec.start()

            val rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
            val encoding = if (fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                fmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                -1 // unknown: sniff from the output format below
            }

            val outStream = DataOutputStream(BufferedOutputStream(FileOutputStream(out)))
            var frames = 0L
            var inputDone = false
            var outputDone = false
            val info = MediaCodec.BufferInfo()
            var outEncoding = encoding
            val totalUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else -1L
            while (!outputDone) {
                checkCancelled(isCancelled)
                if (!inputDone) {
                    val inIndex = dec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val inBuf = dec.getInputBuffer(inIndex)!!
                        val size = extractor.readSampleData(inBuf, 0)
                        if (size < 0) {
                            dec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            dec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIndex = dec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val of = dec.outputFormat
                        if (of.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            outEncoding = of.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                        if (outEncoding == -1) {
                            // Android decoders output float or 16-bit PCM; assume float
                            // only when the format says so, else 16-bit (the common case).
                            outEncoding = AudioFormat.ENCODING_PCM_16BIT
                        }
                    }
                    outIndex >= 0 -> {
                        val buf = dec.getOutputBuffer(outIndex)!!
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        val floats = decodePcmFrames(buf, outEncoding, channels)
                        if (floats.isNotEmpty()) {
                            // floats are interleaved at the source channel count; write stereo.
                            val le = ByteBuffer.allocate(floats.size / channels * 2 * 4).order(ByteOrder.LITTLE_ENDIAN)
                            var i = 0
                            while (i < floats.size) {
                                val l = floats[i]
                                val r = if (channels >= 2) floats[i + 1] else floats[i]
                                le.putFloat(l)
                                le.putFloat(r)
                                i += channels
                            }
                            le.flip()
                            outStream.write(le.array(), 0, le.remaining())
                            frames += (floats.size / channels)
                            if (totalUs > 0) {
                                onProgress((info.presentationTimeUs.toFloat() / totalUs).coerceIn(0f, 1f))
                            }
                        }
                        dec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
            outStream.flush()
            outStream.close()
            return rate to frames
        } catch (e: Cancelled) {
            throw e
        } finally {
            try {
                codec?.stop()
            } catch (e: Exception) { }
            try {
                codec?.release()
            } catch (e: Exception) { }
            extractor.release()
        }
    }

    /** Interleaved float samples from a decoded PCM buffer at [encoding]/[channels]. */
    internal fun decodePcmFrames(buf: ByteBuffer, encoding: Int, channels: Int): FloatArray {
        val bytes = buf.remaining()
        return when (encoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val view = buf.order(ByteOrder.LITTLE_ENDIAN)
                FloatArray(bytes / 4) { view.getFloat(it * 4) }
            }
            AudioFormat.ENCODING_PCM_16BIT -> {
                val view = buf.order(ByteOrder.LITTLE_ENDIAN)
                FloatArray(bytes / 2) { view.getShort(it * 2) / 32768f }
            }
            else -> throw IllegalStateException("unsupported decoded PCM encoding $encoding")
        }
    }

    /** Separate [mixRaw]'s segments; the overlap-added vocal lands in [vocRaw]. */
    private fun separateToVocalRaw(
        mixRaw: File,
        vocRaw: File,
        rate: Int,
        totalFrames: Long,
        isCancelled: () -> Boolean,
        onProgress: (Float) -> Unit
    ) {
        val seg = singSegLenAt(rate)
        val ov = (seg * 0.25).roundToInt()
        val step = (seg - ov).coerceAtLeast(1)
        val window = singOlaWindow(seg, ov)
        val accL = FloatArray(seg)
        val accR = FloatArray(seg)
        val wsum = FloatArray(seg)
        val readBuf = ByteBuffer.allocate(seg * 2 * 4).order(ByteOrder.LITTLE_ENDIAN)

        RandomAccessFile(mixRaw, "r").use { raf ->
            BufferedOutputStream(FileOutputStream(vocRaw)).use { out ->
                val vocBytes = ByteBuffer.allocate(seg * 2 * 4).order(ByteOrder.LITTLE_ENDIAN)
                var pos = 0L
                var written = 0L
                val left = FloatArray(seg)
                val right = FloatArray(seg)
                while (pos < totalFrames) {
                    checkCancelled(isCancelled)
                    val want = minOf(seg.toLong(), totalFrames - pos).toInt()
                    readBuf.clear()
                    readBuf.limit(want * 2 * 4)
                    raf.seek(pos * 2 * 4)
                    var read = 0
                    while (read < want * 2 * 4) {
                        val n = raf.read(readBuf.array(), read, want * 2 * 4 - read)
                        if (n < 0) break
                        read += n
                    }
                    readBuf.position(0)
                    for (i in 0 until seg) {
                        if (i < want) {
                            left[i] = readBuf.getFloat(i * 8)
                            right[i] = readBuf.getFloat(i * 8 + 4)
                        } else {
                            left[i] = 0f
                            right[i] = 0f
                        }
                    }
                    val (vocL, vocR) = SingEngine.separateSegment(rate, left, right)
                    for (i in 0 until seg) {
                        val w = window[i]
                        accL[i] += (if (i < vocL.size) vocL[i] else 0f) * w
                        accR[i] += (if (i < vocR.size) vocR[i] else 0f) * w
                        wsum[i] += w
                    }
                    val remaining = totalFrames - written
                    val finalize = if (pos + seg >= totalFrames) remaining.toInt() else step
                    vocBytes.clear()
                    for (i in 0 until finalize) {
                        val w = wsum[i].coerceAtLeast(1e-8f)
                        vocBytes.putFloat(accL[i] / w)
                        vocBytes.putFloat(accR[i] / w)
                    }
                    vocBytes.flip()
                    out.write(vocBytes.array(), 0, vocBytes.remaining())
                    written += finalize
                    if (finalize <= 0) break
                    System.arraycopy(accL, step, accL, 0, seg - step)
                    System.arraycopy(accR, step, accR, 0, seg - step)
                    System.arraycopy(wsum, step, wsum, 0, seg - step)
                    accL.fill(0f, seg - step, seg)
                    accR.fill(0f, seg - step, seg)
                    wsum.fill(0f, seg - step, seg)
                    pos += step
                    if (totalFrames > 0) onProgress((pos.toFloat() / totalFrames).coerceIn(0f, 1f))
                }
                out.flush()
            }
        }
    }

    /** [mixRaw] minus the kept-back vocal, as 16-bit stereo WAV at [rate]. */
    private fun mixToWav(
        mixRaw: File,
        vocRaw: File,
        out: File,
        rate: Int,
        vocalKept: Float,
        isCancelled: () -> Boolean,
        onProgress: (Float) -> Unit
    ) {
        val blockFrames = 8192
        val mixBuf = ByteBuffer.allocate(blockFrames * 2 * 4).order(ByteOrder.LITTLE_ENDIAN)
        val vocBuf = ByteBuffer.allocate(blockFrames * 2 * 4).order(ByteOrder.LITTLE_ENDIAN)
        var dataBytes = 0L
        RandomAccessFile(out, "rw").use { raf ->
            raf.setLength(0)
            raf.write(ByteArray(44)) // header placeholder, patched below
            RandomAccessFile(mixRaw, "r").use { mix ->
                RandomAccessFile(vocRaw, "r").use { voc ->
                    val totalFrames = mix.length() / 8
                    var done = 0L
                    val shorts = ByteBuffer.allocate(blockFrames * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
                    while (true) {
                        checkCancelled(isCancelled)
                        mixBuf.clear()
                        vocBuf.clear()
                        val readMix = readUpTo(mix, mixBuf)
                        if (readMix <= 0) break
                        voc.seek(mix.filePointer - readMix)
                        var readVoc = 0
                        while (readVoc < readMix) {
                            val n = voc.read(vocBuf.array(), readVoc, readMix - readVoc)
                            if (n < 0) break
                            readVoc += n
                        }
                        vocBuf.position(0)
                        vocBuf.limit(readVoc)
                        mixBuf.position(0)
                        shorts.clear()
                        val frames = readMix / 8
                        val vocFrames = readVoc / 8
                        for (i in 0 until frames) {
                            val ml = mixBuf.getFloat(i * 8)
                            val mr = mixBuf.getFloat(i * 8 + 4)
                            val vl = if (i < vocFrames) vocBuf.getFloat(i * 8) else 0f
                            val vr = if (i < vocFrames) vocBuf.getFloat(i * 8 + 4) else 0f
                            shorts.putShort((singMix(ml, vl, vocalKept).coerceIn(-1f, 1f) * 32767f).roundToInt().toShort())
                            shorts.putShort((singMix(mr, vr, vocalKept).coerceIn(-1f, 1f) * 32767f).roundToInt().toShort())
                        }
                        shorts.flip()
                        raf.write(shorts.array(), 0, shorts.remaining())
                        dataBytes += shorts.remaining()
                        done += frames
                        if (totalFrames > 0) onProgress((done.toFloat() / totalFrames).coerceIn(0f, 1f))
                    }
                }
            }
            raf.seek(0)
            raf.write(wavHeader(rate, dataBytes))
        }
    }

    private fun readUpTo(raf: RandomAccessFile, buf: ByteBuffer): Int {
        var read = 0
        while (read < buf.capacity()) {
            val n = raf.read(buf.array(), read, buf.capacity() - read)
            if (n < 0) break
            read += n
        }
        buf.position(0)
        buf.limit(read)
        return read
    }

    /** A canonical 44-byte PCM WAV header for [dataBytes] of stereo 16-bit audio. */
    internal fun wavHeader(rate: Int, dataBytes: Long): ByteArray {
        val b = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray())
        b.putInt((36 + dataBytes).toInt())
        b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray())
        b.putInt(16)
        b.putShort(1) // PCM
        b.putShort(2) // stereo
        b.putInt(rate)
        b.putInt(rate * 4) // byte rate: 2ch * 2 bytes
        b.putShort(4) // block align
        b.putShort(16) // bits per sample
        b.put("data".toByteArray())
        b.putInt(dataBytes.toInt())
        return b.array()
    }
}
