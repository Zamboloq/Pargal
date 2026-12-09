package poc.pargal.pargalsimulator

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.method.ScrollingMovementMethod
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var coordinator: PargalSimulationCoordinator
    private lateinit var statusTextView: TextView
    private lateinit var telemetryTextView: TextView
    private val telemetryLogBuilder = StringBuilder()
    private var isRunning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        coordinator = PargalSimulationCoordinator(applicationContext)

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F172A"))
            setPadding(32, 48, 32, 32)
        }

        val titleText = TextView(this).apply {
            text = "🛡️ PARGĀL (V2) — Confidential FHE Engine"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#38BDF8"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 12)
        }
        rootLayout.addView(titleText)

        statusTextView = TextView(this).apply {
            text = "Status: Ready (Pure-Rust BFV Core Loaded: ${PargalRustBridge.isNativeLoaded})"
            textSize = 13f
            setTextColor(Color.parseColor("#A7F3D0"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        rootLayout.addView(statusTextView)

        // Button 0: Real 1.00 MB VCF Zero-Simulation Benchmark (For Investor Proof)
        val btnRealBenchmark = Button(this).apply {
            text = "⏱️ BENCHMARK: 1MB REAL VCF (ZERO SIMULATION)"
            setBackgroundColor(Color.parseColor("#B45309"))
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setOnClickListener {
                if (!isRunning) {
                    triggerRealVcfBenchmark()
                }
            }
        }
        rootLayout.addView(btnRealBenchmark, createButtonParams())

        // 6 Enterprise Domain Scenario Buttons
        val domainButtons = listOf(
            Triple("1. Oncology Genomics (>25MB VCF + TEE)", PargalDomain.ONCOLOGY_GENOMICS, "#1E40AF"),
            Triple("2. Pharmacogenomics (3x Concurrent Clinics)", PargalDomain.PHARMACOGENOMICS, "#065F46"),
            Triple("3. Enterprise SOC Cyber Logs (ZK + Slashing)", PargalDomain.CYBERSECURITY_SOC, "#991B1B"),
            Triple("4. FinTech AML & Image Steganography", PargalDomain.FINTECH_AML_STEGANO, "#5B21B6"),
            Triple("5. Cross-Bank KYC & Insurance Fraud", PargalDomain.CROSS_BANK_KYC_FRAUD, "#0F766E"),
            Triple("6. AI Model Watermark & Code IP Audit", PargalDomain.AI_CODE_IP_AUDIT, "#3730A3")
        )

        for ((label, domain, hexColor) in domainButtons) {
            val btn = Button(this).apply {
                text = label
                textSize = 12f
                setBackgroundColor(Color.parseColor(hexColor))
                setTextColor(Color.WHITE)
                setOnClickListener {
                    if (!isRunning) {
                        triggerDomainSimulation(domain)
                    }
                }
            }
            rootLayout.addView(btn, createButtonParams())
        }

        val consoleHeader = TextView(this).apply {
            text = "LIVE EXECUTION & CRYPTO TELEMETRY:"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 20, 0, 8)
        }
        rootLayout.addView(consoleHeader)

        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1.0f
            )
            setBackgroundColor(Color.parseColor("#020617"))
            setPadding(20, 20, 20, 20)
        }

        telemetryTextView = TextView(this).apply {
            text = "Tap the Gold Benchmark Button above to run a 100% real, unsimulated 1.00 MB VCFv4.2 homomorphic scan using our Pure-Rust BFV engine..."
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#E2E8F0"))
            movementMethod = ScrollingMovementMethod()
        }
        scrollView.addView(telemetryTextView)
        rootLayout.addView(scrollView)

        setContentView(rootLayout)
    }

    private fun createButtonParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(0, 0, 0, 12)
        }
    }

    private fun triggerRealVcfBenchmark() {
        isRunning = true
        statusTextView.text = "Status: Running 1.00 MB Real Rust BFV Benchmark..."
        telemetryLogBuilder.clear()
        telemetryTextView.text = ""

        lifecycleScope.launch(Dispatchers.Default) {
            coordinator.runRealOneMegabyteVcfBenchmark(
                onUiEvent = { eventMsg ->
                    runOnUiThread {
                        telemetryLogBuilder.append("$eventMsg\n")
                        telemetryTextView.text = telemetryLogBuilder.toString()
                    }
                },
                onComplete = { finalSummary ->
                    runOnUiThread {
                        isRunning = false
                        statusTextView.text = "Status: $finalSummary"
                    }
                }
            )
        }
    }

    private fun triggerDomainSimulation(domain: PargalDomain) {
        isRunning = true
        statusTextView.text = "Status: Executing ${domain.name}..."
        telemetryLogBuilder.clear()
        telemetryTextView.text = ""

        lifecycleScope.launch(Dispatchers.Default) {
            coordinator.executeScenario(
                domain = domain,
                onUiEvent = { eventMsg ->
                    runOnUiThread {
                        telemetryLogBuilder.append("$eventMsg\n")
                        telemetryTextView.text = telemetryLogBuilder.toString()
                    }
                },
                onComplete = { finalSummary ->
                    runOnUiThread {
                        isRunning = false
                        statusTextView.text = "Status: $finalSummary"
                    }
                }
            )
        }
    }
}
