//! Pargal core engine: BFV (fhe.rs) encryption, blind matching and decryption,
//! exposed to Android through JNI.
//!
//! Layout:
//!   * `engine` – pure Rust, no JNI. All the logic lives here and is unit-tested.
//!   * JNI functions at the bottom – thin, panic-safe wrappers around `engine`.
//!
//! What is real here: key generation, SIMD encoding, public-key encryption,
//! homomorphic subtraction + squaring, decryption and per-variant match checks.
//! Still out of scope for this PoC: client/server process separation,
//! server-side aggregation (rotations), relinearization and key serialization.

pub mod engine {
    use fhe::bfv::{BfvParameters, BfvParametersBuilder, Ciphertext, Encoding, Plaintext, PublicKey, SecretKey};
    use fhe_traits::{FheDecoder, FheDecrypter, FheEncoder, FheEncrypter};
    use std::sync::Arc;

    /// Length of one packed probe / variant window, in slots.
    pub const PATTERN_LEN: usize = 21;

    #[derive(Debug)]
    pub enum EngineError {
        UnsupportedDegree(usize),
        InvalidInput(String),
        Fhe(String),
    }

    impl std::fmt::Display for EngineError {
        fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
            match self {
                EngineError::UnsupportedDegree(n) => write!(
                    f,
                    "ring degree {n} is not supported (use 4096, 8192 or 16384)"
                ),
                EngineError::InvalidInput(m) => write!(f, "invalid input: {m}"),
                EngineError::Fhe(m) => write!(f, "fhe error: {m}"),
            }
        }
    }

    impl std::error::Error for EngineError {}

    fn fhe_err(e: impl std::fmt::Display) -> EngineError {
        EngineError::Fhe(e.to_string())
    }

    /// Ciphertext moduli chosen to stay under the 128-bit-security bounds of the
    /// HomomorphicEncryption.org standard (log q <= 109 / 218 / 438).
    /// The old code used [62, 62] = 124 bits at N=4096, which is above that bound.
    fn moduli_for_degree(degree: usize) -> Result<&'static [usize], EngineError> {
        match degree {
            4096 => Ok(&[36, 36, 37]),             // 109 bits
            8192 => Ok(&[62, 62, 62]),             // 186 bits (<= 218)
            16384 => Ok(&[62, 62, 62, 62, 62, 62]), // 372 bits (<= 438)
            other => Err(EngineError::UnsupportedDegree(other)),
        }
    }

    /// Client-side session. Holds the secret key: must never leave the client.
    pub struct ClientSession {
        params: Arc<BfvParameters>,
        secret_key: SecretKey,
        public_key: PublicKey,
    }

    impl ClientSession {
        pub fn new(degree: usize, plaintext_modulus: u64) -> Result<Self, EngineError> {
            let params = BfvParametersBuilder::new()
                .set_degree(degree)
                .set_plaintext_modulus(plaintext_modulus)
                .set_moduli_sizes(moduli_for_degree(degree)?)
                .build_arc()
                .map_err(fhe_err)?;
            let mut rng = rand::rng();
            let secret_key = SecretKey::random(&params, &mut rng);
            let public_key = PublicKey::new(&secret_key, &mut rng);
            Ok(Self { params, secret_key, public_key })
        }

        pub fn degree(&self) -> usize {
            self.params.degree()
        }

        /// How many PATTERN_LEN-slot windows fit in one ciphertext.
        pub fn windows_per_ciphertext(&self) -> usize {
            self.degree() / PATTERN_LEN
        }

        /// Encrypts a raw slot vector (length <= degree, every value < t).
        pub fn encrypt_slots(&self, slots: &[u64]) -> Result<Ciphertext, EngineError> {
            let n = self.degree();
            let t = self.params.plaintext();
            if slots.len() > n {
                return Err(EngineError::InvalidInput(format!(
                    "{} slots given, ciphertext holds {n}",
                    slots.len()
                )));
            }
            if let Some(bad) = slots.iter().find(|&&v| v >= t) {
                return Err(EngineError::InvalidInput(format!(
                    "slot value {bad} is not below plaintext modulus {t}"
                )));
            }
            let mut padded = slots.to_vec();
            padded.resize(n, 0);
            let pt = Plaintext::try_encode(&padded, Encoding::simd(), &self.params).map_err(fhe_err)?;
            self.public_key
                .try_encrypt(&pt, &mut rand::rng())
                .map_err(fhe_err)
        }

        /// Decrypts a blind-match result ONCE and returns the indices of the
        /// windows that are an exact match (every slot of the window is zero).
        ///
        /// Fixes the old bug: the previous code always checked only the first
        /// window and decrypted the same ciphertext once per variant.
        pub fn decrypt_find_matches(
            &self,
            result: &Ciphertext,
            num_windows: usize,
        ) -> Result<Vec<usize>, EngineError> {
            if num_windows > self.windows_per_ciphertext() {
                return Err(EngineError::InvalidInput(format!(
                    "{num_windows} windows requested, at most {} fit",
                    self.windows_per_ciphertext()
                )));
            }
            let pt = self.secret_key.try_decrypt(result).map_err(fhe_err)?;
            let slots = Vec::<u64>::try_decode(&pt, Encoding::simd()).map_err(fhe_err)?;
            Ok((0..num_windows)
                .filter(|w| {
                    let start = w * PATTERN_LEN;
                    slots[start..start + PATTERN_LEN].iter().all(|&v| v == 0)
                })
                .collect())
        }
    }

    /// Server-side blind match: (batch - marker)^2, slot by slot.
    /// Takes no session and no secret key: it only sees ciphertexts.
    /// Since t is prime, (a - b)^2 = 0 mod t exactly when a = b.
    pub fn blind_match(batch: &Ciphertext, marker: &Ciphertext) -> Ciphertext {
        let diff = batch - marker;
        &diff * &diff
    }

    /// Packs up to `windows` variants into slots, PATTERN_LEN slots each.
    /// Shorter variants are zero-padded, longer ones are truncated.
    pub fn pack_variants<S: AsRef<str>>(variants: &[S], windows: usize) -> Result<Vec<u64>, EngineError> {
        if variants.len() > windows {
            return Err(EngineError::InvalidInput(format!(
                "{} variants given, at most {windows} fit",
                variants.len()
            )));
        }
        let mut slots = vec![0u64; windows * PATTERN_LEN];
        for (v, seq) in variants.iter().enumerate() {
            for (c, b) in seq.as_ref().bytes().take(PATTERN_LEN).enumerate() {
                slots[v * PATTERN_LEN + c] = b as u64;
            }
        }
        Ok(slots)
    }

    /// Repeats one probe in every window, so one ciphertext checks all variants.
    pub fn broadcast_marker(probe: &str, windows: usize) -> Result<Vec<u64>, EngineError> {
        if probe.len() != PATTERN_LEN {
            return Err(EngineError::InvalidInput(format!(
                "probe must be exactly {PATTERN_LEN} characters, got {}",
                probe.len()
            )));
        }
        let probes = vec![probe; windows];
        pack_variants(&probes, windows)
    }
}

