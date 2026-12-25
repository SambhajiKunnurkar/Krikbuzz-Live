import { useState } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { X, ShieldCheck, UserPlus, LogIn } from 'lucide-react';
import { apiRequest } from '../lib/api';

export default function AuthModal({ isOpen, onClose, onAuthSuccess }) {
  const [mode, setMode] = useState('login');
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);

    try {
      const endpoint = mode === 'login' ? '/api/auth/login' : '/api/auth/signup';
      const body = mode === 'login' ? { email, password } : { name, email, password };
      const data = await apiRequest(endpoint, {
        method: 'POST',
        body: JSON.stringify(body),
      });

      localStorage.setItem('krikbuzz_token', data.token);
      localStorage.setItem('krikbuzz_user', JSON.stringify(data.user || { email, role: data.role, name: data.name || name }));
      onAuthSuccess(data.user || { email, role: data.role, name: data.name || name });
      onClose();
    } catch (err) {
      setError(err.message || 'Authentication failed');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AnimatePresence>
      {isOpen && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-sm"
          onClick={onClose}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.94, y: 12 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.95, y: 8 }}
            transition={{ type: 'spring', stiffness: 360, damping: 28 }}
            onClick={(e) => e.stopPropagation()}
            className="relative w-full max-w-md rounded-3xl border border-pitch-border bg-pitch-surface p-6 shadow-2xl"
          >
            <button
              onClick={onClose}
              className="absolute right-4 top-4 rounded-xl border border-pitch-border bg-pitch-elevated p-2 text-zinc-400 transition hover:border-volt/40 hover:text-white"
            >
              <X className="h-4 w-4" />
            </button>

            <div className="mb-6">
              <div className="inline-flex items-center gap-2 rounded-full border border-volt/30 bg-volt/10 px-3 py-1 font-mono text-[11px] font-semibold uppercase tracking-wider text-volt">
                <ShieldCheck className="h-3.5 w-3.5" />
                Match Access
              </div>
              <h2 className="mt-3 font-display text-2xl font-bold text-white">
                {mode === 'login' ? 'Welcome back' : 'Join the stadium'}
              </h2>
              <p className="mt-1 text-sm text-zinc-400">
                Sign in to predict overs, climb the leaderboard, and chat live.
              </p>
            </div>

            <div className="mb-5 grid grid-cols-2 rounded-2xl border border-pitch-border bg-pitch-bg p-1">
              {['login', 'signup'].map((tab) => (
                <button
                  key={tab}
                  type="button"
                  onClick={() => { setMode(tab); setError(''); }}
                  className={`relative rounded-xl py-2 font-mono text-xs font-semibold uppercase tracking-wider transition ${
                    mode === tab ? 'text-[#09120d]' : 'text-zinc-400 hover:text-white'
                  }`}
                >
                  {mode === tab && (
                    <motion.span
                      layoutId="authTabPill"
                      className="absolute inset-0 rounded-xl bg-volt"
                      transition={{ type: 'spring', stiffness: 450, damping: 32 }}
                    />
                  )}
                  <span className="relative z-10 inline-flex items-center gap-1.5">
                    {tab === 'login' ? <LogIn className="h-3.5 w-3.5" /> : <UserPlus className="h-3.5 w-3.5" />}
                    {tab === 'login' ? 'Sign In' : 'Sign Up'}
                  </span>
                </button>
              ))}
            </div>

            <form onSubmit={handleSubmit} className="space-y-4">
              {mode === 'signup' && (
                <div>
                  <label className="mb-1.5 block font-mono text-[11px] uppercase tracking-wider text-zinc-400">
                    Name
                  </label>
                  <input
                    type="text"
                    required
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="Virat Fan"
                    className="w-full rounded-xl border border-pitch-border bg-pitch-elevated px-3.5 py-2.5 text-sm text-white placeholder-zinc-500 outline-none transition focus:border-volt"
                  />
                </div>
              )}

              <div>
                <label className="mb-1.5 block font-mono text-[11px] uppercase tracking-wider text-zinc-400">
                  Email
                </label>
                <input
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="fan@krikbuzz.live"
                  className="w-full rounded-xl border border-pitch-border bg-pitch-elevated px-3.5 py-2.5 text-sm text-white placeholder-zinc-500 outline-none transition focus:border-volt"
                />
              </div>

              <div>
                <label className="mb-1.5 block font-mono text-[11px] uppercase tracking-wider text-zinc-400">
                  Password
                </label>
                <input
                  type="password"
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="••••••••"
                  className="w-full rounded-xl border border-pitch-border bg-pitch-elevated px-3.5 py-2.5 text-sm text-white placeholder-zinc-500 outline-none transition focus:border-volt"
                />
              </div>

              {error && (
                <div className="rounded-xl border border-crimson/40 bg-crimson/10 px-3.5 py-2.5 text-xs text-crimson">
                  {error}
                </div>
              )}

              <button
                type="submit"
                disabled={submitting}
                className="w-full rounded-xl bg-volt py-3 font-display text-sm font-bold text-[#09120d] transition hover:brightness-110 active:scale-[0.98] disabled:opacity-60"
              >
                {submitting ? 'Please wait...' : mode === 'login' ? 'Enter Match Centre' : 'Create Fan Account'}
              </button>
            </form>

            <p className="mt-4 text-center text-xs text-zinc-500">
              Want to test Fan features? Switch to Sign Up anytime.
            </p>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}