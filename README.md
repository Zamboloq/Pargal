# Pargal Network Core Engine

Pargal is an enterprise-grade, privacy-preserving Layer-1 blockchain protocol purpose-built as an oncology and bioinformatics computing engine. Driven by a native **Proof of Useful Work (PoUW)** consensus model, Pargal safely crowdsources global hardware power to execute complex cancer genomic sequence alignments over Fully Homomorphic Encryption (FHE) without violating international medical privacy frameworks (HIPAA/GDPR compliance).

---

## 🏗️ Technical Stack & Monorepo Component Architecture

To guarantee strict isolation of concerns, maximum execution speed, and high modularity, Pargal breaks its infrastructure into decoupled application layers and a highly optimized, modular **Rust Workspace** core:

```mermaid
graph TD
    subgraph Kotlin/Ktor Application Layers
        A[Android Client App] -->|gRPC/WebSockets| B(Ktor Edge Node Server)
    end

    subgraph Modular Rust Workspace Core
        B -->|JNI / UniFFI Bridge| C[pargal-ffi-bindings]
        C --> D[pargal-bio-sharding]
        C --> E[pargal-crypto]
        C --> F[pargal-economics]
        C --> G[pargal-zk-proof]
        C --> H[pargal-ledger-mmr]
    end

    E -->|BGV/BFV Operations| I[Distributed GPU Miner Mesh]
```

### 🦀 The Decoupled Rust Core Components (`components/`)
* **`pargal-crypto`**: The cryptographic engine managing discrete integer-based BGV/BFV FHE parameters, key pairs, and homomorphic re-randomization algorithms.
* **`pargal-bio-sharding`**: The biological processing module executing the Dynamic Overlapping Slicing matrix, Sliding Window filters, and Salted OPRF index blinding.
* **`pargal-economics`**: The game-theoretic engine controlling demand-side pricing calculations, native token escrow rules, the inflation/deflation flywheel, and automated validator slashing logic.
* **`pargal-zk-proof`**: The zero-knowledge settlement layer generating Groth16/PLONK cumulative product check verification proofs.
* **`pargal-ledger-mmr`**: The immutable storage layer managing the Append-Only Merkle Mountain Range trees and the State Pruning engine algorithms.
* **`pargal-ffi-bindings`**: The orchestrator cross-compilation layer exposing atomic C-exports consumed natively by both Ktor servers and Android UI modules.

---

## 📐 Mathematical Protocol Specification

### 1. Dynamic Overlapping Sharding Matrix (`pargal-bio-sharding`)
Let `S` be the patient's raw DNA sequence string of length `M`, `W` be the target cancer marker of length `L`, and `E` be the maximum biological edit distance (mutation tolerance boundaries). To avoid boundary-dropped errors during matrix slicing:
* **Total Network Shards (N):** `N = ceiling( (M - (L + E)) / (K - (L + E)) )`
* **Shard Boundaries Allocation (Ch_i):** `Ch_i = S[ i * (K - L - E) : i * (K - L - E) + K ]`

### 2. Demand Pricing Matrix & Rewards Split (`pargal-economics`)
Hospitals lock the required processing gas in token escrows governed directly by the core runtime physics:
* **Total_Fee = Base_Gas + (M * Price_Per_BasePair) + (N * Price_Per_Shard)**
* **Incentive Allocation Split:** `70% to Prover Miners` | `20% to VRF-Elected ZK-Verifiers` | `10% to Oncology Research Treasury`
* **Deflationary Flywheel:** A native block ratio of the transaction fee is permanently **burned** out of the circulating supply upon ledger commitment.

---

## 📊 UML Structural Diagrams

### 1. Class Diagram (The Workspace Crates Interfacing)

The class configuration defines the strict boundary maps separating application state wrappers from the localized functional modules inside the Rust workspace.

