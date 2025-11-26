# Architecture Specification — DocAssistAI (DocExplainer)

This document details the software architecture, on-device OCR pipeline, heuristic document classification, conversational AI Q&A engine, and local-first data model powering the **DocAssistAI (DocExplainer)** Android application.

---

## 1. Architectural Philosophy

The application is built on three foundational tenets:

1. **Local-First Document Authority:** *"Never lose a document because the internet is unavailable."* Every captured document, scanned receipt, and extracted text block is written immediately to an on-device encrypted SQLite database. Cloud sync is strictly an optional backup layer.
2. **Confidentiality by Design:** Documents contain sensitive personal records—medical lab tests, utility bills with home addresses, tax filings, and legal contracts. All files are encrypted using hardware-backed **AES-256-GCM** inside the application's private sandbox.
3. **Deterministic Parsing with Generative Augmentation:** Core OCR, document categorization, receipt math, and bill due-date detection run completely on-device without network calls. Multimodal generative AI (Google Gemini) provides optional conversational Q&A and plain-language summaries.

---

## 2. Layered System Architecture

```mermaid
flowchart TD
    subgraph Presentation["Presentation Layer (Jetpack Compose + Material 3)"]
        DASH[DashboardScreen\nRecent Scans, Pending Bills & Category Pills]
        SCAN[ScanAndImportScreen\nCameraX Document Capture & PDF Import]
        DETAIL[DocumentDetailScreen\nKey-Value Inspector, Plain Explainer & Q&A Chat]
        RECEIPTS[ReceiptsScreen\nMonthly Expense Analytics & Merchant Tagging]
        SEARCH[SearchScreen\nFull-Text OCR Search Engine]
        VM[VaultViewModel\nStateFlows & Coroutine Scopes]
    end

    subgraph ProcessingEngines["On-Device Processing Engines"]
        OCR[OcrEngine\nGoogle ML Kit On-Device Text Recognition v2]
        CLASS[ClassificationEngine\nHeuristic Doc Classifier: Bills, Receipts, Medical, Legal]
        RECEIPT_ENG[ReceiptEngine\nMerchant, Tax, Date & Line Item Extractor]
        BILL_ENG[BillAnalysisEngine\nDue Date & Past Due Balance Extractor]
        MED_ENG[MedicalSafetyEngine\nMedical Terminology Filter & Non-Diagnostic Guardrails]
        SEARCH_ENG[SearchEngine\nTokenized Local Inverted Index]
    end

    subgraph AIAssistant["AI Document Explainer (Gemini)"]
        GEMINI[GeminiAiService\nStructured Schema Explainer & Interactive Q&A Chat]
        FALLBACK[generateOfflineFallback\nOn-Device Rule-Based Document Analysis]
    end

    subgraph PersistenceSecurity["Persistence & Security Layer"]
        ROOM[(Room Database\nvault_database.db)]
        SEC[SecurityManager\nKeyStore AES-256-GCM File Encryption & PIN Guard]
        DRIVE[SyncManager\nGoogle Drive AppData Scoped Backup]
    end

    SCAN -->|Captured Image / PDF| OCR
    OCR -->|Raw Text Blocks| CLASS
    CLASS -->|Receipt Doc| RECEIPT_ENG
    CLASS -->|Utility Bill| BILL_ENG
    CLASS -->|Medical Lab| MED_ENG
    OCR -->|Text Tokens| SEARCH_ENG
    OCR -->|OCR Context| GEMINI
    GEMINI -.->|If Keyless / Offline| FALLBACK
    VM --> ROOM
    VM --> SEC
    VM --> DRIVE
```

---

## 3. End-to-End Document Ingestion Pipeline

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant ScanUI as ScanAndImportScreen
    participant Ocr as OcrEngine (ML Kit)
    participant ClassEngine as ClassificationEngine
    participant Sec as SecurityManager
    participant AI as GeminiAiService
    participant DB as Room Database

    User->>ScanUI: Snap Photo or Import PDF
    ScanUI->>Sec: Encrypt Raw File & Save to App Sandbox
    ScanUI->>Ocr: Process Bitmap via ML Kit Text Recognition
    Ocr-->>ScanUI: Extracted Text Blocks & Lines
    ScanUI->>ClassEngine: classifyDocument(ocrText)
    ClassEngine-->>ScanUI: DocType (BILL, RECEIPT, MEDICAL, LEGAL, GENERAL)
    ScanUI->>DB: Save Document Record with OCR Text & Category
    alt Gemini API Key Available
        ScanUI->>AI: analyzeDocument(ocrText, docType)
        AI-->>ScanUI: Plain-English Summary, Key Facts & Action Items
    else Offline / No Key Configured
        ScanUI->>AI: generateOfflineFallback(ocrText, docType)
        AI-->>ScanUI: Heuristic Key Dates, Balances & Basic Overview
    end
    ScanUI->>DB: Update Document with Structured Explanation
