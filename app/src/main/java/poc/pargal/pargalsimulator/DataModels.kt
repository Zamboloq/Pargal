package poc.pargal.pargalsimulator

enum class VerificationMode {
    PROBABILISTIC_ZK_FHE,
    HARDWARE_TEE_ATTESTATION
}

data class SessionCryptoContext(
    val sessionId: String,
    val organizationId: String,
    val publicKey: Int,
    val maxNoiseBudgetThreshold: Double = 1e-12,
    val minSignalFloor: Double = 1e-2
)

data class EncryptedShard(
    val shardIndex: Int,
    val obfuscatedId: String,
    val sessionId: String,
    val simdPackedCiphertexts: List<List<Int>>,
    val isTranscipheredAesToFhe: Boolean,
    val sourceIp: String
)

data class OracleVerifiedMarker(
    val sourceRegistry: String,
    val diseaseOrThreatLabel: String,
    val markerSequence: String
)

data class MmrProof(
    val leafIndex: Long,
    val peaksHistoryHashes: List<String>,
    val verificationRootHash: String
)

data class BlockProposal(
    val shardIndex: Int,
    val sessionId: String,
    val obfuscatedId: String,
    val minerAddress: String,
    val verificationMode: VerificationMode,
    val zkProofPi: Boolean?,
    val teeHardwareAttestationSignature: String?,
    val executionTrace: List<Int>,
    val computedVaf: Double,
    val encryptedDiagnosticFlag: Int, // Encrypted 0 if found, non-zero if clean
    val diagnosticLabel: String,
    val mmrInclusionProof: MmrProof,
    val gasCalculatedUnits: Long,
    val bootstrappingCyclesExecuted: Int
)

data class MinerReputation(
    val address: String,
    var uptime: Int,
    var latencyMs: Long,
    var stakedCollateral: Double,
    var honestyScore: Int,
    var hasTeeHardwareSupport: Boolean,
    var isBanned: Boolean = false,
    var totalPriorityScore: Int = 50
)

object PargalRingMath {
    private const val KNUTH_GOLDEN_PRIME = 2654435761L
    private const val RING_MODULUS_Q = 65537

    fun computeRingMask(slotIndex: Int, sessionPublicKey: Int): Int {
        val mixed = ((slotIndex.toLong() * KNUTH_GOLDEN_PRIME) xor sessionPublicKey.toLong()).toInt()
        return (mixed and 0x7FFFFFFF) % RING_MODULUS_Q
    }
}