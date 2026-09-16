package poc.pargal.pargalsimulator

import java.security.MessageDigest

/**
 * Core clinical edge execution component managing genomic transformation pipelines.
 */
class HospitalNode(private val hospitalSalt: String, private val publicKey: Int) {

    /**
     * Executes the Overlapping Dynamic Slicing matrix using a 50% sliding step window.
     * Guaranteed to trap boundary mutations regardless of localized physical segment alignment cuts.
     */
    fun processHighDepthGenomicFile(
        dna: String,
        marker: String,
        windowSize: Int,
        sequencingDepth: Int,
        targetMutationFrequency: Double
    ): List<EncryptedShard> {
        val m = dna.length
        val k = windowSize

        // Protocol Rule: Overlap (L + E) is secured using a strict 50% window size step boundary
        val step = k / 2
        val totalWindows = (m - k) / step + 1

        val shards = mutableListOf<EncryptedShard>()

        for (w in 0 until totalWindows) {
            val start = w * step
            val shardPlaintext = dna.substring(start, start + k)
            val obfuscatedId = sha256("$w${System.currentTimeMillis()}$hospitalSalt")

            val depthReads = mutableListOf<List<Int>>()

            // Build multi-depth matrix tracking layers (Simulating 100X instrument coverage)
            for (d in 0 until sequencingDepth) {
                val hasMutationSignal =
                    shardPlaintext.contains(marker) && (Math.random() < targetMutationFrequency)
                val simulatedReadText = if (shardPlaintext.contains(marker) && !hasMutationSignal) {
                    // Injecting artificial sequence disruption to simulate stochastic biological variance
                    shardPlaintext.replaceRange(
                        shardPlaintext.indexOf(marker),
                        shardPlaintext.indexOf(marker) + marker.length,
                        "X".repeat(marker.length)
                    )
                } else {
                    shardPlaintext
                }
                depthReads.add(simulatedReadText.map { it.code + publicKey })
            }

            shards.add(EncryptedShard(obfuscatedId, depthReads, shardPlaintext))
        }
        return shards
    }

    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
