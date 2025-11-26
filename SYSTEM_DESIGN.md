# System Design — DocAssistAI (DocExplainer)

**DocAssistAI (DocExplainer)** is a local-first personal document vault, OCR scanner, utility bill/receipt parser, and educational document reader for Android built with **Kotlin, Jetpack Compose, Google ML Kit Text Recognition, Room SQLite, PBKDF2 + AES-256-GCM encryption, and Google Drive REST v3 cloud backup**.

---

## 1. System Goals & Design Principles

1. **Write-Ahead Local Durability:** `VaultRepository.processAndSaveDocument()` inserts the initial `DocumentEntity` record and internal JPEG snapshot before running OCR, classification, or AI summarization—ensuring captured documents are never lost mid-pipeline.
2. **Offline-First Deterministic Intelligence:** ML Kit OCR (`OcrEngine`), heuristic categorization (`ClassificationEngine`), receipt math (`ReceiptEngine`), utility bill deltas (`BillAnalysisEngine`), full-text search (`SearchEngine`), and lab range flagging (`MedicalSafetyEngine`) all operate 100% on-device.
3. **Strict Non-Diagnostic Safety Boundaries:** `MedicalSafetyEngine` flags lab reference bounds (`normal`, `low`, `high`, `unknown`) deterministically in code and strips diagnostic/prescriptive AI phrases while enforcing clinical disclaimers.
4. **End-to-End Encrypted Cloud Portability:** `VaultRepository` packages the vault (`documents`, `receipts`, `bills`) into a `DABK` AES-256-GCM container synced with `GoogleDriveSyncManager`.

---

## 2. High-Level Component Architecture

```mermaid
flowchart TD
    subgraph UI["Presentation Layer (Jetpack Compose + Material 3)"]
        DASH["DashboardScreen & DocumentsListScreen"]
        SCAN["ScanAndImportScreen"]
        DETAIL["DocumentDetailScreen (Key-Values, AI Explainer, Q&A Chat)"]
        REC["ReceiptsScreen & ReceiptEditScreen & ReceiptAnalyticsScreen"]
        SEARCH["SearchScreen"]
        SET["SettingsScreen & LockScreen"]
        VM["VaultViewModel"]
    end

    subgraph Engines["On-Device Processing & Safety Engines (com.example.engine)"]
        OCR["OcrEngine (ML Kit Text Recognition)"]
        CLS["ClassificationEngine (Bills, Receipts, Medical, Legal, Gov)"]
        REC_E["ReceiptEngine"]
        BILL_E["BillAnalysisEngine"]
        MED_E["MedicalSafetyEngine (Reference Range Parser & Output Filter)"]
        SRCH_E["SearchEngine"]
        GEM["GeminiAiService (Optional BYOK + Offline Fallback)"]
    end

    subgraph Persistence["Persistence, Security & Cloud Sync"]
        REPO["VaultRepository"]
        DB[("AppDatabase (Room SQLite, 5 Entities)")]
        SEC["SecurityManager (Salted PIN Hash + Failed-Attempt Lockout)"]
        SYNC["SyncManager (Preferences & Sync Metadata)"]
        DRV["GoogleDriveSyncManager (OkHttp REST v3)"]
    end

    UI --> VM --> REPO
    SCAN --> OCR --> CLS
    CLS --> REC_E & BILL_E & MED_E
    VM --> SRCH_E & GEM
    REPO --> DB & SEC & SYNC & DRV
```

---

## 3. Document Ingestion & Safety Pipelines

### 3.1 Write-Ahead Ingestion Pipeline (`VaultRepository`)
1. Saves captured bitmap as internal JPEG in `context.filesDir` (`doc_{uuid}.jpg`).
2. Inserts `DocumentEntity` into Room (`SAVED` status).
3. Runs `OcrEngine.recognizeFromBitmap()` on-device.
4. Executes `ClassificationEngine.classifyAndExtract()` to identify document type (`UTILITY_BILL`, `RECEIPT`, `MEDICAL_REPORT`, `LEGAL`, `GOVERNMENT`, `OTHER`) and populate normalized `ReceiptEntity` or `BillEntity` rows.
5. Parses lab values via `MedicalSafetyEngine` in deterministic Kotlin code—never trusting an LLM for numerical range classification.

### 3.2 Database Schema (`AppDatabase.kt`, `Entities.kt`)
Maintains 5 normalized tables: `documents`, `receipts`, `bills`, `lab_results`, and `chat_messages`.

---

## 4. Security, Privacy & Google Drive Sync

### 4.1 Vault Lock & Privacy Controls (`SecurityManager.kt`)
- **Salted PIN Verification:** Generates 16-byte `SecureRandom` salts stored alongside hashed PINs, enforcing timed lockouts (`lockedUntil`, `failedAttempts`).
- **Sensitive Preview Masking:** `hideSensitivePreviews` blurs medical and government document cards on dashboard previews by default.
- **Manifest & FileProvider Hardening:** `android:allowBackup="false"`, and FileProvider XML scope restricts shared exports strictly to intended directories.

### 4.2 Encrypted Cloud Sync Flow (`VaultRepository.kt` + `GoogleDriveSyncManager.kt`)

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as SettingsScreen
    participant Repo as VaultRepository
    participant DRV as GoogleDriveSyncManager
    participant API as Google Drive v3 API

    User->>UI: Opens Drive Sync & enters Passphrase (+ Optional OAuth Token)
    UI->>Repo: pushToGoogleDrive(passphrase, token)
    Repo->>Repo: exportVaultToJson() [documents, receipts, bills]
    Repo->>Repo: PBKDF2WithHmacSHA256 (600k iters, 16B salt) + AES-256-GCM (12B IV)
    Repo->>Repo: Prepend magic "DABK" + salt + IV + ciphertext -> Base64
    Repo->>DRV: uploadToGoogleDrive(base64Payload, token)
    DRV->>DRV: Write local snapshot (filesDir/DocAssist_Encrypted_Backup.pvault)
    alt OAuth Token Provided
        DRV->>API: POST multipart / PATCH media (DocAssist_Encrypted_Backup.pvault)
    end
    DRV-->>UI: Update syncManager.lastBackupTime & notify user
```

---

## 5. Architectural Trade-Offs

- **Structured Metadata vs. Image Blobs in Cloud Sync:** `exportVaultToJson()` backs up extracted OCR text, document metadata, receipts, and utility bill ledgers cleanly in JSON, minimizing Drive bandwidth while keeping raw high-res photos sandboxed locally unless separately exported.
- **Deterministic Guardrails Over Raw LLM Outputs:** `MedicalSafetyEngine` guarantees safe non-diagnostic bounds checking and phrase filtering even if an external Gemini model returns overly clinical phrasing.