// ---------------------------------------------------------------------------
// JNI layer
// ---------------------------------------------------------------------------

use engine::{blind_match, ClientSession};
use fhe::bfv::Ciphertext;
use fhe_traits::Serialize;
use jni::objects::{JClass, JLongArray};
use jni::sys::{jlong, jlongArray};
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};

/// Runs `f`, turning both `Err` and panics into a Java exception instead of
/// crashing the app (a panic crossing an `extern` boundary aborts the process).
fn guarded<T>(env: &mut JNIEnv, fallback: T, f: impl FnOnce(&mut JNIEnv) -> Result<T, String>) -> T {
    let outcome = catch_unwind(AssertUnwindSafe(|| f(env)));
    let message = match outcome {
        Ok(Ok(value)) => return value,
        Ok(Err(msg)) => msg,
        Err(_) => "panic inside pargal_core_engine".to_string(),
    };
    // If an exception is already pending, keep it.
    if !env.exception_check().unwrap_or(false) {
        let _ = env.throw_new("java/lang/IllegalStateException", message);
    }
    fallback
}

/// Handles are raw pointers in a `jlong`. These checks catch null handles;
/// Kotlin still has to free every handle exactly once.
unsafe fn session_ref<'a>(ptr: jlong) -> Result<&'a ClientSession, String> {
    (ptr as *const ClientSession).as_ref().ok_or_else(|| "null session handle".to_string())
}

