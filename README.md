# Pargal Network Core Engine

**Pargal** (derived from the Middle Persian term meaning *"meticulous screening, establishing a closed perimeter, and systematic organization"*) is an enterprise-grade, privacy-preserving Layer-1 confidential computing protocol and **Proof of Useful Work (PoUW)** engine. Driven by a native PoUW consensus model and a **Two-Phase Deployment Strategy** (Phase 1: Managed Enterprise B2B SaaS; Phase 2: Decentralized GPU Compute Network), Pargal safely crowdsources global GPU hardware power to execute deterministic, fuzzy pattern screening over **Fully Homomorphic Encryption (FHE)**—across **oncology genomics, pharmacogenomics, enterprise SOC cyber logs, FinTech AML/steganography, cross-bank KYC fraud, and AI IP watermarks**—without violating international data privacy frameworks (**HIPAA / GDPR / Data Sovereignty**).

![Static Badge](https://shields.io)
![Static Badge](https://shields.io)
![Static Badge](https://shields.io)
![Static Badge](https://shields.io)
![Static Badge](https://shields.io)

![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2Fgithub-Android%20(API%2035)-green?logo=android&logoColor=green&label=Platform)
![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2Fgithub-Kotlin-orang?logo=Kotlin&logoColor=orange&label=Mobile%20Language&labelColor=blue&color=orange)
![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2Fgithub-Rust-orang?logo=Rust&logoColor=orange&label=JNI%20Language&labelColor=gray&color=orange)
![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2Fgithub-Standalone%20Ktor%20HTTP-orang?logo=Ktor&logoColor=blue&label=Back-end&labelColor=black&color=purple)
![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2Fgithub-MVI%20%2B%20Clean%20Arc-orange?logo=Architecture&logoColor=gray&label=Architecture&labelColor=orange&color=blue)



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
        C --> D[pargal-sharding]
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

### 1. Dynamic Minimal-Overlap Sharding Matrix (`pargal-sharding`)
Let \(S\) be the organization's pre-processed edge stream of length \(M\) (e.g., extracted VCF variants, SOC audit logs, or DCT coefficients), \(W\) be the target signature marker of maximum length \(L\) (21–30 bp K-mer probes or threat patterns), and \(E\) be the edit distance tolerance. To resolve the *Shard Boundary Paradox* without a 50% bandwidth duplication penalty, Pargal enforces a minimal edge overlap of \(L - 1 + E\):

* **Total Network Shards (\(N\)):** `N = ceiling( (M - (L + E - 1)) / (K - (L + E - 1)) )`
* **Shard Boundaries Allocation (\(Ch_i\)):** `Ch_i = S[ i * (K - L - E + 1) : i * (K - L - E + 1) + K ]`
* **Per-Request Isolated Worker Pools:** Every enterprise session is allocated an isolated subset of GPU miners under a single session public key over polynomial ring \(R_q = \mathbb{Z}_q[X]/(X^{4096} + 1)\), eliminating cross-tenant data mixing and Multi-Key FHE incompatibility.
* **Hybrid Transciphering (AES-256 → FHE):** Large payloads (>10.5 MB) are encrypted with lightweight AES-256 (zero bandwidth inflation), while only the AES key is wrapped in FHE. Compute nodes unwrap AES *inside the closed BGV/BFV ring*.

### 2. Demand Pricing Matrix & Rewards Split (`pargal-economics`)
Enterprise clients settle compute jobs via fiat billing (Phase 1 B2B SaaS) or native **ELX** gas escrows (Phase 2 PoUW Network) governed directly by the core runtime physics:

* **Total Gas Units:** `Total_Gas = Base_Gas (50) + (D_SIMD * 2) + (N_Bootstraps * 10) + G_Verify`
  * *Hardware TEE Attestation (`NVIDIA H100 CC`):* `G_Verify = +25 Gas` (100% native execution speed)
  * *Probabilistic ZK-FHE Proving:* `G_Verify = +450 Gas` (succinct sampled circuit proofs)
* **Total Fee:** `Total_Fee (ELX) = Total_Gas * Base_Gas_Price`
* **Incentive Allocation Split:** `70%` to Winner Prover Miners | `20%` to Verified Domain Oracles & Protocol Treasury | `10%` Deflationary Burn
* **Deflationary Flywheel & Atomic Slashing:** A native block ratio (`10%`) of every transaction fee is permanently burned out of circulating supply. Rogue miners submitting forged traces suffer instantaneous **100% collateral confiscation (Slashing)** and permanent ban.

---

## 🌐 Advanced Infrastructure Layers (Oracle, Governance & Indexing)

To scale Pargal into a production-ready global Layer-1 network, three advanced decentralized layers are integrated natively into the core runtime:

### 1. Universal Multi-Domain Oracle Network (`pargal-universal-oracle`)
* **Function:** Smart contracts cannot natively pull external threat or biomedical registries. Pargal implements a decentralized Oracle consensus layer monitoring verified databases across **6 enterprise domains**:
  1. *Oncology Genomics* (`ClinVar`, `COSMIC`: `BRCA1 185delAG`, `TP53 R175H`, `BRAF V600E`)
  2. *Pharmacogenomics* (`CPIC`: `DPYD*2A`, `UGT1A1*28` drug toxicity markers)
  3. *Enterprise SOC Cyber Logs* (`MITRE ATT&CK`, `OWASP` zero-day RCE/SQLi signatures)
  4. *FinTech AML & Image Steganography* (`FATF` sanctioned routing & image DCT C2 payloads)
  5. *Cross-Bank KYC & Insurance Fraud* (Privacy-preserving consortium set intersection)
  6. *AI Model Watermark & Source-Code IP Audit* (Proprietary LLM weight watermarks & AST signatures)
* **Execution:** Target templates are encrypted under each client's isolated session public key, preventing spoofing while keeping client datasets completely blind.


### 2. Decentralized Network Governance Layer (Pargal DAO)
* **Function:** Network constants—such as biological difficulty adjustments, the 70/20/10 incentive split ratios, and block pruning epochs—must dynamically adapt as hardware scales.
* **Execution:** Governed by the native ELX token utility, token holders submit Pargal Improvement Proposals (PIPs). VRF-elected validator pools evaluate and automatically coordinate state transitions without a central authority.

### 3. Genomic Indexing Subgraph Layer (`pargal-indexer`)
* **Function:** Blockchain ledgers are optimized for append-only writing, making multi-attribute historical querying highly inefficient.
* **Execution:** Pargal deploys a native, decentralized indexing subgraph layer. It parses verified MMR block peaks in real-time, structures the decrypted oncology diagnostic signatures, and exposes high-performance GraphQL APIs for clinical analytics.

---

## 📊 Detailed UML & Architectural Systems Diagrams

### 1. Class Diagram (The Workspace Crates Interfacing)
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
```mermaid
sequenceDiagram
    autonumber
    actor Clinic as Android Clinic Node
    participant Ktor as Ktor Server Node
    participant FFI as pargal-ffi-bindings
    participant Bio as pargal-sharding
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

### 3. Android/Kotlin Clinical Client Component Layout
```mermaid
graph TD
    subgraph Android/Kotlin Clinical Client
        A[FASTQ/BAM Genome Loader] -->|Memory-Mapped I/O Stream| B[Dynamic Partitioning Engine]
        B -->|Chunks| C[Local Cache Layer: RocksDB/Room]
        C -->|Buffered Data| D[Rust OPRF Blinder: pargal-sharding]
        D -->|Anonymized Matrix| E[Rust FHE Encrypter: pargal-crypto]
E -->|Encrypted Ciphertext| F[Ktor gRPC Outbound Client]
end
subgraph Hospital Local Storage
C <-->|Read/Write Shard Cache| G[(Local Disk Storage)]
end
F -->|QUIC / Encrypted Stream| H[Pargal P2P Network Gateways]
```

### 4. Ktor Node Server Architecture Pipeline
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

### 5. GPU Miner Hardware & Processing Architecture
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

### 6. Global Pargal Network Topology (Onion Gossip)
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

### 7. Biomedical Oracle Network Architecture
```mermaid
graph TD
subgraph Global Genomic Authorities
    A[NCBI Database]
    B[ClinVar Registry]
    C[COSMIC Cancer Database]
end

subgraph Pargal Decentralized Oracle Pool
    A & B & C -->|1. Pull Latest Oncogenic Markers| D[Oracle Node 1]
    A & B & C -->|1. Pull Latest Oncogenic Markers| E[Oracle Node 2]
    A & B & C -->|1. Pull Latest Oncogenic Markers| F[Oracle Node 3]
    
    D & E & F -->|2. Compute Target DNA Hash| G[Cryptographic Aggregator]
    G -->|3. BLS Threshold Signature Consensus| H[Verified Mutation Template]
end

H -->|4. Injection via Native FFI Engine| I[Pargal L1 Smart Contract State]
```

### 8. Genomic Indexing Subgraph Pipeline
```mermaid
graph LR
subgraph Pargal Blockchain State
    A[Append-Only MMR Ledger Peaks]
end

subgraph pargal-indexer Subgraph Engine
    A -->|1. Real-Time Block Event Stream| B[Block Ingestion Listener]
    B -->|2. Extract Diagnostic Signatures| C[Decryption Parser Module]
    C -->|3. Relational Mapping| D[Entity Schema Builder]
    D -->|4. High-Speed Commit| E[(State Cache Store: RocksDB)]
end

subgraph Client Application Layer
    F[Hospital Dashboard / Android App] -->|5. Fast Search Query|G[GraphQL API Endpoint]
    G ---|6. 01 Cache Hit| E
end
```

### 9. Decentralized Governance Layer (Pargal DAO)
```mermaid
graph TD
subgraph Pargal Governance Dashboard
    A[Core Developer / Clinic Proposer] -->|1. Submit PIP: Pargal Improvement Proposal| B[Governance Smart Contract]
end

subgraph Pargal DAO Voting & Staking Engine
    C[ELX Token Holders] -->|2. Lock ELX Collateral| D[Voting Escrow Contract]
    D -->|3. Cast Verifiable Weighted Votes| B
    B -->|4. Evaluation Window Closes| E{Proposal Passed?}
end

E -->|Yes: Trigger State Transition| F[On-Chain Multi-Sig Activation]
E -->|No: Unlock Collateral| G[Archive Proposal]
F -->|5. Automated Runtime Parameter Update| H[pargal-economics: Adjust Difficulty & Rewards]
```

🗺️ Protocol Development Roadmap

* **Phase 1: Multi-Crate Rust Workspace & Managed B2B SaaS Foundation (Months 1–3):** Setup the Rust Workspace Monorepo architecture; deploy `pargal-crypto`, `pargal-sharding`, and `pargal-economics` modules; launch managed **FHE-as-a-Service** GPU clusters with fiat billing for early enterprise pilots.
* **Phase 2: Decentralized P2P Infrastructure & Onion Gossip Mesh (Months 4–6):** Deploy `libp2p` wrappers within Ktor running over QUIC; configure multi-layered metadata isolation relays and per-request isolated worker pools to eliminate traffic fingerprinting analysis risks.
* **Phase 3: Dual Verifiable Compute (TEE + Probabilistic ZK-FHE) & MMR Caching (Months 7–9):** Integrate **NVIDIA H100 Confidential Computing** attestation alongside sampled ZK-SNARK circuits inside `pargal-verifier`; connect `pargal-ledger-mmr` outputs to RocksDB; instantiate baseline protocol engines for the universal multi-domain oracle and data indexer.
* **Phase 4: Public Testnet Onboarding, DAO & Global Enterprises (Months 10+):** Undergo third-party HIPAA/GDPR/SOC2 architecture compliance audits; publish native light-client tooling layers, activate the Pargal DAO decentralized voting gates, and boot the incentivized public mainnet mesh.


---
<p align="center" dir="auto">
  Core Engine designed & architected with engineering rigor by 
  <br>
  <b><a href="https://github.com">Kian M Shahini (Zamboloq)</a></b>
  <br>
  <i>Sovereign Software Engineer & Systems Architect</i>
</p>

![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2F-Aesigned%20%26%20Architected-blue?style=plastic&logo=Pi&logoColor=white&logoSize=amd&label=PIRRA&labelColor=black&color=purple)
![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2F-Kian%20M%20Shahini-blue?style=plastic&logoColor=white&logoSize=amd&label=Senior%20Software%20Engineer&labelColor=black&color=blue)
![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2F-Kian%20M%20Shahini-blue?style=plastic&logoColor=white&logoSize=amd&label=Sovereign%20Systems%20Architect&labelColor=red&color=blue)

![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2F--blue?style=plastic&logo=Android&logoColor=green&logoSize=amd&label=Android&labelColor=gray&color=green)
![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2F--blue?style=plastic&logo=Rust&logoColor=orange&logoSize=amd&label=Rust&labelColor=gray&color=orange)
![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2F--blue?style=plastic&logo=Ktor&logoColor=purple&logoSize=amd&label=Ktor&labelColor=blue&color=orange)
![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2F--blue?style=plastic&logo=Kotlin&logoColor=orange&logoSize=amd&label=Kotlin&labelColor=blue&color=orange)
![Static Badge](https://img.shields.io/badge/https%3A%2F%2Fimg.shields.io%2Fbadge%2F-MVI-blue?style=plastic&logoColor=orange&logoSize=amd&label=Clean%20Architecture&labelColor=blue&color=orange)


<blockquote dir="auto">
"A seasoned Software Engineering alumnus with over 15 years of deep production-level expertise in the Android ecosystem. Currently pioneering a holistic evolution into a multi-dimensional, elite Full-Stack Expert—mastering high-throughput backend services, declarative frontend/mobile web systems, native desktop runtime lifecycles, high-performance low-level bare-metal compilations, and large-scale complex distributed computer science architectures."
</blockquote>
