package poc.pargal.pargalsimulator

import android.util.Log
import java.security.MessageDigest

class PargalConsensusEngine {
    private val minerRegistry = mutableMapOf<String, MinerReputation>()
    private val minerWalletBalances = mutableMapOf<String, Double>()
    private var tokenCirculatingSupply = 1_000_000.0
    private var totalBurnedTokens = 0.0

    fun registerMiner(miner: GPUMinerNode, uptime: Int, stake: Double) {
        val priority = ((uptime / 100.0) * 40 + (if (miner.simulatedLatencyMs < 1500) 30 else 10) + (if (miner.hasTeeHardware) 30 else 10)).toInt()
        minerRegistry[miner.minerAddress] = MinerReputation(
            address = miner.minerAddress,
            uptime = uptime,
            latencyMs = miner.simulatedLatencyMs,
            stakedCollateral = stake,
            honestyScore = 100,
            hasTeeHardwareSupport = miner.hasTeeHardware,
            isBanned = false,
            totalPriorityScore = priority
        )
        minerWalletBalances[miner.minerAddress] = 0.0
    }

    fun isMinerBanned(address: String): Boolean = minerRegistry[address]?.isBanned ?: true

    fun allocateIsolatedPoolForSession(sessionId: String, allMiners: List<GPUMinerNode>, poolSize: Int): List<GPUMinerNode> {
        val eligible = allMiners.filter { !isMinerBanned(it.minerAddress) }.shuffled().take(poolSize)
        Log.i("PARGAL_LOG", "[Pool Allocator] Assigned isolated pool of ${eligible.size} active miners for Session: $sessionId")
        return eligible
    }

    fun selectActiveNodeWithStragglerProtection(primaryNode: GPUMinerNode, backupNode: GPUMinerNode, adaptiveTimeoutMs: Long = 1500L): GPUMinerNode {
        if (isMinerBanned(primaryNode.minerAddress)) return backupNode
        if (primaryNode.simulatedLatencyMs > adaptiveTimeoutMs) {
            Log.w("PARGAL_LOG", "[Straggler Protection] ${primaryNode.minerAddress} exceeded ${adaptiveTimeoutMs}ms! Rerouting to ${backupNode.minerAddress}.")
            return backupNode
        }
        return primaryNode
    }

    fun validateSingleProposal(proposal: BlockProposal, baseGasPrice: Double): Boolean {
        if (isMinerBanned(proposal.minerAddress)) return false

        val leafHash = sha256(proposal.executionTrace.toString())
        val isMmrValid = sha256(leafHash + proposal.obfuscatedId) == proposal.mmrInclusionProof.verificationRootHash

        val isVerificationPassed = when (proposal.verificationMode) {
            VerificationMode.PROBABILISTIC_ZK_FHE -> proposal.zkProofPi == true
            VerificationMode.HARDWARE_TEE_ATTESTATION -> {
                val expectedSig = sha256("H100_TEE_OK_${proposal.obfuscatedId}_${proposal.minerAddress}")
                proposal.teeHardwareAttestationSignature == expectedSig
            }
        }

        if (!isMmrValid || !isVerificationPassed) {
            Log.e("PARGAL_LOG", "[SECURITY ALERT | ${proposal.verificationMode}] Forged trace on Shard #${proposal.shardIndex} by ${proposal.minerAddress}! Triggering Slashing.")
            slashAndBanMiner(proposal.minerAddress)
            return false
        }

        // Tokenomics Distribution (70% Winner Miner Reward, 20% Oracle/Treasury, 10% Deflationary Burn)
        val totalClientFee = proposal.gasCalculatedUnits * baseGasPrice
        val minerReward = totalClientFee * 0.70
        val oracleTreasuryShare = totalClientFee * 0.20
        val burnAmount = totalClientFee * 0.10

        minerWalletBalances[proposal.minerAddress] = (minerWalletBalances[proposal.minerAddress] ?: 0.0) + minerReward
        tokenCirculatingSupply -= burnAmount
        totalBurnedTokens += burnAmount

        if (proposal.diagnosticLabel != "CLEAN_SEQUENCE") {
            Log.e(
                "PARGAL_LOG",
                "[MATCH & SETTLEMENT | Shard #${proposal.shardIndex}] Found: ${proposal.diagnosticLabel} (VAF: ${"%.2f".format(proposal.computedVaf * 100)}%) | Winner Miner Reward: +${"%.2f".format(minerReward)} ELX (Wallet: ${"%.2f".format(minerWalletBalances[proposal.minerAddress])} ELX) | Burned: ${"%.2f".format(burnAmount)} ELX"
            )
        }
        return true
    }

    fun printSessionEconomicSummary(sessionId: String) {
        Log.i("PARGAL_LOG", "[Tokenomics Ledger | $sessionId] Total ELX Burned: ${"%.2f".format(totalBurnedTokens)} ELX | Miner Rewards Credited: $minerWalletBalances")
    }

    private fun slashAndBanMiner(address: String) {
        minerRegistry[address]?.let {
            val confiscated = it.stakedCollateral
            it.stakedCollateral = 0.0
            it.honestyScore = 0
            it.isBanned = true
            Log.e("PARGAL_LOG", "[Slashing Engine] Confiscated $confiscated ELX and BANNED $address permanently.")
        }
    }

    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
}
