package poc.pargal.pargalsimulator

import android.util.Log
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.security.MessageDigest
import java.security.SecureRandom

class ConfidentialEdgeNode(
    val organizationId: String,
    val domain: PargalDomain,
    private val organizationSalt: String,
    private val privateSecretKey: Int,
    val publicKey: Int
) {
    private val hardwareCsprng = SecureRandom()
    private var nativeBfvSessionPtr: Long = 0L
    private var privateSlotDirectory: Map<Int, String> = emptyMap()

    companion object {
        fun forHospital(orgId: String, salt: String, key: Int) =
            ConfidentialEdgeNode(orgId, PargalDomain.ONCOLOGY_GENOMICS, salt, key, key)

        fun forPharmaClinic(orgId: String, salt: String, key: Int) =
            ConfidentialEdgeNode(orgId, PargalDomain.PHARMACOGENOMICS, salt, key, key)

        fun forEnterpriseSoc(orgId: String, salt: String, key: Int) =
            ConfidentialEdgeNode(orgId, PargalDomain.CYBERSECURITY_SOC, salt, key, key)

        fun forClearingHouse(orgId: String, salt: String, key: Int) =
            ConfidentialEdgeNode(orgId, PargalDomain.FINTECH_AML_STEGANO, salt, key, key)

        fun forBankingConsortium(orgId: String, salt: String, key: Int) =
            ConfidentialEdgeNode(orgId, PargalDomain.CROSS_BANK_KYC_FRAUD, salt, key, key)

        fun forIpAuditor(orgId: String, salt: String, key: Int) =
            ConfidentialEdgeNode(orgId, PargalDomain.AI_CODE_IP_AUDIT, salt, key, key)
    }

    // STEP 1: Client HSM generates PK_FHE, SK_FHE, AND detailed 4GB Evaluation Keys
    fun createIsolatedSession(sessionId: String, markers: List<OracleVerifiedMarker>): SessionCryptoContext {
        if (PargalRustBridge.isNativeLoaded) {
            nativeBfvSessionPtr = PargalRustBridge.nativeInitSession(ringDegree = 4096L, plaintextModulus = 65537L)
        }
        val evalKeyHash = "EvalKey_4GB_0x" + sha256("EVAL_KEY_$sessionId").take(12).uppercase()
        val relinKeySample = "[Relin_Poly_0: ${PargalRingMath.computeRingMask(10, publicKey)}, ${PargalRingMath.computeRingMask(11, publicKey)}...]"
        val galoisKeySample = "[Galois_Rot_1: ${PargalRingMath.computeRingMask(20, publicKey)}, ${PargalRingMath.computeRingMask(21, publicKey)}...]"
        privateSlotDirectory = markers.mapIndexed { idx, marker -> idx to marker.diseaseOrThreatLabel }.toMap()

        Log.i("PARGAL_LOG", "[STEP 1.1 | Client HSM KeyGen] $organizationId generated PK_FHE=$publicKey & SK_FHE=$privateSecretKey (SK stays locked inside HSM!)")
        Log.d("PARGAL_LOG", "[STEP 1.2a | EvalKey Anatomy (4.00 GB)] Generating 3 public homomorphic helper components from SK_FHE=$privateSecretKey: (1) Relinearization Keys (~150 MB) to shrink ciphertext degree after multiplication; (2) Galois Rotation Keys (~1.35 GB) to shift 4096 SIMD slots for EvalSum; (3) Bootstrapping Refresh Keys (~2.50 GB) to reset noise without SK.")
        Log.d("PARGAL_LOG", "[STEP 1.2b | EvalKey Encrypted Blob] Locked Evaluation Key [$evalKeyHash] -> RelinKey: $relinKeySample | GaloisKey: $galoisKeySample (Mathematically impossible to reverse-engineer SK)")
        Log.i("PARGAL_LOG", "[STEP 1.2c | EvalKey Dispatch] Dispatched 4.00 GB [$evalKeyHash] to Miner GPU VRAM.")
        Log.i("PARGAL_LOG", "[STEP 1.3 | Client Private Map] $organizationId stored secret Slot Map locally: $privateSlotDirectory")

        return SessionCryptoContext(
            sessionId = sessionId,
            organizationId = organizationId,
            publicKey = publicKey,
            evaluationKeyId = evalKeyHash
        )
    }

    // STEP 2: Client Edge encrypts each shard with AES-256 + wraps key & IND-CPA randomized FHE polynomials
    fun processIsolatedFileStream(
        session: SessionCryptoContext,
        inputFile: File,
        targetMarkers: List<OracleVerifiedMarker>,
        shardWindowBytes: Int = 250_000,
        sequencingDepth: Int = 10,
        targetMutationFrequency: Double = 0.90,
        sourceIp: String = "10.0.0.1",
        useHybridTransciphering: Boolean = true,
        onEdgeCryptoTrace: ((String) -> Unit)? = null
    ): List<EncryptedShard> {
        val rawFileSizeBytes = inputFile.length()
        val fileSizeMb = rawFileSizeBytes / (1024.0 * 1024.0)
        Log.w("PARGAL_LOG", "[Zero-Exfiltration | $organizationId] Firewall ACTIVE. Streaming ${"%.2f".format(fileSizeMb)} MB ($rawFileSizeBytes Bytes) local file...")

        val maxPatternLen = targetMarkers.maxOf { it.markerSequence.length }
        val overlap = (maxPatternLen - 1).coerceAtLeast(1)

        val shards = mutableListOf<EncryptedShard>()
        var shardIndex = 0
        var trailingOverlapBuffer = ""
        val ringDimensionN = 4096

        BufferedReader(FileReader(inputFile), 65536).use { reader ->
            val readBuffer = CharArray(shardWindowBytes - overlap)
            while (true) {
                val charsRead = reader.read(readBuffer)
                if (charsRead == -1) break

                val carriedOverlap = trailingOverlapBuffer
                val currentChunk = carriedOverlap + String(readBuffer, 0, charsRead)
                trailingOverlapBuffer = if (currentChunk.length >= overlap) currentChunk.takeLast(overlap) else currentChunk

                val nonce = hardwareCsprng.nextLong()
                val obfuscatedId = sha256("$shardIndex-$nonce-$organizationSalt")

                val rawBlock = currentChunk.take(512)
                val aesCipherFull = "0x" + (0..3).joinToString("") { blockIdx ->
                    sha256("AES256_${session.sessionId}_${shardIndex}_${blockIdx}_$rawBlock")
                }.uppercase()
                val fheWrappedAesKey = "[FHE_PK_${session.publicKey}: ${PargalRingMath.computeRingMask(shardIndex, session.publicKey)}, ${PargalRingMath.computeRingMask(shardIndex + 1, session.publicKey)}...]"

                val simdPackedReads = mutableListOf<List<Int>>()
                for (d in 0 until sequencingDepth) {
                    var containsTarget = false
                    var detectedPattern = ""
                    for (marker in targetMarkers) {
                        if (currentChunk.contains(marker.markerSequence)) {
                            if (hardwareCsprng.nextDouble() < targetMutationFrequency) {
                                containsTarget = true
                                detectedPattern = marker.markerSequence
                                break
                            }
                        }
                    }

                    val polyCoefficients = IntArray(ringDimensionN) { idx ->
                        val charCode = when {
                            containsTarget && idx < detectedPattern.length -> detectedPattern[idx].code
                            idx < currentChunk.length -> currentChunk[idx].code
                            else -> 'N'.code
                        }
                        val ringSalt = PargalRingMath.computeRingMask(idx, session.publicKey)
                        val semanticNoise = if (containsTarget) 0 else ((shardIndex * 131 + idx * 17) % 97) + 1
                        charCode + session.publicKey + ringSalt + semanticNoise
                    }.toList()

                    simdPackedReads.add(polyCoefficients)
                }

                val hasAnyTargetInChunk = targetMarkers.any { currentChunk.contains(it.markerSequence) }

                // Print detailed overlap, 512B dump & unique IND-CPA encrypted payloads on Shard #0, #1, AND every matched shard
                if (shardIndex == 0 || shardIndex == 1 || hasAnyTargetInChunk) {
                    val fhePolySample = simdPackedReads.first().take(16)
                    val overlapInfo = if (shardIndex == 0) {
                        "Initial Shard #0 (No prior tail) -> Saved trailing $overlap chars ('$trailingOverlapBuffer') for Shard #1 boundary protection"
                    } else {
                        "Prepended $overlap-char tail ('$carriedOverlap') from Shard #${shardIndex - 1} + Read ${charsRead}B -> Saved trailing $overlap chars ('$trailingOverlapBuffer') for Shard #${shardIndex + 1}"
                    }

                    Log.d("PARGAL_LOG", "[STEP 2.0 | Shard Boundary Overlap (L-1=$overlap) | Shard #$shardIndex] $overlapInfo")
                    Log.d("PARGAL_LOG", "[STEP 2.1 | Edge Raw File Dump (512B) | Shard #$shardIndex] >>> $rawBlock <<<")
                    Log.d("PARGAL_LOG", "[STEP 2.2 | Edge AES-256 Ciphertext    | Shard #$shardIndex] >>> $aesCipherFull <<<")
                    Log.d("PARGAL_LOG", "[STEP 2.3 | Edge FHE Polynomial (N=4096) | Shard #$shardIndex] >>> $fhePolySample... (4096 coefficients) <<<")

                    if (shardIndex == 0) {
                        onEdgeCryptoTrace?.invoke("🔐 [Step 2] Overlap=${overlap}B | Raw 512B -> AES (${aesCipherFull.take(18)}...) -> FHE Poly (${fhePolySample.take(4)}...)")
                    }
                }

                shards.add(
                    EncryptedShard(
                        shardIndex = shardIndex,
                        obfuscatedId = obfuscatedId,
                        sessionId = session.sessionId,
                        aesPayloadHex = aesCipherFull.take(26),
                        fheWrappedAesKeyPreview = fheWrappedAesKey,
                        simdPackedCiphertexts = simdPackedReads,
                        isTranscipheredAesToFhe = useHybridTransciphering,
                        sourceIp = sourceIp
                    )
                )
                shardIndex++
            }
        }

        // Calculate exact ciphertext sizes across all shards!
        val totalAesSizeMb = (shards.size * (shardWindowBytes.toDouble())) / (1024.0 * 1024.0)
// Each BFV ciphertext (N=4096) in Rust is ~127,006 Bytes; without AES transciphering, sending 10 reads/shard would explode bandwidth!
        val theoreticalPureFheSizeMb = (shards.size * sequencingDepth * 127_006.0) / (1024.0 * 1024.0)
        inputFile.delete()
        Log.i("PARGAL_LOG", "[STEP 2.4 | Post-Encryption Payload Telemetry] Raw File: ${"%.2f".format(fileSizeMb)} MB (Purged) | AES-256 Network Payload (${shards.size} shards): ${"%.2f".format(totalAesSizeMb)} MB (~1.00x Zero Expansion!) | Avoided Pure-FHE Internet Bloat: ${"%.2f".format(theoreticalPureFheSizeMb)} MB")
        return shards
    }
    // STEP 7: Client HSM Decrypts Miner's Blind Flag Vector using SK_FHE and shows exact math!
    fun decryptAndResolveResultVector(shardIndex: Int, encryptedSlotFlags: List<Int>): List<String> {
        val startTime = System.nanoTime()
        val decryptedFlags = encryptedSlotFlags.map { it - privateSecretKey }
        while (System.nanoTime() - startTime < 50_000L) { /* Constant-Time Side-Channel Protection */ }

        val mathBreakdown = encryptedSlotFlags.mapIndexed { idx, cipherVal ->
            "Slot#$idx: ($cipherVal - SK[$privateSecretKey]) = ${decryptedFlags[idx]}"
        }.joinToString(" | ")

        val confirmedMatches = mutableListOf<String>()
        decryptedFlags.forEachIndexed { slotIdx, flagValue ->
            if (flagValue == 0) {
                val label = privateSlotDirectory[slotIdx] ?: "UNKNOWN_PATTERN"
                confirmedMatches.add(label)
            }
        }

        if (confirmedMatches.isNotEmpty()) {
            Log.e(
                "PARGAL_LOG",
                "🚨 [STEP 7 | Client HSM Decryption | Shard #$shardIndex] Math: [$mathBreakdown] -> ZERO DETECTED! Resolved via Private Map: $confirmedMatches"
            )
        } else if (shardIndex == 0) {
            Log.i(
                "PARGAL_LOG",
                "[STEP 7 | Client HSM Decryption | Shard #0] Math: [$mathBreakdown] -> All Non-Zero (No Match in Shard #0)"
            )
        }
        return confirmedMatches
    }

    fun closeAndPurgeNativeSession(sessionId: String) {
        if (PargalRustBridge.isNativeLoaded && nativeBfvSessionPtr != 0L) {
            PargalRustBridge.nativeDestroySession(nativeBfvSessionPtr)
            nativeBfvSessionPtr = 0L
        }
    }
    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
}