```mermaid
classDiagram
    class KtorServerNode {
        -PargalBindings ffiBridge
        +handleHospitalIngestion() HTTP_Response
        +streamShardsToP2PNetwork() Flow
    }

    class pargal_ffi_bindings {
        +rust_generate_shards_ffi()
        +rust_compute_fees_ffi()
        +rust_homomorphic_subtraction_ffi()
        +rust_verify_zk_proof_ffi()
        +rust_append_mmr_ledger_ffi()
    }

    class pargal_bio_sharding {
        +compute_overlapping_matrix()
        +apply_salted_oprf()
    }

    class pargal_crypto {
        +bgv_encrypt()
        +homomorphic_rerandomize()
    }

    class pargal_economics {
        +calculate_gas_cost()
        +execute_reward_split()
        +trigger_slashing_engine()
    }

    class pargal_zk_proof {
        +generate_r1cs_proof()
        +verify_bilinear_pairing()
    }

    class pargal_ledger_mmr {
        +append_peak()
        +generate_logarithmic_proof()
        +prune_historical_state()
    }

    KtorServerNode --> pargal_ffi_bindings : Invokes FFI
    pargal_ffi_bindings --> pargal_bio_sharding : Calls
    pargal_ffi_bindings --> pargal_crypto : Calls
    pargal_ffi_bindings --> pargal_economics : Calls
    pargal_ffi_bindings --> pargal_zk_proof : Calls
    pargal_ffi_bindings --> pargal_ledger_mmr : Calls
```

### 2. Sequence Diagram (End-to-End Cryptographic & Economic Flow)

This comprehensive multi-component sequence documents the exact transaction execution flow across the independent Rust crates.

```mermaid
sequenceDiagram
    autonumber
    actor Clinic as Android Clinic Node
    participant Ktor as Ktor Server Node
    participant FFI as pargal-ffi-bindings
    participant Bio as pargal-bio-sharding
    participant Crypto as pargal-crypto
    participant Econ as pargal-economics
    participant ZK as pargal-zk-proof
    participant Ledger as pargal-ledger-mmr

    Clinic->>Ktor: Upload raw FASTQ DNA via Chunked Stream
    Ktor->>FFI: Pass String Reference via JNI Native Bridge
    FFI->>Econ: Call calculate_gas_cost(DNA_Volume, Shard_Count)
    Econ-->>FFI: Return calculated token fee execution boundaries
    Note over FFI: Escrow Lock Activated
    FFI->>Bio: Call compute_overlapping_matrix() & apply_salted_oprf()
    Bio-->>FFI: Return plaintext anonymized chunks
    FFI->>Crypto: Call bgv_encrypt() on plaintext vectors
    Crypto-->>FFI: Return FHE Ciphertext struct pointers
    FFI-->>Ktor: Return final opaque binary array to Kotlin stack
    Ktor->>Ktor: Broadcast via libp2p Ephemeral Onion Gossip Network
    Note over Ktor: GPU Processing Run by Global Miners
    Ktor->>FFI: Forward block proposal metadata + ZK-Proof package (pi)
    FFI->>ZK: Call verify_bilinear_pairing(pi)
    alt Proof is valid
        ZK-->>FFI: Return status (TRUE)
        FFI->>Econ: Call execute_reward_split(70/20/10) & trigger fee burning
        Econ-->>FFI: Financial transaction settlement cleared
        FFI->>Ledger: Call append_peak() & prune_historical_state()
        Ledger-->>FFI: Ledger storage entry committed
        FFI-->>Ktor: Forward final execution status (SUCCESS)
        Ktor-->>Clinic: Emit Secure Encrypted Diagnostic Signal
    else Proof is invalid
        ZK-->>FFI: Return status (FALSE)
        FFI->>Econ: Call trigger_slashing_engine() to burn node collateral
        Econ-->>FFI: Collateral burned successfully
        FFI-->>Ktor: Forward final execution status (FAILED)
    end
```
---

### 3. Android/Kotlin Clinical Client
```mermaid
graph TD
    subgraph Android/Kotlin Clinical Client
        A[FASTQ/BAM Genome Loader] -->|Memory-Mapped I/O Stream| B[Dynamic Partitioning Engine]
        B -->|Chunks| C[Local Cache Layer: RocksDB/Room]
        C -->|Buffered Data| D[Rust OPRF Blinder: pargal-bio-sharding]
        D -->|Anonymized Matrix| E[Rust FHE Encrypter: pargal-crypto]
        E -->|Encrypted Ciphertext| F[Ktor gRPC Outbound Client]
    end

    subgraph Hospital Local Storage
        C <-->|Read/Write Shard Cache| G[(Local Disk Storage)]
    end

    F -->|QUIC / Encrypted Stream| H[Pargal P2P Network Gateways]

```

