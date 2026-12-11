import React, { useEffect, useRef, useState } from 'react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';

import {
  Bot,
  Sparkles,
  ArrowUpRight,
  Send,
  ShieldCheck
} from 'lucide-react';

import { Modal } from './UI';

import {
  MANAGER_ACTIONS
} from '../lib/assistant';


// ================================================
// SIDEBAR CHATBOT BUTTON
// ================================================

export function AssistantSidebarCard({ onOpen }) {

  return (
    <button
      type="button"
      className="sidebar-spark sidebar-spark-btn"
      onClick={onOpen}
      aria-label="Open Cinema AI Assistant"
    >

      <span className="spark-top">
        <Sparkles size={16} />
        AI ASSISTANT
      </span>

      <strong>
        Cine Cinema AI
      </strong>

      <p>
        Ask about movies, showtimes,
        reservations and cinema management.
      </p>

      <div className="spark-caption">
        Open Assistant
        <ArrowUpRight size={14} />
      </div>

    </button>
  );
}


// ================================================
// CHATBOT MODAL
// ================================================

export function AssistantSeamModal({
  onClose,
  onSendChat,
  onNavigate,

  // Chat state from Layout.
  messages = [],
  setMessages,

  // Reset conversation.
  onNewChat
}) {

  // 2. Text entered by the manager.
  const [message, setMessage] = useState('');

  // 3. Loading state.
  const [loading, setLoading] = useState(false);

  // 4. API error message.
  const [error, setError] = useState('');

  // 5. Chat scrolling.
  const chatListRef = useRef(null);

  // Focus input when modal opens.
  const inputRef = useRef(null);

  useEffect(() => {
    inputRef.current?.focus();
  }, []);

  // Scroll to the newest message.
  useEffect(() => {

    if (chatListRef.current) {

      chatListRef.current.scrollTop =
        chatListRef.current.scrollHeight;

    }

  }, [messages, loading]);


  // ================================================
  // SEND MESSAGE
  // ================================================

  async function handleSend(event) {

    event.preventDefault();

    const cleanMessage = message.trim();

    // ===========================================
// BUILD CONVERSATION HISTORY
// ===========================================

// 1. Remove the initial greeting from the history.
// 2. Keep only manager and AI messages.
// 3. Take the last 8 messages.
// 4. Convert them into the format expected by the backend DTO.

const history = messages
  .filter((item) =>
    !item.isGreeting &&
    (item.role === 'manager' ||
     item.role === 'assistant')
  )
  .slice(-8)
  .map((item) => ({
    role: item.role === 'manager'
      ? 'user'
      : 'assistant',

    content: item.text.slice(0, 1000),
  }));

    // Reject invalid messages.
    if (
      loading ||
      cleanMessage.length === 0 ||
      cleanMessage.length > 300
    ) {
      return;
    }

    setError('');

    // Display the manager's message immediately.
    setMessages(previous => [
      ...previous,
      {
        role: 'manager',
        text: cleanMessage,
        actionId: null,
      }
    ]);

    // Clear the input.
    setMessage('');

    // Disable sending until the request finishes.
    setLoading(true);

    try {

      // Spring Boot API request.
      const result = await onSendChat(
        cleanMessage,
        history
      );

      // Validate backend response.
      if (
        !result ||
        typeof result.reply !== 'string' ||
        !result.reply.trim()
      ) {
        throw new Error(
          'Invalid chatbot response received.'
        );
      }

      // Display AI reply.
      setMessages(previous => [
        ...previous,
        {
          role: 'assistant',
          text: result.reply,
          intent: result.intent ?? 'general',
          actionId: result.actionId ?? null,
        }
      ]);

    } catch (err) {

  // Rate limit reached.
  if (err?.status === 429) {

    setError(
      'You have sent too many messages. ' +
      'Please try again shortly.'
    );

  }

  // n8n or AI service unavailable.
  else if (err?.status === 503) {

    setError(
      'The AI assistant is temporarily unavailable. ' +
      'Please try again later.'
    );

  }

  // Invalid AI response.
  else if (err?.status === 502) {

    setError(
      'The AI assistant returned an invalid response.'
    );

  }

  // Other API errors.
  else {

    setError(
      err?.message ||
      'Unable to contact the AI assistant.'
    );

  }

} finally {

      setLoading(false);

    }
  }


  // ================================================
  // NAVIGATE TO AN APPROVED PAGE
  // ================================================

  function handleNavigation(actionId) {

    // Only use known action IDs.
    if (
      !Object.prototype.hasOwnProperty.call(
        MANAGER_ACTIONS,
        actionId
      )
    ) {
      return;
    }

    const action = MANAGER_ACTIONS[actionId];

    // Navigation is triggered only by a manager click.
    onNavigate(action.path);
  }


  // ================================================
  // RENDER CHATBOT
  // ================================================

  return (

    <Modal
      title="Cine Cinema AI Assistant"
      subtitle="Read-only Manager Assistant"
      onClose={onClose}
    >

      <div className="assistant-chat">

        {/* Conversation controls */}
<div className="assistant-chat-toolbar">

  <span>
    Conversation History
  </span>

  <button
    type="button"
    className="outline-button"
    onClick={onNewChat}
    disabled={loading}
  >
    New Chat
  </button>

</div>

        {/* Security information */}
        <div className="assistant-chat-security">

          <ShieldCheck size={16} />

          <span>
            Secure manager access.
            AI cannot directly modify cinema records.
          </span>

        </div>


        {/* Messages */}
        <div
          className="assistant-chat-messages"
          ref={chatListRef}
          role="log"
          aria-label="AI chatbot conversation"
          aria-live="polite"
        >

          {messages.map((item, index) => {

            const isManager =
              item.role === 'manager';

            const action =
              item.actionId &&
              Object.prototype.hasOwnProperty.call(
                MANAGER_ACTIONS,
                item.actionId
              )
                ? MANAGER_ACTIONS[item.actionId]
                : null;

            return (

              <div
                key={index}
                className={
                  'assistant-message ' +
                  (isManager ? 'manager' : 'bot')
                }
              >

                <div className="assistant-message-label">

                  {isManager ? (
                    'You'
                  ) : (
                    <>
                      <Bot size={14} />
                      Cine Cinema AI
                    </>
                  )}

                </div>

                <div className="assistant-message-text">
                  {isManager ? (
                    item.text
                  ) : (
                    <div className="assistant-markdown">
                      <ReactMarkdown
                        remarkPlugins={[remarkGfm]}
                        skipHtml
                        disallowedElements={['img']}
                      >
                        {item.text}
                      </ReactMarkdown>
                    </div>
                  )}
                </div>

                {/* Safe navigation button */}
                {action && (

                  <button
                    type="button"
                    className="assistant-action"
                    onClick={() =>
                      handleNavigation(item.actionId)
                    }
                  >

                    {action.label}

                    <ArrowUpRight size={15} />

                  </button>

                )}

              </div>
            );

          })}


          {/* AI loading indicator */}
          {loading && (

            <div className="assistant-message bot">

              <div className="assistant-message-label">
                <Bot size={14} />
                Cine Cinema AI
              </div>

              <div className="assistant-message-text">
                Thinking…
              </div>

            </div>

          )}

        </div>


        {/* Error message */}
        {error && (

          <div
            className="assistant-chat-error"
            role="alert"
          >

            {error}

          </div>

        )}


        {/* Message input */}
        <form
          className="assistant-chat-form"
          onSubmit={handleSend}
        >

          <input
            ref={inputRef}
            type="text"
            value={message}
            maxLength={300}
            placeholder="Ask your cinema assistant…"
            aria-label="Your message"
            disabled={loading}

            onChange={(event) =>
              setMessage(event.target.value)
            }
          />

          <button
            type="submit"
            className="button button-primary"
            disabled={
              loading ||
              message.trim().length === 0
            }
          >

            <Send size={16} />

            Send

          </button>

        </form>

      </div>

    </Modal>
  );
}