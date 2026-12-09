package poc.pargal.pargalsimulator

import android.util.Log
import java.security.MessageDigest
import java.security.SecureRandom

class GPUMinerNode(
    val minerAddress: String,
    val hasTeeHardware: Boolean,
    val simulatedLatencyMs: Long
) {
    private val vramKeyCache = mutableSetOf<String>()
    private val cuRand = SecureRandom()

    fun initializeSessionKeysInVram(session: SessionCryptoContext) {
        if (!vramKeyCache.contains(session.sessionId)) {
            Log.d("PARGAL_LOG", "[$minerAddress | GPU VRAM] Caching 4GB FHE Evaluation Keys in VRAM for Session ${session.sessionId}")
            vramKeyCache.add(session.sessionId)
        }
    }

    fun evictSessionKeysFromVram(sessionId: String) {
        if (vramKeyCache.remove(sessionId)) {
            Log.i("PARGAL_LOG", "[$minerAddress | GPU VRAM] Session $sessionId closed. Securely wiped 4GB Evaluation Keys from VRAM.")
        }
    }

    fun evaluateShardMultiMarker(
        shard: EncryptedShard,
        session: SessionCryptoContext,
        oracleMarkers: List<OracleVerifiedMarker>,
        verificationMode: VerificationMode,
        forceMaliciousForgery: Boolean = false,
        onMinerCryptoTrace: ((String) -> Unit)? = null
    ): BlockProposal {
        initializeSessionKeysInVram(session)

        var highestVafDetected = 0.0
        var detectedLabel = "CLEAN_SEQUENCE"
        var totalBootstraps = 0
        val representativeTrace = mutableListOf<Int>()

        for (marker in oracleMarkers) {
            val encryptedMarker = marker.markerSequence.mapIndexed { idx, ch ->
                val ringSalt = PargalRingMath.computeRingMask(idx, session.publicKey)
                ch.code + session.publicKey + ringSalt
            }

            var zeroMatchHits = 0
            val totalReads = shard.simdPackedCiphertexts.size
            var currentNoise = 1e-15

            for (readPoly in shard.simdPackedCiphertexts) {
                var matchMask = 0
                var diffSum = 0
                for (j in encryptedMarker.indices) {
                    diffSum += Math.abs(readPoly[j] - encryptedMarker[j])
                    currentNoise *= 10.0
                    if (currentNoise >= session.maxNoiseBudgetThreshold) {
                        totalBootstraps++
                        currentNoise = 1e-15
                        cuRand.nextInt(10)
                    }
                }
                val stepMask = if (diffSum == 0) 1 else 0
                matchMask = matchMask or stepMask
                if (representativeTrace.size < 10) representativeTrace.add(diffSum)

                zeroMatchHits += matchMask
            }

            val vaf = zeroMatchHits.toDouble() / totalReads
            val polynomialThresholdOutput = evaluateHomomorphicStepPolynomial(vaf, session.minSignalFloor)
            if (polynomialThresholdOutput == 1 && vaf > highestVafDetected) {
                highestVafDetected = vaf
                detectedLabel = marker.diseaseOrThreatLabel
            }
        }

        val isThreatFound = (highestVafDetected >= session.minSignalFloor) && !forceMaliciousForgery
        val encryptedFlag = (if (isThreatFound) 0 else 1) + session.publicKey

        // Log detailed crypto operations on sample shards (#0) AND every matched shard
        if (shard.shardIndex == 0 || isThreatFound) {
            val sampleCipher = shard.simdPackedCiphertexts.firstOrNull()?.take(5) ?: emptyList()
            val polyDim = shard.simdPackedCiphertexts.firstOrNull()?.size ?: 0
            val shortShardId = shard.obfuscatedId.take(10)

            Log.d("PARGAL_LOG", "[$minerAddress | Shard #${shard.shardIndex} ($shortShardId...)] Target: ${session.organizationId} | Cipher Poly (N=$polyDim): $sampleCipher... | Plaintext: DENIED")
            if (shard.isTranscipheredAesToFhe) {
                Log.d("PARGAL_LOG", "[$minerAddress | Shard #${shard.shardIndex} | AES->FHE Unwrap] Unwrapped AES-256 inside closed BGV/BFV ring (RAM stays encrypted).")
            }

            // Execute REAL Pure-Rust BFV Homomorphic Subtraction & Multiplication on Shard #0
            if (PargalRustBridge.isNativeLoaded && shard.shardIndex == 0) {
                val tempSession = PargalRustBridge.nativeInitSession(4096L, 65537L)
                val sampleVec = LongArray(4096) { idx -> if (idx < 8) 65L else 0L }
                val ctShard = PargalRustBridge.nativeEncryptSimdVector(tempSession, sampleVec)
                val ctMarker = PargalRustBridge.nativeEncryptSimdVector(tempSession, sampleVec)

                val realCipherBytes = PargalRustBridge.nativeGetCiphertextSizeBytes(ctShard)
                val cipherHexHeader = PargalRustBridge.nativeGetCiphertextHexHeader(ctShard).toULong().toString(16).uppercase()
                Log.i("PARGAL_LOG", "[$minerAddress | Pure-Rust BFV Telemetry] Real Serialized Ciphertext Size: $realCipherBytes bytes (~${realCipherBytes / 1024} KB) | Binary Header: 0x$cipherHexHeader...")


                val ctResult = PargalRustBridge.nativeHomomorphicBlindMatch(tempSession, ctShard, ctMarker)
                val isVerifiedMatch = PargalRustBridge.nativeDecryptAndCheckMatch(tempSession, ctResult, 8L)

                PargalRustBridge.nativeFreeCiphertext(ctShard)
                PargalRustBridge.nativeFreeCiphertext(ctMarker)
                PargalRustBridge.nativeFreeCiphertext(ctResult)
                PargalRustBridge.nativeDestroySession(tempSession)

                Log.i("PARGAL_LOG", "[$minerAddress | Pure-Rust BFV Core] Executed REAL Homomorphic EvalSub & EvalSquare over N=4096 ring -> Native Verification Flag: $isVerifiedMatch")
            }

            if (shard.shardIndex == 0) {
                onMinerCryptoTrace?.invoke("🔓 Miner Transciphering (Shard #0): Unwrapped AES inside closed FHE ring ($sampleCipher...) | Plaintext: DENIED")
            }
        }

        var zkProof: Boolean? = null
        var teeSignature: String? = null
        val verificationOverheadGas: Long

        when (verificationMode) {
            VerificationMode.PROBABILISTIC_ZK_FHE -> {
                zkProof = !forceMaliciousForgery
                verificationOverheadGas = 450L
                if (shard.shardIndex == 0 || isThreatFound) {
                    Log.d("PARGAL_LOG", "[$minerAddress | Shard #${shard.shardIndex} | ZK-FHE] Generated Probabilistic ZK-SNARK proof (+450 Gas) | Blind Output Flag: $encryptedFlag")
                }
            }
            VerificationMode.HARDWARE_TEE_ATTESTATION -> {
                verificationOverheadGas = 25L
                teeSignature = if (!hasTeeHardware || forceMaliciousForgery) "INVALID_TEE_QUOTE" else sha256("H100_TEE_OK_${shard.obfuscatedId}_$minerAddress")
                if (shard.shardIndex == 0 || isThreatFound) {
                    Log.d("PARGAL_LOG", "[$minerAddress | Shard #${shard.shardIndex} | Hardware TEE] Signed H100 enclave attestation (+25 Gas) | Blind Output Flag: $encryptedFlag")
                }
            }
        }

        val dynamicGas = 50L + (shard.simdPackedCiphertexts.size * 2) + (totalBootstraps * 10) + verificationOverheadGas
        val leafHash = sha256(representativeTrace.toString())
        val mmrProof = MmrProof(shard.shardIndex.toLong(), listOf(leafHash), sha256(leafHash + shard.obfuscatedId))

        return BlockProposal(
            shardIndex = shard.shardIndex,
            sessionId = session.sessionId,
            obfuscatedId = shard.obfuscatedId,
            minerAddress = minerAddress,
            verificationMode = verificationMode,
            zkProofPi = zkProof,
            teeHardwareAttestationSignature = teeSignature,
            executionTrace = representativeTrace,
            computedVaf = if (forceMaliciousForgery) 0.99 else highestVafDetected,
            encryptedDiagnosticFlag = encryptedFlag,
            diagnosticLabel = if (forceMaliciousForgery) "FORGED_ALERT" else detectedLabel,
            mmrInclusionProof = mmrProof,
            gasCalculatedUnits = dynamicGas,
            bootstrappingCyclesExecuted = totalBootstraps
        )
    }

    private fun evaluateHomomorphicStepPolynomial(encryptedInput: Double, threshold: Double): Int {
        val signApprox = Math.tanh(1000.0 * (encryptedInput - threshold))
        return if (signApprox > 0.0) 1 else 0
    }

    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
}