---

### 4. Server Architecture
```mermaid
graph LR
    subgraph Ktor Server Architecture
        A[QUIC Inbound Channel] -->|Asynchronous Coroutines Session| B[Mempool Buffer]
        B -->|Task Allocation| C[Kotlin Coroutines / Flow Engine]
        
        subgraph Rust Core Workspace Bindings
            C -->|UniFFI Native Call| D[pargal-ffi-bindings]
            D -->|Validation Work| E[pargal-zk-proof: Verification]
            D -->|Financial State| F[pargal-economics: Slashing & Fees]
            D -->|Ledger State| G[pargal-ledger-mmr: Peak Operations]
        end
        
        G <-->|State Pruning Loop| H[(Local Cache State: RocksDB)]
    end

    I[P2P Mesh Network] <-->|Gossipsub v1.1| A
```

---

### 5. GPU Miner Processing Cluster
```mermaid
graph TD
    subgraph GPU Miner Processing Cluster
        A[Inbound Gossipsub Stream] -->|QUIC Packets| B[Ktor Miner Node Client]
        B -->|Stream Cache Window| C[(Memory-Mapped Ring Buffer)]
        C -->|Batch Pipeline Load| D[Rust FFI Controller]
        
        subgraph Hardware GPU Acceleration Layer
            D -->|Load Ciphertext Vectors| E[CUDA / Tensor Cores Intermediary]
            E -->|Parallel Matrix Math| F[pargal-crypto: Homomorphic Subtraction]
            F -->|Zero-Match Evaluation Matrix| G[pargal-zk-proof: R1CS Circom Prover]
        end
        
        G -->|Sub-1KB pi Proof Package| H[Block Template Builder]
    end

    H -->|Broadcast Block Proposal| I[Pargal Consensus Layer]
```
---

### 6. Hospital & Research Centers Domain
```mermaid
graph TD
    subgraph Hospital & Research Centers Domain
        H1[Cancer Research Center A]
        H2[Hospital Oncology Lab B]
    end

    subgraph Pargal Onion Gossip Subnet libp2p
        R1((Onion Relay Node 1))
        R2((Onion Relay Node 2))
        R3((Onion Relay Node 3))
    end

    subgraph Decentralized Global Compute Network
        M1[GPU Miner Node - US Cluster]
        M2[GPU Miner Node - EU Cluster]
        M3[GPU Miner Node - ASIA Cluster]
    end

    subgraph Consensus & Verification Validators
        V1{VRF Selected Validator 1}
        V2{VRF Selected Validator 2}
    end

    H1 & H2 -->|1. Layered Onion Encrypted Shards| R1
    R1 --> R2 --> R3
    R3 -->|2. Ephemeral Gossipsub v1.1 Topics| M1 & M2 & M3
    M1 & M2 & M3 -->|3. Block Proposal + ZK-Proof| V1 & V2
    V1 & V2 -->|4. Logarithmic MMR Append & Reward Split| M1 & M2 & M3
```
---

## 🗺️ Protocol Development Roadmap

* **Phase 1: Multi-Crate Rust Workspace & Ktor Engine Foundation (Months 1–3):** Setup the Rust Workspace Monorepo architecture; deploy `pargal-crypto`, `pargal-bio-sharding`, and `pargal-economics` modules; cross-compile static binaries into FFI endpoints consumed asynchronously by Ktor Coroutine streaming pipelines.
* **Phase 2: Decentralized P2P Infrastructure & Onion Gossip Mesh (Months 4–6):** Deploy libp2p wrappers within Ktor running over QUIC; configure multi-layered metadata isolation relays to eliminate traffic fingerprinting analysis risks.
* **Phase 3: ZK Verification Circuits & MMR Ledger Caching (Months 7–9):** Code vector check constraints using Circom inside `pargal-zk-proof`; connect `pargal-ledger-mmr` outputs to RocksDB instances for efficient state pruning routines.
* **Phase 4: Public Testnet Onboarding & Enterprise Clinics (Months 10+):** Undergo third-party HIPAA/GDPR architecture compliance audits; publish native light-client tooling layers, and boot the incentivized public testnet mesh.
