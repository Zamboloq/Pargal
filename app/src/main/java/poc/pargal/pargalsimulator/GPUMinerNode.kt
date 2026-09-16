package poc.pargal.pargalsimulator

import java.security.MessageDigest

/**
 * Hardware-Accelerated Prover node pipeline executing blind matrix computations.
 */
class GPUMinerNode(val minerAddress: String, private val publicKey: Int) {

    /**
     * Executes polynomial ring vector subtraction and tracks localized zero-match occurrences.
     */
    fun evaluateShardWithVafFilter(
        shard: EncryptedShard,
        oracleMarker: OracleVerifiedMarker,
        simulateForcedForgery: Boolean = false
    ): BlockProposal {
        val markerVector = oracleMarker.markerSequence.map { it.code + publicKey }
        var zeroMatchHitCount = 0
        val totalReads = shard.ciphertextPolynomialReads.size
        val representativeTrace = mutableListOf<Int>()

        // Integer-based BGV/BFV FHE cellular difference loop mapping
        for (readPolynomial in shard.ciphertextPolynomialReads) {
            var targetFoundInRead = false
            for (i in 0..readPolynomial.size - markerVector.size) {
                var diffSum = 0
                for (j in markerVector.indices) {
                    diffSum += Math.abs(readPolynomial[i + j] - markerVector[j])
                }
                if (diffSum == 0) {
                    targetFoundInRead = true
                }
                if (representativeTrace.size < 10) {
                    representativeTrace.add(diffSum)
                }
            }
            if (targetFoundInRead) {
                zeroMatchHitCount++
            }
        }

        val computedVaf = zeroMatchHitCount.toDouble() / totalReads

        // Pargal Protocol Filter Rule: malignant status requires VAF concentration threshold >= 20%
        val isMalignancyConfirmed = computedVaf >= 0.20 && !simulateForcedForgery

        // ZK Circuit Constraint Physics: Enforces true representation of structural zero traces
        // If simulation forces a forgery, it tricks the label while generating an invalid false proof state
        val zkProofPi = if (simulateForcedForgery) {
            false // Deliberately corrupted constraint polynomial proof state
        } else {
            if (isMalignancyConfirmed) zeroMatchHitCount > 0 else true
        }

        // Mocking an MMR inclusion path anchor node
        val syntheticMmrProof = MmrProof(
            leafIndex = System.currentTimeMillis() % 1000,
            peaksHistoryHashes = listOf(sha256(representativeTrace.toString()))
        )

        return BlockProposal(
            blockHeight = 1L,
            obfuscatedId = shard.obfuscatedId,
            zkProofPi = zkProofPi,
            minerAddress = minerAddress,
            executionTrace = representativeTrace,
            computedVaf = if (simulateForcedForgery) 0.95 else computedVaf,
            diagnosticLabel = if (simulateForcedForgery || isMalignancyConfirmed) oracleMarker.diseaseLabel else "CLEAN_SEQUENCE",
            encryptedMarkerCode = markerVector,
            mmrInclusionProof = syntheticMmrProof
        )
    }

    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
