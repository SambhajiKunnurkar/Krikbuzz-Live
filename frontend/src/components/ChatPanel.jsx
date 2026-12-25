import { useState, useRef, useEffect } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { Send, MessageSquare, AlertTriangle } from 'lucide-react';
import { apiRequest } from '../lib/api';

export default function ChatPanel({ matchId, chat, user, onRequireAuth }) {
  const [text, setText] = useState('');
  const [alert, setAlert] = useState('');
  const [sending, setSending] = useState(false);
  const bottomRef = useRef(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [chat.length]);

  const handleSend = async (e) => {
    e.preventDefault();
    if (!user) {
      onRequireAuth();
      return;
    }
    const trimmed = text.trim();
    if (!trimmed) return;

    setSending(true);
    setAlert('');
    try {
      await apiRequest(`/api/matches/${matchId}/chat`, {
        method: 'POST',
        body: JSON.stringify({ text: trimmed }),
      });
      setText('');
    } catch (err) {
      if (err.status === 429) {
        setAlert('Rate limit reached (max 5 msgs / 10s). Slow down!');
      } else if (err.status === 422) {
        setAlert('Message blocked by AI moderation.');
      } else {
        setAlert(err.message);
      }
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="flex h-[500px] flex-col rounded-2xl border border-pitch-border bg-pitch-surface/95">
      <div className="flex items-center justify-between border-b border-pitch-border px-4 py-3">
        <div className="flex items-center gap-2">
          <MessageSquare className="h-4 w-4 text-outfield" />
          <h3 className="font-display text-sm font-bold text-white">Live Fan Chat</h3>
        </div>
        <span className="font-mono text-[10px] text-zinc-500">AI MODERATED</span>
      </div>

      <div className="flex-1 space-y-2.5 overflow-y-auto p-4">
        <AnimatePresence initial={false}>
          {chat.map((msg) => (
            <motion.div
              key={msg.id}
              initial={{ opacity: 0, y: 8 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.2 }}
              className="rounded-xl border border-pitch-border/70 bg-pitch-elevated/80 px-3 py-2"
            >
              <div className="flex items-center justify-between gap-2">
                <span className="font-mono text-[11px] font-semibold text-volt">{msg.userName}</span>
                <span className="font-mono text-[9px] text-zinc-500">
                  {msg.createdAt ? new Date(msg.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : ''}
                </span>
              </div>
              <p className="mt-1 text-sm text-zinc-200">{msg.text}</p>
            </motion.div>
          ))}
        </AnimatePresence>
        {chat.length === 0 && (
          <p className="py-12 text-center text-xs text-zinc-500">No messages yet. Start the chant!</p>
        )}
        <div ref={bottomRef} />
      </div>

      <form onSubmit={handleSend} className="border-t border-pitch-border p-3">
        {alert && (
          <div className="mb-2 flex items-center gap-2 rounded-lg border border-terracotta/40 bg-terracotta/10 px-2.5 py-1.5 text-[11px] text-terracotta">
            <AlertTriangle className="h-3.5 w-3.5 shrink-0" />
            <span>{alert}</span>
          </div>
        )}
        <div className="flex items-center gap-2">
          <input
            type="text"
            value={text}
            onChange={(e) => setText(e.target.value)}
            placeholder={user ? 'Drop your reaction...' : 'Sign in to chat...'}
            maxLength={500}
            className="flex-1 rounded-xl border border-pitch-border bg-pitch-elevated px-3.5 py-2.5 text-sm text-white placeholder-zinc-500 outline-none transition focus:border-volt"
          />
          <button
            type="submit"
            disabled={sending}
            className="flex h-10 w-10 items-center justify-center rounded-xl bg-volt text-[#09120d] transition hover:brightness-110 active:scale-95 disabled:opacity-60"
          >
            <Send className="h-4 w-4" />
          </button>
        </div>
      </form>
    </div>
  );
}