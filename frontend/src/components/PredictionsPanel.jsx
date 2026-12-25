import { useState } from 'react';
import { motion } from 'motion/react';
import { Target, Trophy, CheckCircle2, AlertCircle } from 'lucide-react';
import { apiRequest } from '../lib/api';

const BUCKETS = [
  { id: '0-5', label: '0–5 Runs', desc: 'Tight over' },
  { id: '6-10', label: '6–10 Runs', desc: 'Steady pace' },
  { id: '11+', label: '11+ Runs', desc: 'Big over' },
];

export default function PredictionsPanel({ match, leaderboard, user, onRequireAuth }) {
  const currentOver = Math.floor((match?.legalBalls ?? 0) / 6);
  const nextOver = currentOver + 1;

  const [selectedBucket, setSelectedBucket] = useState('6-10');
  const [status, setStatus] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const handlePredict = async () => {
    if (!user) {
      onRequireAuth();
      return;
    }

    setSubmitting(true);
    setStatus(null);
    try {
      await apiRequest(`/api/matches/${match?.id || 'demo'}/predictions`, {
        method: 'POST',
        body: JSON.stringify({
          innings: match?.currentInnings || 1,
          over: nextOver,
          bucket: selectedBucket,
        }),
      });
      setStatus({ type: 'ok', text: `Locked "${selectedBucket}" for Over ${nextOver}.` });
    } catch (err) {
      setStatus({ type: 'err', text: err.message });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-4">
      <div className="rounded-2xl border border-pitch-border bg-pitch-surface/95 p-5">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Target className="h-4 w-4 text-volt" />
            <h3 className="font-display text-base font-bold text-white">Predict Over {nextOver}</h3>
          </div>
          <span className="rounded-md border border-pitch-border bg-pitch-elevated px-2 py-0.5 font-mono text-[10px] text-zinc-400">
            +10 EXACT • +3 ADJ
          </span>
        </div>

        <p className="mt-1.5 text-xs text-zinc-400">
          Over {currentOver} is live & locked. Pick the runs bucket for Over {nextOver} before it begins.
        </p>

        <div className="mt-4 grid grid-cols-3 gap-2.5">
          {BUCKETS.map((b) => {
            const active = selectedBucket === b.id;
            return (
              <motion.button
                key={b.id}
                whileTap={{ scale: 0.96 }}
                onClick={() => setSelectedBucket(b.id)}
                className={`rounded-xl border p-3 text-left transition ${
                  active
                    ? 'border-volt bg-volt/12 text-white'
                    : 'border-pitch-border bg-pitch-elevated text-zinc-300 hover:border-zinc-600'
                }`}
              >
                <div className="font-display text-sm font-bold">{b.label}</div>
                <div className="mt-0.5 font-mono text-[10px] text-zinc-400">{b.desc}</div>
              </motion.button>
            );
          })}
        </div>

        {status && (
          <div
            className={`mt-3 flex items-center gap-2 rounded-xl border px-3 py-2 text-xs ${
              status.type === 'ok'
                ? 'border-outfield/40 bg-outfield/10 text-outfield'
                : 'border-crimson/40 bg-crimson/10 text-crimson'
            }`}
          >
            {status.type === 'ok' ? <CheckCircle2 className="h-3.5 w-3.5 shrink-0" /> : <AlertCircle className="h-3.5 w-3.5 shrink-0" />}
            <span>{status.text}</span>
          </div>
        )}

        <button
          onClick={handlePredict}
          disabled={submitting}
          className="mt-4 w-full rounded-xl bg-volt py-2.5 font-display text-sm font-bold text-[#09120d] transition hover:brightness-110 active:scale-[0.98] disabled:opacity-60"
        >
          {submitting ? 'Locking...' : user ? `Lock Prediction for Over ${nextOver}` : 'Sign in to Predict'}
        </button>
      </div>

      <div className="rounded-2xl border border-pitch-border bg-pitch-surface/95 p-5">
        <div className="mb-3 flex items-center gap-2">
          <Trophy className="h-4 w-4 text-terracotta" />
          <h3 className="font-display text-base font-bold text-white">Live Leaderboard</h3>
        </div>

        {leaderboard.length === 0 ? (
          <p className="rounded-xl border border-dashed border-pitch-border p-4 text-center text-xs text-zinc-400">
            No scored predictions yet. Be the first on the board!
          </p>
        ) : (
          <div className="space-y-2">
            {leaderboard.map((entry, idx) => (
              <div
                key={entry.userId}
                className="flex items-center justify-between rounded-xl border border-pitch-border bg-pitch-elevated/80 px-3.5 py-2.5"
              >
                <div className="flex items-center gap-3">
                  <span
                    className={`flex h-6 w-6 items-center justify-center rounded-md font-mono text-xs font-bold ${
                      idx === 0
                        ? 'bg-volt text-[#09120d]'
                        : idx === 1
                        ? 'bg-outfield/20 text-outfield'
                        : 'bg-pitch-surface text-zinc-400'
                    }`}
                  >
                    {idx + 1}
                  </span>
                  <span className="text-sm font-medium text-zinc-100">{entry.name}</span>
                </div>
                <span className="font-mono text-sm font-bold text-volt tabular-nums">
                  {entry.points} pts
                </span>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}