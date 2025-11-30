# User Manual — DocAssistAI

Welcome to **DocAssistAI**! This guide walks clinicians, medical residents, and healthcare staff through using DocAssistAI on Android to triage patients, transcribe encounters into standard SOAP notes, and review clinical references — securely and privately.

> **Clinical Disclaimer:** DocAssistAI is an administrative and documentation support tool. It does not provide medical diagnoses or prescribe treatment plans. All notes, dosages, and recommendations must be reviewed and approved by a licensed healthcare professional prior to clinical use.

---

## 1. Quick Start & Setup

1. **Launch DocAssistAI:** Open the app on your mobile device.
2. **Configure Clinical Profile:** Go to **Settings** and set your clinician name, specialty, and clinic title for note headers.
3. **Configure API Key (BYOK):**
   - Under **Settings > AI Engine**, input your Google Gemini API key to enable clinical NLP note generation.
4. **Offline Database:** All patient triage records, visit histories, and drafted notes are stored in your device's local encrypted Room SQLite database.

---

## 2. Typical Clinical Encounter Flow

```text
Create New Patient Visit (or select existing patient)
  ↓
Record Chief Complaint & Vital Signs (BP, Heart Rate, SpO2, Temp)
  ↓
Type or dictate Clinical Observations & History
  ↓
Tap "Generate SOAP Note"
  ↓
Review, edit, and export completed note as PDF or Plain Text
```

---

## 3. Features & Step-by-Step Usage

### 1. Patient Triage & Vitals Entry
1. Tap the **`+ New Encounter`** button on the home screen.
2. Enter patient identifier (e.g., Patient ID or initials to preserve anonymity).
3. Input vital signs:
   - **Blood Pressure (mmHg):** e.g., `120/80`
   - **Heart Rate (bpm):** e.g., `72`
   - **Respiratory Rate (breaths/min):** e.g., `16`
   - **Temperature (°C or °F):** e.g., `37.0`
   - **Oxygen Saturation (SpO2 %):** e.g., `98%`
4. Enter the **Chief Complaint** (e.g., *"Persistent cough and fever for 4 days"*).

### 2. AI SOAP Note Generation
1. In the notes section, enter your brief consultation shorthand or bullet points.
2. Tap **Generate SOAP Note**:
   - **S (Subjective):** Patient history of present illness (HPI), symptoms, allergies.
   - **O (Objective):** Physical exam findings and tabulated vital signs.
   - **A (Assessment):** Differential diagnostic considerations.
   - **P (Plan):** Diagnostic workup suggestions, symptomatic management, patient counseling, and follow-up timeline.
3. Make any necessary clinical revisions directly in the editable text editor.

### 3. Medical Quick Reference & Drug Info
- Open the **Reference** tab.
- Look up standard clinical equations (e.g., GFR, BMI, Mean Arterial Pressure).
- Search medication dosages, contraindications, and common drug interaction warnings.

### 4. Patient Privacy & HIPAA/GDPR Compliance Tips
- Use unique local Patient IDs rather than full national identity numbers.
- Enable **Biometric Fingerprint Lock** in Settings so unauthorized individuals cannot view patient lists if your device is unattended.
- The app does not transmit patient records to any third-party marketing servers.

---

## 4. Exporting & Sharing Notes

- Tap **Export Note** on any completed encounter.
- Choose **Export as PDF** or **Copy Formatted Text** to easily paste into your hospital's electronic health record (EHR) system.

---

## 5. Data Privacy & Google Drive Cloud Backup

- **Local Storage:** All scanned documents, extracted receipts, and bills remain stored in your secure local database.
- **Google Drive Cloud Sync:** Open **Settings > Cloud Backup** and tap **Drive Sync** to push or restore an AES-256-GCM encrypted snapshot (`DocAssist_Encrypted_Backup.pvault`) directly linked to your Google Drive account.
