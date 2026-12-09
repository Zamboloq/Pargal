package poc.pargal.pargalsimulator

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var statusHeaderView: TextView
    private lateinit var telemetryConsoleView: TextView
    private lateinit var simulatorCoordinator: PargalSimulationCoordinator
    private val uiEventLines = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        simulatorCoordinator = PargalSimulationCoordinator(applicationContext)

        val scrollView = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 48)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val title = TextView(this).apply {
            text = "PARGAL L1 UNIVERSAL FHE SIMULATOR\n(6 Domains | >10.5 MB Files | Ring N=4096)"
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }
        layout.addView(title)

        val scenarios = listOf(
            "1. Oncology Genomics (>10.5 MB VCF + TEE)" to PargalDomain.ONCOLOGY_GENOMICS,
            "2. Pharmacogenomics (3x >10.5 MB Congestion)" to PargalDomain.PHARMACOGENOMICS,
            "3. Enterprise SOC Cyber Logs (ZK-FHE + Slashing)" to PargalDomain.CYBERSECURITY_SOC,
            "4. FinTech AML & Image Steganography" to PargalDomain.FINTECH_AML_STEGANO,
            "5. Cross-Bank KYC & Insurance Fraud Screening" to PargalDomain.CROSS_BANK_KYC_FRAUD,
            "6. AI Model Watermark & Source-Code Leak Audit" to PargalDomain.AI_CODE_IP_AUDIT
        )

        for ((label, domain) in scenarios) {
            layout.addView(Button(this).apply {
                text = label
                setOnClickListener { triggerDomainSimulation(label, domain) }
            })
        }

        statusHeaderView = TextView(this).apply {
            text = "\nStatus: Ready (Select a scenario above)"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 24, 0, 12)
        }
        layout.addView(statusHeaderView)

        telemetryConsoleView = TextView(this).apply {
            text = "Key execution telemetry will appear here..."
            textSize = 12.5f
            typeface = Typeface.MONOSPACE
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            setTextColor(Color.parseColor("#E0E0E0"))
            setPadding(28, 28, 28, 28)
        }
        layout.addView(telemetryConsoleView)

        scrollView.addView(layout)
        setContentView(scrollView)
    }

    private fun triggerDomainSimulation(label: String, domain: PargalDomain) {
        // Reset UI console for each new scenario run
        uiEventLines.clear()
        statusHeaderView.text = "\n⏳ Running: $label..."
        telemetryConsoleView.text = "Initializing isolated session & generating >10.5 MB file..."

        CoroutineScope(Dispatchers.Default).launch {
            simulatorCoordinator.executeScenario(
                domain = domain,
                onUiEvent = { eventLine ->
                    CoroutineScope(Dispatchers.Main).launch {
                        uiEventLines.add(eventLine)
                        telemetryConsoleView.text = uiEventLines.joinToString("\n\n")
                    }
                },
                onComplete = { summary ->
                    CoroutineScope(Dispatchers.Main).launch {
                        statusHeaderView.text = "\n$summary"
                    }
                }
            )
        }
    }
}