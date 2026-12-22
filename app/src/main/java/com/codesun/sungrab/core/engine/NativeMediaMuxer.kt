package com.codesun.sungrab.core.engine

import android.media.MediaCodec
import android.media.MediaExtractor as AndroidMediaExtractor
import android.media.MediaFormat as AndroidMediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/**
 * Losslessly merges separate video and audio elementary tracks (e.g. YouTube 1080p MP4 + M4A)
 * into a single playable container using Android's built-in MediaExtractor and MediaMuxer.
 * Requires zero external FFmpeg binaries and works across all ABIs.
 */
object NativeMediaMuxer {

    fun mux(videoFile: File, audioFile: File, outputFile: File, isWebm: Boolean = false): Result<File> {
        return runCatching {
            val muxerFormat = if (isWebm) {
                MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
            } else {
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            }

            val videoExtractor = AndroidMediaExtractor()
            val audioExtractor = AndroidMediaExtractor()
            var muxer: MediaMuxer? = null

            try {
                videoExtractor.setDataSource(videoFile.absolutePath)
                audioExtractor.setDataSource(audioFile.absolutePath)

                val videoTrackIdx = findTrack(videoExtractor, "video/")
                    ?: error("No video track found in downloaded stream.")
                val audioTrackIdx = findTrack(audioExtractor, "audio/")
                    ?: error("No audio track found in downloaded stream.")

                videoExtractor.selectTrack(videoTrackIdx)
                audioExtractor.selectTrack(audioTrackIdx)

                val videoFormat = videoExtractor.getTrackFormat(videoTrackIdx)
                val audioFormat = audioExtractor.getTrackFormat(audioTrackIdx)

                muxer = MediaMuxer(outputFile.absolutePath, muxerFormat)
                val outVideoTrack = muxer.addTrack(videoFormat)
                val outAudioTrack = muxer.addTrack(audioFormat)
                muxer.start()

                copyTrack(videoExtractor, muxer, outVideoTrack, videoFormat)
                copyTrack(audioExtractor, muxer, outAudioTrack, audioFormat)

                muxer.stop()
                outputFile
            } finally {
                runCatching { videoExtractor.release() }
                runCatching { audioExtractor.release() }
                runCatching { muxer?.release() }
            }
        }
    }

    private fun findTrack(extractor: AndroidMediaExtractor, mimePrefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(AndroidMediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith(mimePrefix)) return i
        }
        return null
    }

    private fun copyTrack(
        extractor: AndroidMediaExtractor,
        muxer: MediaMuxer,
        outTrackIndex: Int,
        format: AndroidMediaFormat
    ) {
        val maxInputSize = if (format.containsKey(AndroidMediaFormat.KEY_MAX_INPUT_SIZE)) {
            format.getInteger(AndroidMediaFormat.KEY_MAX_INPUT_SIZE).coerceIn(64 * 1024, 4 * 1024 * 1024)
        } else {
            1024 * 1024
        }
        val buffer = ByteBuffer.allocate(maxInputSize)
        val bufferInfo = MediaCodec.BufferInfo()
        var lastPtsUs = -1L

        while (true) {
            bufferInfo.offset = 0
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break

            val rawPts = extractor.sampleTime
            bufferInfo.size = sampleSize
            bufferInfo.presentationTimeUs = if (rawPts > lastPtsUs) rawPts else (lastPtsUs + 1L)
            lastPtsUs = bufferInfo.presentationTimeUs
            bufferInfo.flags = if ((extractor.sampleFlags and AndroidMediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                MediaCodec.BUFFER_FLAG_KEY_FRAME
            } else {
                0
            }

            muxer.writeSampleData(outTrackIndex, buffer, bufferInfo)
            extractor.advance()
        }
    }
}
