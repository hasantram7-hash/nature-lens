package com.example.core.identification

import android.content.Context
import android.os.SystemClock
import com.example.core.model.ConfidenceTier
import com.example.core.model.IdentificationCandidate
import com.example.core.model.IdentificationOutcome
import com.example.core.model.ImageQualityReport
import com.example.core.model.Kingdom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * Genuine on-device LiteRT 1.4.2 inference wrapper for Google AIY Apache-2.0 models:
 * - plants_v1.tflite  (2,101 plant species + 1 background class 'None', input [1,224,224,3] UINT8)
 * - insects_v1.tflite (1,021 insect species + 1 background class 'None', input [1,224,224,3] UINT8)
 */
class LiteRtClassifier(
    private val context: Context,
    private val commonNameLookup: (String) -> String?
) {
    private val mutex = Mutex()
    private var plantInterpreter: Interpreter? = null
    private var insectInterpreter: Interpreter? = null
    private var plantLabels: List<String> = emptyList()
    private var insectLabels: List<String> = emptyList()

    suspend fun classify(
        kingdom: Kingdom,
        inputBuffer: ByteBuffer,
        qualityReport: ImageQualityReport,
        topK: Int = 5
    ): IdentificationOutcome = withContext(Dispatchers.Default) {
        mutex.withLock {
            val start = SystemClock.elapsedRealtime()
            val (interpreter, labels, modelName, version) = when (kingdom) {
                Kingdom.PLANT -> {
                    val interp = plantInterpreter ?: createInterpreter(PLANT_MODEL_PATH).also {
                        plantInterpreter = it
                    }
                    if (plantLabels.isEmpty()) plantLabels = loadLabels(PLANT_LABELS_PATH)
                    ModelBundle(interp, plantLabels, PLANT_MODEL_DISPLAY, "v1.3 · Apache 2.0")
                }
                Kingdom.INSECT -> {
                    val interp = insectInterpreter ?: createInterpreter(INSECT_MODEL_PATH).also {
                        insectInterpreter = it
                    }
                    if (insectLabels.isEmpty()) insectLabels = loadLabels(INSECT_LABELS_PATH)
                    ModelBundle(interp, insectLabels, INSECT_MODEL_DISPLAY, "v1.3 · Apache 2.0")
                }
            }

            val outputSize = labels.size
            val outputArray = Array(1) { ByteArray(outputSize) }
            inputBuffer.rewind()
            interpreter.run(inputBuffer, outputArray)
            val raw = outputArray[0]

            // Exact dequantization from model metadata: scale = 1/256 (0.00390625), zero_point = 0
            val probabilities = FloatArray(raw.size) { i -> (raw[i].toInt() and 0xFF) / 256.0f }

            val backgroundIdx = labels.indexOfLast {
                it.equals("None", ignoreCase = true) || it.equals("__background__", ignoreCase = true)
            }
            val backgroundProb = if (backgroundIdx in probabilities.indices) probabilities[backgroundIdx] else 0f

            val ranked = probabilities.indices
                .asSequence()
                .filter { it != backgroundIdx }
                .map { idx ->
                    val sciName = labels.getOrElse(idx) { "Unknown" }.trim()
                    IdentificationCandidate(
                        scientificName = sciName,
                        commonName = commonNameLookup(sciName),
                        score = probabilities[idx],
                        modelIndex = idx
                    )
                }
                .filter { it.scientificName.isNotBlank() && !it.scientificName.equals("None", true) }
                .sortedByDescending { it.score }
                .take(topK)
                .toList()

            val topScore = ranked.firstOrNull()?.score ?: 0f
            val runnerUpScore = ranked.getOrNull(1)?.score ?: 0f
            val tier = ConfidenceTier.fromScore(topScore, runnerUpScore, backgroundProb)
            val elapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)

            IdentificationOutcome(
                kingdom = kingdom,
                modelName = modelName,
                modelVersion = version,
                inferenceTimeMs = elapsed,
                confidenceTier = tier,
                backgroundProbability = backgroundProb,
                candidates = ranked,
                qualityReport = qualityReport
            )
        }
    }

    fun close() {
        runCatching { plantInterpreter?.close() }
        runCatching { insectInterpreter?.close() }
        plantInterpreter = null
        insectInterpreter = null
    }

    private fun createInterpreter(assetPath: String): Interpreter {
        val modelBuffer = loadMappedAsset(assetPath)
        val options = Interpreter.Options().apply {
            setNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
        }
        return Interpreter(modelBuffer, options)
    }

    private fun loadMappedAsset(assetPath: String): MappedByteBuffer {
        val afd = context.assets.openFd(assetPath)
        FileInputStream(afd.fileDescriptor).use { input ->
            val channel = input.channel
            return channel.map(FileChannel.MapMode.READ_ONLY, afd.startOffset, afd.declaredLength)
        }
    }

    private fun loadLabels(assetPath: String): List<String> =
        context.assets.open(assetPath).bufferedReader().useLines { seq ->
            seq.map { it.trim() }.filter { it.isNotEmpty() }.toList()
        }

    private data class ModelBundle(
        val interpreter: Interpreter,
        val labels: List<String>,
        val displayName: String,
        val version: String
    )

    companion object {
        const val PLANT_MODEL_PATH = "models/plants_v1.tflite"
        const val PLANT_LABELS_PATH = "models/plants_v1_labels.txt"
        const val INSECT_MODEL_PATH = "models/insects_v1.tflite"
        const val INSECT_LABELS_PATH = "models/insects_v1_labels.txt"
        const val PLANT_MODEL_DISPLAY = "AIY Plants Classifier"
        const val INSECT_MODEL_DISPLAY = "AIY Insects Classifier"
        const val INPUT_SIZE = 224
    }
}
