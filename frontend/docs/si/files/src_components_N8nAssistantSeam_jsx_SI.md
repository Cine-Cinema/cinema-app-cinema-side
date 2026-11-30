# `frontend/src/components/N8nAssistantSeam.jsx` — Future n8n AI Seam Component

## 1. ගොනුව හා විසඳන ගැටලුව
- **Path:** `frontend/src/components/N8nAssistantSeam.jsx`
- **විසඳන ගැටලුව:** Sidebar හි ඇති n8n assistant entry point එක interactive කර, අනාගත read-only architecture එක පැහැදිලි කරන **"Not connected yet"** modal එකක් පෙන්වයි — ව්‍යාජ AI replies නොදී!

## 2. Imports / Exports & Linked Files
- Exports: `AssistantSidebarCard`, `AssistantSeamModal`
- Imports: `Modal` (`./UI`), `N8N_ASSISTANT_CONFIG` (`../lib/assistant`)
- Used by: `src/components/Layout.jsx`, tested in `src/lib/render.test.js`.

## 3. Components & Props
- `AssistantSidebarCard({ onOpen })`: Sidebar පහළ කොටසේ button card එක.
- `AssistantSeamModal({ onClose })`: Status banner (`Not connected yet`), සරල manager-friendly summary (`Coming soon`), planned example prompts, සහ disabled prompt input කොටුව.

## 6. Sample Render
Displays `"Not connected yet"` and `"Smart assistant features for seat availability, screenings, and bookings will be enabled in a future update."` (Technical DB/JWT/URL විස්තර සාමාන්‍ය manager UI එකෙන් ඉවත් කර ඇත).

## 7. Run & Debug
- Sidebar / mobile drawer -> `"Meet your AI assistant"` click කර modal open/close පරීක්ෂා කරන්න.

## 8. Exercises & Viva Q&A
- **Exercises:** (1) `N8nAssistantSeam.jsx` හි `disabled` input element එක බලන්න.
- **Q1:** AI responses fabricate නොකරන්නේ ඇයි? **A:** සත්‍ය API නැතිව බොරු cinema data පෙන්වීම පරිශීලකයා නොමග යවන නිසාය.
- **Q2:** අනාගතයේ n8n integrate කරද්දී වෙනස් කරන ප්‍රධාන files මොනවාද? **A:** `src/lib/assistant.js`, `N8nAssistantSeam.jsx`, සහ අලුත් read-only Spring Boot endpoint එක.
- **Q3:** `aria-disabled="true"` යොදා ඇත්තේ ඇයි? **A:** Screen readers වලට preview input එක ක්‍රියාත්මක නොවන බව දැන්වීමට.
