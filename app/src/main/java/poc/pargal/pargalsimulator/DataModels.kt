package poc.pargal.pargalsimulator

/**
 * Represents a compressed multi-depth encrypted polynomial ring sequence payload.
 */
data class EncryptedShard(
    val obfuscatedId: String,
    val ciphertextPolynomialReads: List<List<Int>>,
    val rawTextSnippet: String
)

/**
 * Cryptographic block state template proposed by prover nodes to the consensus mesh.
 */
data class BlockProposal(
    val blockHeight: Long,
    val obfuscatedId: String,
    val zkProofPi: Boolean,
    val minerAddress: String,
    val executionTrace: List<Int>,
    val computedVaf: Double,
    val diagnosticLabel: String,
    val encryptedMarkerCode: List<Int>,
    val mmrInclusionProof: MmrProof // Localized tree cryptographic verification anchor
)

/**
 * Game-theoretic reputation and priority vector tracking state metrics inside the L1 engine.
 */
data class MinerReputation(
    val address: String,
    var uptimePoints: Int,
    var proofLatencyMs: Long,
    var stakedCollateral: Double,
    var honestyScore: Int,
    var totalPriorityScore: Int = 50
)

/**
 * Sealed biological target blueprint signed off-chain by the verified Oracle pool.
 */
data class OracleVerifiedMarker(
    val diseaseLabel: String,
    val markerSequence: String,
    val thresholdSignatureHash: String
)

/**
 * Logarithmic audit proof containing path peaks to verify absolute block lineage.
 */
data class MmrProof(
    val leafIndex: Long,
    val peaksHistoryHashes: List<String>
)