```

---

## 4. Specialized Processing Engines

### 4.1 Document Classification Engine (`ClassificationEngine`)
Classifies documents based on weighted keyword densities:
* **`BILL`:** Matches `due date`, `billing period`, `account number`, `amount due`, `kwh`, `utility`, `disconnection`.
* **`RECEIPT`:** Matches `subtotal`, `cashier`, `visa/mastercard`, `change due`, `tax invoice`, `merchant`, `vat`.
* **`MEDICAL`:** Matches `patient`, `physician`, `lab report`, `specimen`, `reference range`, `mg/dl`, `rx`, `diagnosis`.
* **`LEGAL`:** Matches `agreement`, `hereby`, `jurisdiction`, `parties`, `tenant`, `landlord`, `liability`, `indemnify`.
* **`GOVERNMENT`:** Matches `republic`, `national id`, `passport`, `department`, `license`, `tax id`, `certificate`.

### 4.2 Receipt & Bill Engines
* **Receipt Engine (`ReceiptEngine`):** Extracts merchant name, transaction date, subtotal, sales tax, payment method, and individual line items into structured financial entries.
* **Bill Engine (`BillAnalysisEngine`):** Identifies billing due dates, overdue notices, and account numbers, calculating remaining days until due.

### 4.3 Medical Safety Guardrails (`MedicalSafetyEngine`)
* Scans OCR text for clinical terms and laboratory flags (e.g. `High`, `Low`, `Positive`, `Abnormal`).
* Strictly enforces non-diagnostic boundaries: displays prominent notices stating that lab values and clinical text should only be interpreted by a licensed physician.

---

## 5. Conversational Document Q&A (`GeminiAiService`)

Users can ask natural-language questions about any scanned document (e.g., *"When is the payment due?"*, *"What was my blood glucose level?"*, *"Does this lease allow pets?"*):
* **Context Injection:** Injects the full OCR text along with the document's classified type and language preference into the prompt.
* **Anti-Hallucination Constraints:** Explicitly instructs the model to only answer based on facts present in the text, stating *"I cannot find that information in this document"* if absent.
* **Deterministic Fallback:** If offline or keyless, `generateOfflineFallback` uses regex pattern matching to extract key dates, phone numbers, and money amounts.

---

## 6. Database Schema (`AppDatabase`)

```mermaid
erDiagram
    documents ||--o{ document_pages : "contains"
    documents ||--o{ document_key_values : "extracts"
    documents ||--o{ document_qa_messages : "chat_history"
    receipts ||--o{ receipt_items : "contains"

    documents {
        string id PK
        string title
        string category
        long createdAt
        long docDate
        string ocrFullText
        string summary
        string encryptedFileUri
        boolean isFavorite
        boolean isArchived
    }

    document_pages {
        string id PK
        string documentId FK
        int pageNumber
        string imageUri
        string pageOcrText
    }

    document_key_values {
        string id PK
        string documentId FK
        string keyLabel
        string valueText
    }

    document_qa_messages {
        string id PK
        string documentId FK
        string sender
        string messageText
        long timestamp
    }

    receipts {
        string id PK
        string documentId FK
        string merchantName
        long purchaseDate
        long totalCents
        long taxCents
        string category
    }

    receipt_items {
        string id PK
        string receiptId FK
        string itemName
        long priceCents
        int quantity
    }
```

---

## 7. Storage, Encryption & Security (`SecurityManager`)

* **AES-256-GCM Vault:** All scanned document PDFs and photo bitmaps are encrypted using **AES-256-GCM** with a hardware-backed key generated in the **Android KeyStore** (`AndroidKeyStore`).
* **Sandboxed Storage:** Stored in `context.filesDir/vault_documents/` with private Unix file permissions (`0600`), inaccessible to other apps.
* **App PIN Lock:** Master PIN hashed with cryptographic salt to guard the vault against local physical access.
* **Google Drive Sync:** Backs up the encrypted database and vault directly to the user's personal Google Drive using `drive.appdata` scope.
