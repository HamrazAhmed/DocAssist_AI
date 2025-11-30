# DocAssistAI (DocExplainer)

> **A private, offline-first personal document vault, intelligent scanner, and conversational AI assistant for Android.**  
> Scan multi-page documents, extract text with on-device OCR, track bills and receipts, and ask questions to your paperwork in plain English—completely confidential with hardware-backed AES-256-GCM encryption.

[![Platform](https://img.shields.io/badge/Platform-Android_7.0+_(API_24+)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Language](https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![UI](https://img.shields.io/badge/UI-Jetpack_Compose_Material_3-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![OCR](https://img.shields.io/badge/OCR-Google_ML_Kit_v2-4285F4?logo=google&logoColor=white)](https://developers.google.com/ml-kit/vision/text-recognition)
[![Encryption](https://img.shields.io/badge/Security-KeyStore_AES--256--GCM-00C853?logo=shield&logoColor=white)](https://developer.android.com/training/articles/keystore)
[![Database](https://img.shields.io/badge/Database-Room_SQLite_(Local)-003B57?logo=sqlite&logoColor=white)](https://developer.android.com/training/data-storage/room)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

---

## Why DocAssistAI?

Life paperwork—utility bills, medical lab tests, leases, insurance policies, tax notices, and receipts—is intentionally filled with dense legal jargon, small print, and buried deadlines.

Most commercial document scanner apps upload your private, intimate documents to remote cloud servers to process and monetize your personal data.

**DocAssistAI** was created on a strict privacy-first foundation:
* **"Never lose a document because the internet is unavailable":** Every file and OCR record is written to your phone first.
* **Hardware-Backed Confidentiality:** Your sensitive records (health tests, invoices, tax forms) are sealed inside a hardware-encrypted AES-256-GCM local vault.
* **On-Device OCR & Categorization:** Google ML Kit extracts text and categorizes paperwork directly on your phone's processor.
* **Conversational AI Q&A:** Chat directly with your documents to extract answers without reading 20 pages of fine print.

---

## Features at a Glance

### Intelligent Document Scanner & PDF Importer
* Camera capture with edge alignment and perspective deskewing.
* Multi-page scanning support (batch scan contracts, reports, or multi-page bills).
* Instant import for existing PDF files and photo gallery images.

### 100% On-Device OCR Engine
* Powered by **Google ML Kit Text Recognition v2**.
* Runs completely offline on your device CPU/NPU with zero network latency.
* High-accuracy extraction across documents containing text, tables, numbers, and barcodes.

### Automatic Document Categorization
Heuristic classification engine sorts incoming scans into distinct domain categories:
* **Utility Bills:** Electricity, gas, water, internet, and telecommunications.
* **Receipts & Invoices:** Retail, grocery, restaurant, and fuel expenses.
* **Medical & Lab Reports:** Diagnostic blood tests, discharge summaries, and prescriptions (with non-diagnostic safety guardrails).
* **Legal & Contracts:** Residential leases, employment agreements, and terms of service.
* **Government & Tax:** Official identification, tax returns, and government notices.

### Plain-English AI Explainer & Conversational Q&A
* **Instant Summary:** Generates a 2-sentence summary of what the document actually is.
* **Key Facts Table:** Pulls out dates, account numbers, totals, and reference IDs.
* **Action Items Checklist:** Flags critical deadlines (e.g., *"Pay $142.50 before Nov 30"*, *"Return signed copy within 14 days"*).
* **Interactive Document Chat:** Ask any question directly to the document (*"What is the late fee policy?"*, *"What was my fasting glucose level?"*, *"Does this contract auto-renew?"*) and receive accurate answers based strictly on the text.
* **Offline Fallback:** If offline or keyless, the app uses an on-device heuristic parser to pull out dates, balances, and basic overviews.

### Smart Receipt & Bill Tracking
* **Receipt Engine:** Automatically extracts merchant name, date, subtotal, sales tax, and line items.
* **Bill Manager:** Flags upcoming due dates and past-due balances with alert badges.

### Instant Full-Text Search
* Search for any keyword across your entire document vault.
* High-speed tokenized local search index locates specific numbers, names, or addresses in milliseconds.

### Ironclad Security & Privacy
* **AES-256-GCM Encryption:** Stored document PDFs and photo bitmaps are encrypted using hardware-backed keys in the **Android KeyStore**.
* **Sandboxed Storage:** Documents are stored in `context.filesDir/vault_documents/` with private Unix permissions (`0600`), inaccessible to other apps.
* **PIN Lock Protection:** Master PIN guard prevents unauthorized physical access.
* **Google Drive Sync:** Backs up your encrypted vault directly to your personal Google Drive account (`drive.appdata`).

---

## Directly Runnable Out of the Box?

> **YES! The app is 100% directly runnable out of the box.**

* **Document Scanning & OCR:** Operates 100% locally on-device via Google ML Kit.
* **Document Categorization & Search:** Runs entirely offline using on-device engines.
* **Receipt & Bill Tracking:** Parses dates, merchants, and totals with zero external dependencies.
* **AI Explanations:** Automatically runs an on-device fallback analysis if no Gemini key is provided.

---

## What Do You Need to Supply? (BYOK)

| Component | Status | Notes |
|---|---|---|
| **Camera Scanner & ML Kit OCR** | **Included (Zero Setup)** | Runs on-device via Google ML Kit. |
| **Document Vault & Encrypted DB** | **Included (Zero Setup)** | Stored in on-device SQLite database. |
| **Receipt & Bill Parsers** | **Included (Zero Setup)** | Built-in offline regex engines. |
| **Full-Text Search Index** | **Included (Zero Setup)** | Fast local tokenized search. |
| **Google Gemini API Key** | **Optional** | For live conversational Q&A and deeper summaries. Grab a free key from [Google AI Studio](https://aistudio.google.com/). |
| **Google Drive Cloud Backup** | **Optional** | Direct REST v3 Google Drive cloud backup for AES-256 encrypted vault snapshots. |

---

## Quickstart: Running the App Locally

### Prerequisites
* [Android Studio](https://developer.android.com/studio) (Koala, Ladybug, or newer).
* Android SDK (API 24 or newer).
* Physical Android phone with a camera (or an emulator with camera simulation).

### Step 1: Clone the Repository
```bash
git clone https://github.com/HamrazAhmed/DocAssist_AI.git
cd DocAssist_AI
```

### Step 2: Configure Environment Variables (Optional)
If you want to enable Google Gemini conversational document Q&A:
1. Create a `.env` file in the project root:
   ```bash
   cp .env.example .env
   ```
2. Open `.env` and set your key:
   ```env
   GEMINI_API_KEY=AIzaSyYourActualKeyHere
   ```
*(If left blank, document scanning, ML Kit OCR, and local document summaries still work 100%!)*

### Step 3: Open in Android Studio & Run
1. Open Android Studio, click **Open**, and select this folder.
2. Wait for Gradle sync to complete.
3. Select your device and press **Run** (`Shift + F10`).

### Step 4 (Alternative): Build APK from Terminal
```bash
# On Linux / macOS:
./gradlew assembleDebug

# On Windows (PowerShell):
.\gradlew.bat assembleDebug
```
The compiled debug APK will be generated at:  
`app/build/outputs/apk/debug/app-debug.apk`

---

## Architecture & Codebase

The project is structured according to **Clean Architecture**:

```
app/src/main/java/com/example/
├── MainActivity.kt               # Single Activity host with Edge-to-Edge display
├── ai/
│   └── GeminiAiService.kt        # Gemini API integration & conversational Q&A
├── data/
│   ├── local/                    # Room Database, DAOs, and Entity schemas
│   ├── model/                    # DocModels (DocType, KeyValuePair, AiExplanation)
│   └── repository/               # VaultRepository (single source of truth)
├── engine/
│   ├── OcrEngine.kt              # Google ML Kit on-device text recognition v2
│   ├── ClassificationEngine.kt   # Keyword-density document classifier
│   ├── ReceiptEngine.kt          # Merchant, tax, and line-item regex parser
│   ├── BillAnalysisEngine.kt     # Due-date and overdue balance detector
│   ├── MedicalSafetyEngine.kt    # Medical terminology guardrails
│   ├── SearchEngine.kt           # Tokenized local full-text search index
│   ├── SecurityManager.kt        # KeyStore AES-256-GCM file encryption & PIN lock
│   └── SyncManager.kt            # Google Drive AppData scoped sync
├── ui/
│   ├── navigation/               # NavHost graph and bottom navigation bar
│   ├── components/               # Document cards, lock screen, action pills
│   ├── screens/                  # DashboardScreen, ScanAndImportScreen,
│   │                             # DocumentDetailScreen, ReceiptsScreen, SearchScreen, SettingsScreen
│   └── theme/                    # Material 3 colors and typography
└── viewmodel/
    └── VaultViewModel.kt         # StateFlow & coroutine coordination
```

 For full system design, ingestion pipelines, and security architecture, see **[SYSTEM_DESIGN.md](SYSTEM_DESIGN.md)**, **[ARCHITECTURE.md](ARCHITECTURE.md)**, and **[USER_MANUAL.md](USER_MANUAL.md)**.

---

## Medical & Legal Disclaimer

DocAssistAI is an informational document organizer and educational reader. **It does not provide legal advice, medical diagnosis, or financial counsel.** For legal agreements or medical laboratory reports, please consult an attorney or licensed physician.

---

## Contributing

Contributions, bug reports, and suggestions are welcome!
1. Fork the Project.
2. Create your Feature Branch (`git checkout -b feature/NewFeature`).
3. Commit your Changes (`git commit -m 'Add NewFeature'`).
4. Push to the Branch (`git push origin feature/NewFeature`).
5. Open a Pull Request.

---

## License

Distributed under the **MIT License**. See `LICENSE` for more information.
