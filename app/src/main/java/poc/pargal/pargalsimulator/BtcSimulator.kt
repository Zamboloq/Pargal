package poc.pargal.pargalsimulator

import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

// ============================================
// 1. کلاس بلاک (Block)
// ============================================
data class Block(
    val index: Int,
    val previousHash: String,
    val timestamp: Long,
    val data: String, // لیست تراکنش‌ها به صورت ساده
    var nonce: Long = 0,
    var hash: String = ""
) {
    // محاسبه هش بلاک با استفاده از SHA-256
    fun calculateHash(): String {
        val input = "$index$previousHash$timestamp$data$nonce"
        return sha256(input)
    }

    // ماینینگ: پیدا کردن نانس‌ای که هش با سختی (تعداد صفرهای ابتدایی) مطابقت داشته باشد
    fun mineBlock(difficulty: Int): String {
        val target = "0".repeat(difficulty) // مثلاً برای difficulty=4 => "0000"
        var found = false
        var currentHash = ""

        while (!found) {
            nonce++
            currentHash = calculateHash()
            if (currentHash.startsWith(target)) {
                found = true
                hash = currentHash
            }
        }
        return hash
    }

    companion object {
        // تابع هش SHA-256
        fun sha256(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}

// ============================================
// 2. کلاس بلاک‌چین (Blockchain)
// ============================================
class Blockchain(private val difficulty: Int = 4) {
    private val chain = mutableListOf<Block>()
    private val pendingTransactions = mutableListOf<String>()

    init {
        // ایجاد بلاک پیدایش (Genesis Block)
        val genesisBlock = Block(
            index = 0,
            previousHash = "0",
            timestamp = System.currentTimeMillis(),
            data = "Genesis Block",
            nonce = 0
        ).apply {
            hash = calculateHash() // بلاک پیدایش نیازی به ماین ندارد
        }
        chain.add(genesisBlock)
    }

    // دریافت آخرین بلاک
    fun getLatestBlock(): Block = chain.last()

    // افزودن تراکنش جدید به صف
    fun addTransaction(transaction: String) {
        pendingTransactions.add(transaction)
    }

    // استخراج بلاک جدید (ماینینگ)
    fun mineBlock(minerAddress: String): Block? {
        if (pendingTransactions.isEmpty()) {
            println("⚠️ هیچ تراکنشی برای ماینینگ وجود ندارد.")
            return null
        }

        // ایجاد بلاک جدید
        val newBlock = Block(
            index = chain.size,
            previousHash = getLatestBlock().hash,
            timestamp = System.currentTimeMillis(),
            data = pendingTransactions.joinToString(" | "),
            nonce = Random.nextLong(0, 1000000)
        )

        println("⛏️ شروع ماینینگ بلاک #${newBlock.index} با سختی $difficulty...")
        val startTime = System.currentTimeMillis()
        val hash = newBlock.mineBlock(difficulty)
        val endTime = System.currentTimeMillis()

        println("✅ بلاک #${newBlock.index} استخراج شد! (زمان: ${endTime - startTime}ms)")
        println("   هش: $hash")
        println("   نانس: ${newBlock.nonce}")

        // اضافه کردن بلاک به زنجیره
        chain.add(newBlock)
        pendingTransactions.clear()

        // پاداش ماینر (به عنوان یک تراکنش نمادین)
        println("💰 پاداش ۵۰ سکه به ماینر ($minerAddress) تعلق گرفت.")

        return newBlock
    }

    // اعتبارسنجی زنجیره (بررسی اینکه هیچ بلاکی دستکاری نشده باشد)
    fun isChainValid(): Boolean {
        for (i in 1 until chain.size) {
            val current = chain[i]
            val previous = chain[i - 1]

            // ۱. بررسی اینکه هش فعلی درست محاسبه شده باشد
            if (current.hash != current.calculateHash()) {
                println("❌ بلاک #${current.index} هش نامعتبر دارد!")
                return false
            }

            // ۲. بررسی اینکه اشاره به بلاک قبلی درست باشد
            if (current.previousHash != previous.hash) {
                println("❌ بلاک #${current.index} به بلاک قبلی خود اشاره اشتباهی دارد!")
                return false
            }

            // ۳. بررسی اینکه هش با سختی مطابقت داشته باشد
            if (!current.hash.startsWith("0".repeat(difficulty))) {
                println("❌ بلاک #${current.index} سختی را رعایت نکرده است!")
                return false
            }
        }
        return true
    }

    // نمایش کامل زنجیره
    fun printChain() {
        println("\n========== بلاک‌چین ==========")
        chain.forEach { block ->
            println("""
                بلاک #${block.index}
                  هش قبلی: ${block.previousHash}
                  هش: ${block.hash}
                  داده: ${block.data}
                  نانس: ${block.nonce}
                  زمان: ${block.timestamp}
                -------------------------------
            """.trimIndent())
        }
        println("تعداد کل بلاک‌ها: ${chain.size}\n")
    }
}

// ============================================
// 3. شبیه‌سازی ماینرها ( Miner )
// ============================================
class Miner(
    val name: String,
    private val blockchain: Blockchain,
    private val isRunning: AtomicBoolean
) : Runnable {
    private var minedCount = 0

    override fun run() {
        while (isRunning.get()) {
            // هر ماینر سعی می‌کند یک بلاک جدید استخراج کند
            // برای اینکه همزمانی را شبیه‌سازی کنیم، ماینرها با تاخیر تصادفی کار می‌کنند
            Thread.sleep(Random.nextLong(500, 2000))

            // اضافه کردن یک تراکنش تصادفی (برای شبیه‌سازی)
            val tx = "تراکنش از $name در زمان ${System.currentTimeMillis()}"
            blockchain.addTransaction(tx)

            // تلاش برای ماین کردن
            val block = blockchain.mineBlock(name)
            if (block != null) {
                minedCount++
                println("🏆 $name بلاک #${block.index} را استخراج کرد! (مجموع: $minedCount)")
            }
        }
    }

    fun getMinedCount(): Int = minedCount
}