import { useState } from 'react';
import { motion } from 'motion/react';
import { Zap, LogOut, User, PlayCircle, Activity, MessageSquare, Sparkles, Target } from 'lucide-react';
import { useMatchStream } from './hooks/useMatchStream';
import { apiRequest } from './lib/api';
import ScoreboardHero from './components/ScoreboardHero';
import BatterStatsBar from './components/BatterStatsBar';
import BallFeed from './components/BallFeed';
import PredictionsPanel from './components/PredictionsPanel';
import ChatPanel from './components/ChatPanel';
import MatchQaPanel from './components/MatchQaPanel';
import AuthModal from './components/AuthModal';

const SIDE_TABS = [
  { id: 'predict', label: 'Predict', icon: Target },
  { id: 'chat', label: 'Chat', icon: MessageSquare },
  { id: 'qa', label: 'AI Q&A', icon: Sparkles },
];

export default function App() {
  const matchId = 'demo';
  const { match, balls, chat, leaderboard, wsStatus, loading } = useMatchStream(matchId);

  const [user, setUser] = useState(() => {
    try {
      const saved = localStorage.getItem('krikbuzz_user');
      return saved ? JSON.parse(saved) : null;
    } catch {
      return null;
    }
  });

  const [authOpen, setAuthOpen] = useState(false);
  const [sideTab, setSideTab] = useState('predict');
  const [simulating, setSimulating] = useState(false);

  const handleLogout = () => {
    localStorage.removeItem('krikbuzz_token');
    localStorage.removeItem('krikbuzz_user');
    setUser(null);
  };

  const handleSimulateBall = async () => {
    setSimulating(true);
    try {
      await apiRequest(`/api/matches/${matchId}/simulate`, { method: 'POST' });
    } catch {
    } finally {
      setSimulating(false);
    }
  };

  return (
    <div className="min-h-screen">
      <header className="sticky top-0 z-40 border-b border-pitch-border/80 bg-pitch-bg/85 backdrop-blur-xl">
        <div className="mx-auto flex max-w-7xl items-center justify-between px-4 py-3.5 md:px-6">
          <div className="flex items-center gap-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-volt text-[#09120d] shadow-[0_0_20px_rgba(212,246,57,0.3)]">
              <Zap className="h-5 w-5 fill-current" />
            </div>
            <div>
              <span className="font-display text-lg font-bold tracking-tight text-white">
                KRIKBUZZ<span className="text-volt">.LIVE</span>
              </span>
            </div>
          </div>

          <div className="flex items-center gap-2.5">
            {user?.role === 'ADMIN' && (
              <button
                onClick={handleSimulateBall}
                disabled={simulating}
                className="inline-flex items-center gap-1.5 rounded-xl border border-terracotta/50 bg-terracotta/15 px-3 py-2 font-mono text-xs font-semibold text-terracotta transition hover:bg-terracotta/25 disabled:opacity-60"
              >
                <PlayCircle className="h-3.5 w-3.5" />
                {simulating ? 'Bowling...' : 'Bowl Next'}
              </button>
            )}

            {user ? (
              <div className="flex items-center gap-2">
                <div className="hidden items-center gap-2 rounded-xl border border-pitch-border bg-pitch-surface px-3 py-1.5 sm:flex">
                  <User className="h-3.5 w-3.5 text-volt" />
                  <span className="text-xs font-medium text-zinc-200">{user.name || user.email}</span>
                  <span className="rounded bg-pitch-elevated px-1.5 py-0.5 font-mono text-[9px] font-bold text-volt">
                    {user.role || 'FAN'}
                  </span>
                </div>
                <button
                  onClick={handleLogout}
                  className="rounded-xl border border-pitch-border bg-pitch-surface p-2 text-zinc-400 transition hover:border-crimson/40 hover:text-crimson"
                  title="Sign out"
                >
                  <LogOut className="h-4 w-4" />
                </button>
              </div>
            ) : (
              <button
                onClick={() => setAuthOpen(true)}
                className="rounded-xl bg-volt px-4 py-2 font-display text-xs font-bold text-[#09120d] transition hover:brightness-110 active:scale-95"
              >
                Sign In
              </button>
            )}
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-7xl px-4 py-6 md:px-6 md:py-8">
        {loading && !match ? (
          <div className="flex h-64 flex-col items-center justify-center rounded-3xl border border-pitch-border bg-pitch-surface/60">
            <Activity className="h-8 w-8 text-volt animate-pulse" />
            <p className="mt-3 font-mono text-xs text-zinc-400">
              Connecting to live match feed... It may take one or two minutes for the first time. Please wait....
            </p>
          </div>
        ) : (
          <div className="space-y-6">
            <ScoreboardHero match={match} balls={balls} wsStatus={wsStatus} />
            <BatterStatsBar balls={balls} />

            <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
              <div className="lg:col-span-7">
                <div className="mb-3 flex items-center justify-between">
                  <h2 className="font-display text-lg font-bold text-white">Ball-by-Ball Commentary</h2>
                  <span className="font-mono text-[11px] text-zinc-500">LIVE FEED • AUTO-SYNC</span>
                </div>
                <BallFeed balls={balls} />
              </div>

              <div className="lg:col-span-5">
                <div className="sticky top-20 space-y-4">
                  <div className="grid grid-cols-3 rounded-2xl border border-pitch-border bg-pitch-surface p-1">
                    {SIDE_TABS.map((tab) => {
                      const Icon = tab.icon;
                      const active = sideTab === tab.id;
                      return (
                        <button
                          key={tab.id}
                          onClick={() => setSideTab(tab.id)}
                          className={`relative flex items-center justify-center gap-1.5 rounded-xl py-2.5 font-mono text-xs font-semibold transition ${
                            active ? 'text-[#09120d]' : 'text-zinc-400 hover:text-white'
                          }`}
                        >
                          {active && (
                            <motion.span
                              layoutId="sideTabActive"
                              className="absolute inset-0 rounded-xl bg-volt"
                              transition={{ type: 'spring', stiffness: 450, damping: 32 }}
                            />
                          )}
                          <Icon className="relative z-10 h-3.5 w-3.5" />
                          <span className="relative z-10">{tab.label}</span>
                        </button>
                      );
                    })}
                  </div>

                  {sideTab === 'predict' && (
                    <PredictionsPanel
                      match={match}
                      leaderboard={leaderboard}
                      user={user}
                      onRequireAuth={() => setAuthOpen(true)}
                    />
                  )}
                  {sideTab === 'chat' && (
                    <ChatPanel
                      matchId={matchId}
                      chat={chat}
                      user={user}
                      onRequireAuth={() => setAuthOpen(true)}
                    />
                  )}
                  {sideTab === 'qa' && <MatchQaPanel matchId={matchId} />}
                </div>
              </div>
            </div>
          </div>
        )}
      </main>

      <AuthModal
        isOpen={authOpen}
        onClose={() => setAuthOpen(false)}
        onAuthSuccess={(u) => setUser(u)}
      />
    </div>
  );
}