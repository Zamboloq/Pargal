package poc.pargal.pargalsimulator

import android.content.Context
import android.util.Log
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.security.SecureRandom

object RealisticDataGenerator {
    private val random = SecureRandom()
    const val MIN_FILE_SIZE_BYTES =  26_214_400L // 25.00 MB physical file on disk (~105 SIMD shards)

    fun generateLargeGenomicVcfFile(
        context: Context,
        fileName: String,
        mutationsToInject: List<String>,
        targetBytes: Long = MIN_FILE_SIZE_BYTES
    ): File = generateStreamFile(context, fileName, listOf("A", "T", "C", "G"), mutationsToInject, targetBytes, "Genomic VCF")

    fun generateLargeEnterpriseLogFile(
        context: Context,
        fileName: String,
        attackSignatures: List<String>,
        targetBytes: Long = MIN_FILE_SIZE_BYTES
    ): File = generateStreamFile(context, fileName, listOf("GET_200_OK_", "POST_AUTH_PASS_", "DB_READ_12MS_", "CACHE_HIT_99_"), attackSignatures, targetBytes, "SOC Cyber Log")

    fun generateFinTechAndSteganoFile(
        context: Context,
        fileName: String,
        hiddenPayloads: List<String>,
        targetBytes: Long = MIN_FILE_SIZE_BYTES
    ): File = generateStreamFile(context, fileName, listOf("TX_SWIFT_CLR_", "DCT_COEFF_04_", "IBAN_VERIFIED_", "IMG_BLK_8X8_"), hiddenPayloads, targetBytes, "FinTech/Stegano")

    fun generateCrossBankKycFile(
        context: Context,
        fileName: String,
        fraudHashes: List<String>,
        targetBytes: Long = MIN_FILE_SIZE_BYTES
    ): File = generateStreamFile(context, fileName, listOf("KYC_HASH_991A_", "INS_CLAIM_OK_", "ACCT_ACTIVE_01_", "CREDIT_SCORE_A_"), fraudHashes, targetBytes, "Cross-Bank KYC/Fraud")

    fun generateSourceCodeWatermarkFile(
        context: Context,
        fileName: String,
        watermarks: List<String>,
        targetBytes: Long = MIN_FILE_SIZE_BYTES
    ): File = generateStreamFile(context, fileName, listOf("FUNC_INIT_VEC_", "CLASS_NODE_PTR_", "IMPORT_STD_LIB_", "LOOP_MATRIX_OP_"), watermarks, targetBytes, "Proprietary Code/AI Repo")

    /**
     * Universal generator for any custom domain dataset (>10.5 MB)
     */
    fun generateCustomPatternFile(
        context: Context,
        fileName: String,
        domainName: String,
        backgroundTokens: List<String>,
        targetPatternsToInject: List<String>,
        targetBytes: Long = MIN_FILE_SIZE_BYTES
    ): File = generateStreamFile(context, fileName, backgroundTokens, targetPatternsToInject, targetBytes, domainName)

    private fun generateStreamFile(
        context: Context,
        fileName: String,
        fillerTokens: List<String>,
        injections: List<String>,
        targetBytes: Long,
        domainLabel: String
    ): File {
        val file = File(context.filesDir, fileName)
        val injectionPoints = injections.mapIndexed { idx, _ -> ((targetBytes / (injections.size + 1)) * (idx + 1)) }

        BufferedWriter(FileWriter(file), 65536).use { writer ->
            var bytesWritten = 0L
            var nextIdx = 0
            while (bytesWritten < targetBytes) {
                if (nextIdx < injectionPoints.size && bytesWritten >= injectionPoints[nextIdx]) {
                    val target = injections[nextIdx]
                    writer.write(target)
                    bytesWritten += target.length
                    nextIdx++
                } else {
                    val token = fillerTokens[random.nextInt(fillerTokens.size)]
                    writer.write(token)
                    bytesWritten += token.length
                }
            }
        }
        val sizeMb = file.length() / (1024.0 * 1024.0)
        Log.i("PARGAL_LOG", "[Storage | Android Sandbox] Created $domainLabel file at: '${file.absolutePath}' | Size: ${"%.2f".format(sizeMb)} MB")
        return file
    }
}