unsafe fn ciphertext_ref<'a>(ptr: jlong) -> Result<&'a Ciphertext, String> {
    (ptr as *const Ciphertext).as_ref().ok_or_else(|| "null ciphertext handle".to_string())
}

fn into_handle<T>(value: T) -> jlong {
    Box::into_raw(Box::new(value)) as jlong
}

#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeInitSession(
    mut env: JNIEnv,
    _class: JClass,
    ring_degree: jlong,
    plaintext_modulus: jlong,
) -> jlong {
    guarded(&mut env, 0, |_| {
        if ring_degree <= 0 || plaintext_modulus <= 1 {
            return Err("ring degree and plaintext modulus must be positive".into());
        }
        let session = ClientSession::new(ring_degree as usize, plaintext_modulus as u64)
            .map_err(|e| e.to_string())?;
        Ok(into_handle(session))
    })
}

#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeEncryptSimdVector(
    mut env: JNIEnv,
    _class: JClass,
    session_ptr: jlong,
    input_array: JLongArray,
) -> jlong {
    guarded(&mut env, 0, |env| {
        let session = unsafe { session_ref(session_ptr)? };
        let len = env.get_array_length(&input_array).map_err(|e| e.to_string())? as usize;
        let mut buf = vec![0i64; len];
        env.get_long_array_region(&input_array, 0, &mut buf)
            .map_err(|e| e.to_string())?;
        if buf.iter().any(|&v| v < 0) {
            return Err("slot values must be non-negative".into());
        }
        let slots: Vec<u64> = buf.into_iter().map(|v| v as u64).collect();
        let ct = session.encrypt_slots(&slots).map_err(|e| e.to_string())?;
        Ok(into_handle(ct))
    })
}

/// Server side: needs only the two ciphertexts, never the session / secret key.
#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeHomomorphicBlindMatch(
    mut env: JNIEnv,
    _class: JClass,
    shard_cipher_ptr: jlong,
    marker_cipher_ptr: jlong,
) -> jlong {
    guarded(&mut env, 0, |_| {
        let shard = unsafe { ciphertext_ref(shard_cipher_ptr)? };
        let marker = unsafe { ciphertext_ref(marker_cipher_ptr)? };
        Ok(into_handle(blind_match(shard, marker)))
    })
}

/// Client side: decrypts once, returns the indices of matching windows.
#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeDecryptAndFindMatches(
    mut env: JNIEnv,
    _class: JClass,
    session_ptr: jlong,
    result_cipher_ptr: jlong,
    num_windows: jlong,
) -> jlongArray {
    guarded(&mut env, std::ptr::null_mut(), |env| {
        let session = unsafe { session_ref(session_ptr)? };
        let ct = unsafe { ciphertext_ref(result_cipher_ptr)? };
        if num_windows < 0 {
            return Err("num_windows must be non-negative".into());
        }
        let hits: Vec<i64> = session
            .decrypt_find_matches(ct, num_windows as usize)
            .map_err(|e| e.to_string())?
            .into_iter()
            .map(|i| i as i64)
            .collect();
        let array = env.new_long_array(hits.len() as i32).map_err(|e| e.to_string())?;
        env.set_long_array_region(&array, 0, &hits).map_err(|e| e.to_string())?;
        Ok(array.into_raw())
    })
}

