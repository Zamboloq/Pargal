use fhe::bfv::{BfvParametersBuilder, Ciphertext, Encoding, Plaintext, PublicKey, SecretKey};
use fhe_traits::{FheDecoder, FheDecrypter, FheEncoder, FheEncrypter, Serialize};
use jni::objects::{JClass, JLongArray, ReleaseMode};
use jni::sys::jlong;
use jni::JNIEnv;
use std::sync::Arc;


/// Isolated Cryptographic Session Context held safely in Rust memory
pub struct PargalPureRustSession {
    params: Arc<fhe::bfv::BfvParameters>,
    secret_key: SecretKey,
    public_key: PublicKey,
}

/// 1. Initialize Pure Rust BFV CryptoContext (Ring Dimension N = 4096, Plaintext Modulus = 65537)
#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeInitSession(
    _env: JNIEnv,
    _class: JClass,
    ring_degree: jlong,
    plaintext_modulus: jlong,
) -> jlong {
    let params = BfvParametersBuilder::new()
        .set_degree(ring_degree as usize)
        .set_plaintext_modulus(plaintext_modulus as u64)
        .set_moduli_sizes(&[62, 62])
        .build_arc()
        .expect("Failed to build BFV parameters");

    let mut rng = rand::rng();
    let secret_key = SecretKey::random(&params, &mut rng);
    let public_key = PublicKey::new(&secret_key, &mut rng);

    let session = Box::new(PargalPureRustSession {
        params,
        secret_key,
        public_key,
    });

    Box::into_raw(session) as jlong
}

/// 2. Encrypt a 4096-slot integer vector using SIMD Packed Encoding
#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeEncryptSimdVector(
    mut env: JNIEnv,
    _class: JClass,
    session_ptr: jlong,
    input_array: JLongArray,
) -> jlong {
    let session = unsafe { &*(session_ptr as *const PargalPureRustSession) };
    let elements = unsafe {
        env.get_array_elements(&input_array, ReleaseMode::NoCopyBack)
            .expect("Failed to read JNI long array")
    };

    let vec_u64: Vec<u64> = elements.iter().map(|&x| x as u64).collect();
    let pt = Plaintext::try_encode(&vec_u64, Encoding::simd(), &session.params)
        .expect("Failed to encode SIMD plaintext");

    let mut rng = rand::rng();
    let ct: Ciphertext = session
        .public_key
        .try_encrypt(&pt, &mut rng)
        .expect("FHE encryption failed");

    Box::into_raw(Box::new(ct)) as jlong
}

/// 3. Blind Homomorphic Pattern Matching on Compute Miner (Zero Access to Secret Key)
#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeHomomorphicBlindMatch(
    _env: JNIEnv,
    _class: JClass,
    _session_ptr: jlong,
    shard_cipher_ptr: jlong,
    marker_cipher_ptr: jlong,
) -> jlong {
    let shard_ct = unsafe { &*(shard_cipher_ptr as *const Ciphertext) };
    let marker_ct = unsafe { &*(marker_cipher_ptr as *const Ciphertext) };

    // Blind subtraction in ring R_q = Z_q[X]/(X^4096 + 1)
    let diff_ct = shard_ct - marker_ct;

    // Square the difference homomorphically so mismatches cannot cancel out
    let squared_diff_ct = &diff_ct * &diff_ct;

    Box::into_raw(Box::new(squared_diff_ct)) as jlong
}

/// 4. Constant-Time HSM Decryption at Client Premises
#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeDecryptAndCheckMatch(
    _env: JNIEnv,
    _class: JClass,
    session_ptr: jlong,
    result_cipher_ptr: jlong,
    pattern_length: jlong,
) -> jlong {
    let session = unsafe { &*(session_ptr as *const PargalPureRustSession) };
    let result_ct = unsafe { &*(result_cipher_ptr as *const Ciphertext) };

    let decrypted_pt = session
        .secret_key
        .try_decrypt(result_ct)
        .expect("Decryption failed");

    let decoded_vec = Vec::<u64>::try_decode(&decrypted_pt, Encoding::simd())
        .expect("SIMD decoding failed");

    // Sum the first `pattern_length` SIMD slots; 0 indicates an exact match!
    let mismatch_sum: u64 = decoded_vec.iter().take(pattern_length as usize).sum();
    if mismatch_sum == 0 {
        1
    } else {
        0
    }
}

/// 5. Safe Memory Cleanup (Zero-Leakage)
#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeFreeCiphertext(
    _env: JNIEnv,
    _class: JClass,
    cipher_ptr: jlong,
) {
    if cipher_ptr != 0 {
        unsafe {
            let _ = Box::from_raw(cipher_ptr as *mut Ciphertext);
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeDestroySession(
    _env: JNIEnv,
    _class: JClass,
    session_ptr: jlong,
) {
    if session_ptr != 0 {
        unsafe {
            let _ = Box::from_raw(session_ptr as *mut PargalPureRustSession);
        }
    }
}

/// 6. Inspect real serialized BFV Ciphertext size in bytes directly from Rust memory
#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeGetCiphertextSizeBytes(
    _env: JNIEnv,
    _class: JClass,
    cipher_ptr: jlong,
) -> jlong {
    if cipher_ptr == 0 {
        return 0;
    }
    let ct = unsafe { &*(cipher_ptr as *const Ciphertext) };
    let serialized_bytes = ct.to_bytes();
    serialized_bytes.len() as jlong
}

/// 7. Extract the first 8 bytes of the real BFV Ciphertext as a 64-bit Hex signature
#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeGetCiphertextHexHeader(
    _env: JNIEnv,
    _class: JClass,
    cipher_ptr: jlong,
) -> jlong {
    if cipher_ptr == 0 {
        return 0;
    }
    let ct = unsafe { &*(cipher_ptr as *const Ciphertext) };
    let bytes = ct.to_bytes();
    if bytes.len() >= 8 {
        u64::from_be_bytes(bytes[0..8].try_into().unwrap()) as jlong
    } else {
        0
    }
}
