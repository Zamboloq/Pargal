package poc.pargal.pargalsimulator

import android.os.Build
import android.util.Log

object PargalRustBridge {
    var isNativeLoaded = false
        private set

    init {
        try {
            System.loadLibrary("pargal_core_engine")
            isNativeLoaded = true
            Log.i("PARGAL_LOG", "[Rust Native Bridge] Loaded Pure-Rust BFV Engine (libpargal_core_engine.so) successfully!")
        } catch (e: UnsatisfiedLinkError) {
            isNativeLoaded = false
            Log.e("PARGAL_LOG", "[Rust Native Bridge] Load Failed! Supported ABIs: ${Build.SUPPORTED_ABIS.joinToString()} | Exact Reason: ${e.message}")
        }
    }

    external fun nativeInitSession(ringDegree: Long = 4096L, plaintextModulus: Long = 65537L): Long
    external fun nativeEncryptSimdVector(sessionPtr: Long, data: LongArray): Long
    external fun nativeHomomorphicBlindMatch(sessionPtr: Long, shardCipherPtr: Long, markerCipherPtr: Long): Long
    external fun nativeDecryptAndCheckMatch(sessionPtr: Long, resultCipherPtr: Long, patternLength: Long): Long
    external fun nativeFreeCiphertext(cipherPtr: Long)
    external fun nativeDestroySession(sessionPtr: Long)
    external fun nativeGetCiphertextSizeBytes(cipherPtr: Long): Long
    external fun nativeGetCiphertextHexHeader(cipherPtr: Long): Long

}