#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeFreeCiphertext(
    _env: JNIEnv,
    _class: JClass,
    cipher_ptr: jlong,
) {
    if cipher_ptr != 0 {
        unsafe { drop(Box::from_raw(cipher_ptr as *mut Ciphertext)) };
    }
}

#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeDestroySession(
    _env: JNIEnv,
    _class: JClass,
    session_ptr: jlong,
) {
    if session_ptr != 0 {
        unsafe { drop(Box::from_raw(session_ptr as *mut ClientSession)) };
    }
}

#[no_mangle]
pub extern "system" fn Java_poc_pargal_pargalsimulator_PargalRustBridge_nativeGetCiphertextSizeBytes(
    mut env: JNIEnv,
    _class: JClass,
    cipher_ptr: jlong,
) -> jlong {
    guarded(&mut env, 0, |_| {
        let ct = unsafe { ciphertext_ref(cipher_ptr)? };
        Ok(ct.to_bytes().len() as jlong)
    })
}

// ---------------------------------------------------------------------------
// Tests: run with `cargo test --release` (debug builds of FHE are slow).
// ---------------------------------------------------------------------------

#[cfg(test)]
mod tests {
    use super::engine::*;

    const TARGET: &str = "ATCGCTAGCTAGCTAGCATCG";
    const DECOY: &str = "GCTAGCTAGCTAGCTAGCTAG";

    /// Runs the full pipeline for one batch and returns the matching indices.
    fn screen(degree: usize, variants: &[&str]) -> Vec<usize> {
        let client = ClientSession::new(degree, 65537).unwrap();
        let w = client.windows_per_ciphertext();
        let batch = client.encrypt_slots(&pack_variants(variants, w).unwrap()).unwrap();
        let marker = client.encrypt_slots(&broadcast_marker(TARGET, w).unwrap()).unwrap();
        let result = blind_match(&batch, &marker); // server step, no secret key
        client.decrypt_find_matches(&result, variants.len()).unwrap()
    }

    fn batch_with_targets_at(len: usize, targets: &[usize]) -> Vec<&'static str> {
        (0..len).map(|i| if targets.contains(&i) { TARGET } else { DECOY }).collect()
    }

    #[test]
    fn finds_target_at_window_105_n4096() {
        // Same position as the 1 MB benchmark: line 4200 -> batch 21, window 105.
        // The old decrypt loop never found it.
        assert_eq!(screen(4096, &batch_with_targets_at(195, &[105])), vec![105]);
    }

    #[test]
    fn no_false_positives() {
        assert!(screen(4096, &batch_with_targets_at(195, &[])).is_empty());
    }

    #[test]
    fn multiple_hits_including_first_and_last_window() {
        assert_eq!(screen(4096, &batch_with_targets_at(195, &[0, 77, 194])), vec![0, 77, 194]);
    }

    #[test]
    fn prefix_or_one_base_change_is_not_a_match() {
        let prefix = &TARGET[..20];
        let mut one_off = TARGET.to_string();
        one_off.replace_range(10..11, "T");
        let one_off: &str = Box::leak(one_off.into_boxed_str());
        assert!(screen(4096, &[prefix, one_off, "A", ""]).is_empty());
    }

    #[test]
    fn works_at_n8192() {
        assert_eq!(screen(8192, &batch_with_targets_at(390, &[389])), vec![389]);
    }

    #[test]
    fn rejects_unsupported_degree_and_bad_input() {
        assert!(ClientSession::new(2048, 65537).is_err());
        let client = ClientSession::new(4096, 65537).unwrap();
        assert!(client.encrypt_slots(&vec![0; 4097]).is_err());
        assert!(client.encrypt_slots(&[70000]).is_err());
        assert!(broadcast_marker("ACGT", 10).is_err());
        assert!(pack_variants(&vec![DECOY; 196], 195).is_err());
    }
}
