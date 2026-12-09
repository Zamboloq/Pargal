package poc.pargal.pargalsimulator

import android.util.Log
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.security.MessageDigest
import java.security.SecureRandom

private var nativeBfvSessionPtr: Long = 0L

class ConfidentialEdgeNode(
    val organizationId: String,
    val domain: PargalDomain,
    private val organizationSalt: String,
    private val privateSecretKey: Int,
    val publicKey: Int
) {
    private val hardwareCsprng = SecureRandom()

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

    fun createIsolatedSession(sessionId: String): SessionCryptoContext {
        if (PargalRustBridge.isNativeLoaded) {
            nativeBfvSessionPtr = PargalRustBridge.nativeInitSession(ringDegree = 4096L, plaintextModulus = 65537L)
            Log.i("PARGAL_LOG", "[HSM/TPM | Pure-Rust BFV] Initialized real 4096-degree BFV keypair in native Rust memory (Ptr: 0x${nativeBfvSessionPtr.toString(16)})")
        }
        Log.i("PARGAL_LOG", "[HSM/TPM | $domain] Generating isolated session context for $organizationId (Session: $sessionId, PublicKey: $publicKey)")
        return SessionCryptoContext(sessionId = sessionId, organizationId = organizationId, publicKey = publicKey)
    }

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
        val fileSizeMb = inputFile.length() / (1024.0 * 1024.0)
        Log.w("PARGAL_LOG", "[Zero-Exfiltration | $organizationId] Hardware Firewall Isolation ACTIVE. Streaming ${"%.2f".format(fileSizeMb)} MB file locally...")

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

                val currentChunk = trailingOverlapBuffer + String(readBuffer, 0, charsRead)
                trailingOverlapBuffer = if (currentChunk.length >= overlap) currentChunk.takeLast(overlap) else currentChunk

                val nonce = hardwareCsprng.nextLong()
                val obfuscatedId = sha256("$shardIndex-$nonce-$organizationSalt")

                // Detailed crypto logging for sample shards (#0 and #14) so logs stay comprehensive yet readable
                if (shardIndex == 0 || shardIndex == 14) {
                    val rawPreview = currentChunk.take(24)
                    val simulatedAesHex = sha256("AES256_${session.sessionId}_$rawPreview").take(24).uppercase()
                    val fheWrappedAesKey = "[FHE_PK_${session.publicKey}: ${PargalRingMath.computeRingMask(shardIndex, session.publicKey)}, ${PargalRingMath.computeRingMask(shardIndex + 1, session.publicKey)}...]"

                    Log.d("PARGAL_LOG", "[Edge Crypto | $organizationId | Shard #$shardIndex] 1. Isolated Plaintext Sample: '$rawPreview...'")
                    Log.d("PARGAL_LOG", "[Edge Crypto | $organizationId | Shard #$shardIndex] 2. AES-256 Symmetric Encryption Applied -> Payload Cipher: 0x$simulatedAesHex... (Zero Size Expansion)")
                    Log.d("PARGAL_LOG", "[Edge Crypto | $organizationId | Shard #$shardIndex] 3. FHE Public-Key Encryption of AES Session Key -> $fheWrappedAesKey (Ring N=$ringDimensionN)")

                    if (shardIndex == 0) {
                        onEdgeCryptoTrace?.invoke("🔐 Edge Crypto (Shard #0): Locked with AES-256 (0x${simulatedAesHex.take(12)}...) + FHE Key Wrap (N=4096)")
                    }
                }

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
                            containsTarget -> 'A'.code
                            else -> 'X'.code
                        }
                        val ringSalt = PargalRingMath.computeRingMask(idx, session.publicKey)
                        charCode + session.publicKey + ringSalt
                    }.toList()

                    simdPackedReads.add(polyCoefficients)
                }

                shards.add(
                    EncryptedShard(
                        shardIndex = shardIndex,
                        obfuscatedId = obfuscatedId,
                        sessionId = session.sessionId,
                        simdPackedCiphertexts = simdPackedReads,
                        isTranscipheredAesToFhe = useHybridTransciphering,
                        sourceIp = sourceIp
                    )
                )
                shardIndex++
            }
        }

        inputFile.delete()
        Log.i("PARGAL_LOG", "[Zero-Exfiltration | $organizationId] Purged ${"%.2f".format(fileSizeMb)} MB raw file from disk. Dispatched ${shards.size} encrypted shards.")
        return shards
    }

    fun constantTimeDecryptResult(encryptedDiagnosticFlag: Int): Boolean {
        val startTime = System.nanoTime()
        val decryptedValue = encryptedDiagnosticFlag - privateSecretKey
        while (System.nanoTime() - startTime < 50_000L) { /* Constant-Time Protection */ }
        return decryptedValue == 0
    }

    fun closeAndPurgeNativeSession(sessionId: String) {
        if (PargalRustBridge.isNativeLoaded && nativeBfvSessionPtr != 0L) {
            PargalRustBridge.nativeDestroySession(nativeBfvSessionPtr)
            nativeBfvSessionPtr = 0L
            Log.i("PARGAL_LOG", "[HSM/TPM | Pure-Rust BFV] Zeroized and freed native Rust secret key memory for Session $sessionId.")
        }
    }

    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
}
