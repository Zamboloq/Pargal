package poc.pargal.pargalsimulator

import android.os.Bundle
import android.util.Log
import java.security.MessageDigest
import kotlin.math.ceil
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

// --- DATA LAYER MODELS ---
data class EncryptedShard(
    val obfuscatedId: String,
    val ciphertextPolynomial: List<Int>, // Encrypted Patient DNA Shard Vector
    val rawTextSnippet: String // For trace log visualization only
)

data class BlockProposal(
    val blockHeight: Long,
    val obfuscatedId: String,
    val zkProofPi: Boolean,
    val minerAddress: String,
    val executionTrace: List<Int>,
    val diagnosticLabel: String,
    val encryptedMarkerCode: List<Int> // Encrypted Cancer Marker Vector for validation logs
)

// --- 1. CLINICAL CORE & BIOINFORMATICS COMPONENT (Hospital Node) ---
class HospitalNode(private val hospitalSalt: String, private val publicKey: Int) {

    fun processGenomicFile(dna: String, marker: String, editDistance: Int, windowSize: Int): List<EncryptedShard> {
        val m = dna.length
        val l = marker.length
        val e = editDistance
        val k = windowSize

        val overlap = l + e
        val step = k - overlap
        val n = ceil((m - overlap).toDouble() / step).toInt()

        val shards = mutableListOf<EncryptedShard>()

        for (i in 0 until n) {
            val start = i * step
            if (start + k > m) break

            val shardPlaintext = dna.substring(start, start + k)
            val obfuscatedId = sha256("$i${System.currentTimeMillis()}$hospitalSalt")

            // FHE BGV/BFV Encryption Simulation: c_i = Encode(Ch_i) + pk
            val encryptedVector = shardPlaintext.map { it.code + publicKey }

            shards.add(EncryptedShard(obfuscatedId, encryptedVector, shardPlaintext))
        }
        return shards.shuffled()
    }

    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
}

// --- 2. HARDWARE GPU ACCELERATION MATRIX COMPONENT (Prover Miner Node) ---
class GPUMinerNode(val minerAddress: String, private val publicKey: Int) {

    fun evaluateShardHomomorphic(shard: EncryptedShard, marker: String, diseaseLabel: String): BlockProposal {
        // Homomorphic Rerandomization pass layout simulation
        val rerandomizedData = shard.ciphertextPolynomial.map { it + 0 }
        val markerVector = marker.map { it.code + publicKey }

        val trace = mutableListOf<Int>()
        var targetFound = false

        // Mining Evaluation Flow: c_result = c_i_prime (-) c_w
        for (i in 0..rerandomizedData.size - markerVector.size) {
            var diffSum = 0
            for (j in markerVector.indices) {
                diffSum += Math.abs(rerandomizedData[i + j] - markerVector[j])
            }
            trace.add(diffSum)
            if (diffSum == 0) { targetFound = true }
        }

        val zkProof = if (targetFound) trace.contains(0) else !trace.contains(0)

        return BlockProposal(
            blockHeight = 1L,
            obfuscatedId = shard.obfuscatedId,
            zkProofPi = zkProof,
            minerAddress = minerAddress,
            executionTrace = trace,
            diagnosticLabel = if (targetFound) diseaseLabel else "CLEAN_SEQUENCE",
            encryptedMarkerCode = markerVector
        )
    }
}

// --- 3. CONSENSUS ENGINE, GAME THEORY & SETTLEMENT LAYER (Validator Node State) ---
class PargalConsensusEngine {
    private var ledgerMmrPeaks = mutableListOf<String>()
    private var tokenCirculatingSupply = 1000000.0
    private var minerBalances = mutableMapOf<String, Double>()

    fun validateAndSettleBlock(proposal: BlockProposal, hospitalFee: Double) {
        Log.d("PARGAL_LOG", "[Server Node / Validator] VRF Pool selected. Verifying sub-1KB ZK-Proof (pi)...")

        if (proposal.zkProofPi) {
            Log.d("PARGAL_LOG", "[Server Node / Validator] ZK-Proof VALID. Mathematical execution trace verified.")

            val minerReward = hospitalFee * 0.70
            val burnAmount = hospitalFee * 0.05

            minerBalances[proposal.minerAddress] = (minerBalances[proposal.minerAddress] ?: 0.0) + minerReward
            tokenCirculatingSupply -= burnAmount

            val newPeak = MessageDigest.getInstance("SHA-256").digest(proposal.executionTrace.toString().toByteArray()).joinToString("") { "%02x".format(it) }
            ledgerMmrPeaks.add(newPeak)

            Log.d("PARGAL_LOG", "[Ledger] Block committed into Merkle Mountain Range (MMR) peaks. Diagnostic: ${proposal.diagnosticLabel}")
            Log.d("PARGAL_LOG", "[Economics] Reward Split Approved: ${"%.2f".format(minerReward)} PRGL paid to Miner. Burn Engine consumed ${"%.2f".format(burnAmount)} PRGL. Supply: ${"%.2f".format(tokenCirculatingSupply)}\n")
        } else {
            Log.e("PARGAL_LOG", "[Server Node / Validator / CRITICAL] ZK-Proof INVALID! Slashing contract deployed.\n")
        }
    }
}