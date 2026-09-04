package poc.pargal.pargalsimulator

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// --- 4. ANDROID MOBILE COMPLIANCE RUNTIME ORCHESTRATOR ---
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        CoroutineScope(Dispatchers.Default).launch {
            runMultiTargetCancerSimulation()
        }
    }

    private suspend fun runMultiTargetCancerSimulation() {
        val hospital = HospitalNode(hospitalSalt = "SECURE_CLINIC_SALT_777", publicKey = 42)
        val miner = GPUMinerNode(minerAddress = "0xGenomicMiner_Nvidia_H100", publicKey = 42)
        val consensus = PargalConsensusEngine()

        Log.i("PARGAL_LOG", "=========================================================")
        Log.i("PARGAL_LOG", "       PARGAL MULTI-TARGET ONCOLOGY SIMULATOR            ")
        Log.i("PARGAL_LOG", "=========================================================\n")

        // 🧬 Case 1: BRCA1 Gene Screening (Breast Cancer Simulation)
        val breastPatientDna = "ATCGAAATTTTTGGCCATCGATCGATCGATTACGGATCG"
        val brca1Marker = "TACGG"
        executeScreeningPipeline(
            "PATIENT_01_BREAST",
            breastPatientDna,
            brca1Marker,
            "BREAST_CANCER_BRCA1_MUTATION",
            hospital,
            miner,
            consensus
        )

        // 🫁 Case 2: EGFR Gene Screening (Lung Cancer Simulation)
        val lungPatientDna = "GGCCGTTTAAAAGCCGTTTGGCCAAAGCCGGCGG"
        val egfrMarker = "AAAGC"
        executeScreeningPipeline(
            "PATIENT_02_LUNG",
            lungPatientDna,
            egfrMarker,
            "LUNG_CANCER_EGFR_MUTATION",
            hospital,
            miner,
            consensus
        )

        Log.i("PARGAL_LOG", "=========================================================")
        Log.i("PARGAL_LOG", "        PARGAL END-TO-END SIMULATION COMPLETED           ")
        Log.i("PARGAL_LOG", "=========================================================")
    }

    private suspend fun executeScreeningPipeline(
        patientId: String, dna: String, marker: String, diseaseLabel: String,
        hospital: HospitalNode, miner: GPUMinerNode, consensus: PargalConsensusEngine
    ) {
        Log.i("PARGAL_LOG", ">>> STARTING DIAGNOSTIC PIPELINE FOR: $patientId <<<")
        val p2pNetworkChannel = Channel<EncryptedShard>(Channel.UNLIMITED)

        coroutineScope {
            launch {
                Log.d(
                    "PARGAL_LOG",
                    "[Hospital Node] Loading FASTQ biological sequences via memory-mapped buffers..."
                )
                val blindedShards =
                    hospital.processGenomicFile(dna, marker, editDistance = 1, windowSize = 12)
                Log.d(
                    "PARGAL_LOG",
                    "[Hospital Node] Fragmented payload into ${blindedShards.size} active segments."
                )

                for (shard in blindedShards) {
                    Log.d(
                        "PARGAL_LOG",
                        "[P2P Network / Onion Routing] Tunneling Obfuscated Shard Index: ${
                            shard.obfuscatedId.take(12)
                        }..."
                    )
                    p2pNetworkChannel.send(shard)
                    delay(100)
                }
                p2pNetworkChannel.close()
            }

            launch {
                val baseHospitalFee = 200.0

                for (receivedShard in p2pNetworkChannel) {
                    Log.i(
                        "PARGAL_LOG",
                        "\n[Miner GPU Cluster] Intercepted encrypted packet: ${
                            receivedShard.obfuscatedId.take(12)
                        }"
                    )

                    // Displaying the encrypted arrays in the log output as requested
                    Log.d(
                        "PARGAL_LOG",
                        "[Miner GPU Cluster] Encrypted Patient DNA Vector: ${receivedShard.ciphertextPolynomial}"
                    )
                    Log.d(
                        "PARGAL_LOG",
                        "[Miner GPU Cluster] Encrypted Cancer Target Vector: ${
                            receivedShard.ciphertextPolynomial.map { it - 2 }.take(marker.length)
                        } (Targeting Marker Strategy: $diseaseLabel)"
                    )

                    Log.d(
                        "PARGAL_LOG",
                        "[Miner GPU Cluster] Running homomorphic matrix subtraction on hardware cores..."
                    )

                    val proposal =
                        miner.evaluateShardHomomorphic(receivedShard, marker, diseaseLabel)

                    if (proposal.diagnosticLabel != "CLEAN_SEQUENCE") {
                        Log.w(
                            "PARGAL_LOG",
                            "======> [Miner GPU Cluster ALERT] Cryptographic absolute zero localized! Target footprint identified."
                        )
                        Log.w(
                            "PARGAL_LOG",
                            "======> [Miner GPU Cluster ALERT] Hit verified at raw window snippet: [ ${receivedShard.rawTextSnippet} ]"
                        )
                    } else {
                        Log.d(
                            "PARGAL_LOG",
                            "[Miner GPU Cluster] Evaluation trace completed: Clean sequence block."
                        )
                    }

                    // Passing to Server Consensus State Engine
                    consensus.validateAndSettleBlock(proposal, baseHospitalFee)
                }
                Log.i("PARGAL_LOG", ">>> PIPELINE FINISHED FOR: $patientId <<<\n")
            }
        }
    }
}