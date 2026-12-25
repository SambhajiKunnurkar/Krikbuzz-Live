import { useState } from 'react';
import { motion } from 'motion/react';
import { Sparkles, Send } from 'lucide-react';
import { apiRequest } from '../lib/api';

const QUICK_PROMPTS = [
  'What is the current score and run rate?',
  'Who has scored the most runs so far?',
  'How many fours and sixes have been hit?',
];

export default function MatchQaPanel({ matchId }) {
  const [question, setQuestion] = useState('');
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(false);

  const ask = async (q) => {
    const trimmed = q.trim();
    if (!trimmed) return;
    setLoading(true);
    setQuestion('');
    try {
      const res = await apiRequest(`/api/matches/${matchId}/qa`, {
        method: 'POST',
        body: JSON.stringify({ question: trimmed }),
      });
      setHistory((prev) => [{ question: res.question, answer: res.answer }, ...prev]);
    } catch (err) {
      setHistory((prev) => [{ question: trimmed, answer: err.message }, ...prev]);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex h-[500px] flex-col rounded-2xl border border-pitch-border bg-pitch-surface/95">
      <div className="flex items-center justify-between border-b border-pitch-border px-4 py-3">
        <div className="flex items-center gap-2">
          <Sparkles className="h-4 w-4 text-volt" />
          <h3 className="font-display text-sm font-bold text-white">AI Match Analyst</h3>
        </div>
        <span className="font-mono text-[10px] text-zinc-500">SQL-GROUNDED</span>
      </div>

      <div className="border-b border-pitch-border/70 p-3">
        <div className="flex flex-wrap gap-1.5">
          {QUICK_PROMPTS.map((p) => (
            <button
              key={p}
              type="button"
              onClick={() => ask(p)}
              disabled={loading}
              className="rounded-lg border border-pitch-border bg-pitch-elevated px-2.5 py-1 text-[11px] text-zinc-300 transition hover:border-volt/40 hover:text-volt"
            >
              {p}
            </button>
          ))}
        </div>
      </div>

      <div className="flex-1 space-y-3 overflow-y-auto p-4">
        {loading && (
          <div className="rounded-xl border border-volt/25 bg-volt/5 p-3 font-mono text-xs text-volt animate-pulse">
            Querying Neon PostgreSQL stats...
          </div>
        )}
        {history.map((item, i) => (
          <motion.div
            key={i}
            initial={{ opacity: 0, y: 6 }}
            animate={{ opacity: 1, y: 0 }}
            className="rounded-xl border border-pitch-border bg-pitch-elevated/80 p-3.5"
          >
            <p className="font-mono text-[11px] font-semibold text-volt">Q: {item.question}</p>
            <p className="mt-1.5 whitespace-pre-line text-sm leading-relaxed text-zinc-200">
              {item.answer}
            </p>
          </motion.div>
        ))}
        {history.length === 0 && !loading && (
          <p className="py-10 text-center text-xs text-zinc-500">
            Ask anything about the live match — every number is pulled from PostgreSQL.
          </p>
        )}
      </div>

      <form
        onSubmit={(e) => { e.preventDefault(); ask(question); }}
        className="border-t border-pitch-border p-3"
      >
        <div className="flex items-center gap-2">
          <input
            type="text"
            value={question}
            onChange={(e) => setQuestion(e.target.value)}
            placeholder="Ask about score, batters, wickets..."
            className="flex-1 rounded-xl border border-pitch-border bg-pitch-elevated px-3.5 py-2.5 text-sm text-white placeholder-zinc-500 outline-none transition focus:border-volt"
          />
          <button
            type="submit"
            disabled={loading}
            className="flex h-10 w-10 items-center justify-center rounded-xl bg-volt text-[#09120d] transition hover:brightness-110 active:scale-95 disabled:opacity-60"
          >
            <Send className="h-4 w-4" />
          </button>
        </div>
      </form>
    </div>
  );
}