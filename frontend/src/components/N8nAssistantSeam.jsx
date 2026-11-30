/**
 * Future n8n Chatbot UI seam.
 * Keeps a visually consistent entry point in the sidebar and opens a clear,
 * honest "Coming soon" panel without fabricating AI answers.
 */
import React from 'react';
import { Sparkles, ArrowUpRight, Bot, ShieldCheck, Send } from 'lucide-react';
import { Modal } from './UI';
import { N8N_ASSISTANT_CONFIG } from '../lib/assistant';

export function AssistantSidebarCard({ onOpen }) {
  return (
    <button
      type="button"
      className="sidebar-spark sidebar-spark-btn"
      onClick={onOpen}
      aria-label="Open AI assistant information"
    >
      <span className="spark-top"><Sparkles size={16} /> COMING NEXT</span>
      <strong>Meet your AI assistant</strong>
      <p>Smart cinema insights powered by n8n.</p>
      <div className="spark-caption">
        {N8N_ASSISTANT_CONFIG.statusLabel} <ArrowUpRight size={14} />
      </div>
    </button>
  );
}

export function AssistantSeamModal({ onClose }) {
  return (
    <Modal
      title="Cinema AI Assistant"
      subtitle="Planned assistant integration"
      onClose={onClose}
    >
      <div className="assistant-seam-body">
        <div className="assistant-seam-banner">
          <div className="assistant-seam-icon"><Bot size={22} /></div>
          <div>
            <strong>{N8N_ASSISTANT_CONFIG.statusLabel}</strong>
            <p>
              The AI assistant is planned for an upcoming update and is not active yet.
              Once enabled, it will answer questions using read-only cinema insights.
            </p>
          </div>
        </div>

        <div className="assistant-seam-architecture">
          <div className="assistant-seam-row">
            <ShieldCheck size={17} />
            <div>
              <strong>Read-only &amp; manager protected</strong>
              <p>
                Assistant queries will run exclusively through authenticated manager access
                and will never alter showtimes, seats, or payment records automatically.
              </p>
            </div>
          </div>
        </div>

        <div className="assistant-seam-prompts">
          <span className="eyebrow">PLANNED CAPABILITIES</span>
          <ul>
            {N8N_ASSISTANT_CONFIG.examplePrompts.map((prompt) => (
              <li key={prompt}>{prompt}</li>
            ))}
          </ul>
        </div>

        <div className="assistant-seam-input-preview" aria-disabled="true">
          <input
            type="text"
            disabled
            value=""
            placeholder="AI assistant coming soon…"
            aria-label="Assistant question input (coming soon)"
          />
          <button type="button" className="button button-primary" disabled>
            <Send size={15} /> Send
          </button>
        </div>

        <div className="modal-actions">
          <button type="button" className="outline-button" onClick={onClose}>
            Close
          </button>
        </div>
      </div>
    </Modal>
  );
}
