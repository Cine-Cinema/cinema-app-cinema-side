/**
 * Isolated integration configuration seam for the planned n8n AI Assistant.
 *
 * Security & architecture boundaries:
 *   - React must NEVER call n8n webhooks with database credentials or bypass Spring Security.
 *   - When implemented later, React will call a read-only authenticated Spring Boot endpoint
 *     (e.g. POST /api/assistant/query), and Spring Boot will invoke the n8n workflow.
 *   - Until that backend endpoint exists, connected stays false and no fake replies are generated.
 */
export const N8N_ASSISTANT_CONFIG = Object.freeze({
  connected: false,
  statusLabel: 'Not connected yet',
  plannedEndpoint: '/api/assistant/query (planned, read-only)',
  examplePrompts: [
    'Which upcoming showtimes have more than 50% seats available?',
    'How many CONFIRMED vs PAID reservations are there today?',
    'Are there any showtimes deactivated for this weekend?',
  ],
});
