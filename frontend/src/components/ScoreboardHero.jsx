import { motion, AnimatePresence } from 'motion/react';
import { Radio, Wifi, WifiOff, Flame } from 'lucide-react';

function getBallBadgeStyle(ball) {
  if (ball.wicket) {
    return 'bg-crimson text-white border-crimson/80 shadow-[0_0_16px_rgba(255,59,78,0.45)]';
  }
  if (!ball.legal) {
    return 'bg-pitch-elevated text-volt border-volt/40';
  }
  if (ball.runsScored === 6) {
    return 'bg-terracotta text-white border-terracotta/80 shadow-[0_0_16px_rgba(255,107,44,0.4)]';
  }
  if (ball.runsScored === 4) {
    return 'bg-outfield text-[#09120d] border-outfield/80 shadow-[0_0_14px_rgba(56,217,169,0.35)]';
  }
  if (ball.runsScored === 0) {
    return 'bg-pitch-elevated text-zinc-400 border-pitch-border';
  }
  return 'bg-pitch-elevated text-zinc-100 border-pitch-border';
}

function getBallLabel(ball) {
  if (ball.wicket) return 'W';
  if (!ball.legal) return ball.extraType === 'NO_BALL' ? 'NB' : 'WD';
  return String(ball.runsScored);
}

export default function ScoreboardHero({ match, balls, wsStatus }) {
  const recentBalls = balls.slice(-12);
  const lastBall = balls[balls.length - 1];

  return (
    <motion.section
      initial={{ opacity: 0, y: 14 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
      className="relative overflow-hidden rounded-3xl border border-pitch-border bg-pitch-surface/95 p-6 md:p-8 shadow-2xl"
    >
      <div className="pointer-events-none absolute -right-24 -top-24 h-64 w-64 rounded-full bg-volt/10 blur-3xl" />

      <div className="relative flex flex-wrap items-center justify-between gap-4 border-b border-pitch-border/80 pb-5">
        <div className="flex items-center gap-3">
          <span className="inline-flex items-center gap-2 rounded-full border border-volt/30 bg-volt/10 px-3 py-1 font-mono text-xs font-semibold uppercase tracking-wider text-volt">
            <span className="relative flex h-2 w-2">
              <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-volt opacity-75" />
              <span className="relative inline-flex h-2 w-2 rounded-full bg-volt" />
            </span>
            {match?.status || 'LIVE'}
          </span>
          <h1 className="font-display text-lg font-semibold tracking-tight text-zinc-100 md:text-xl">
            {match?.title || 'IND vs AUS - Live T20 Demo'}
          </h1>
        </div>

        <div className="flex items-center gap-2 rounded-full border border-pitch-border bg-pitch-elevated px-3 py-1.5 font-mono text-xs">
          {wsStatus === 'live' ? (
            <>
              <Wifi className="h-3.5 w-3.5 text-outfield" />
              <span className="text-outfield">STREAM LIVE</span>
            </>
          ) : wsStatus === 'reconnecting' ? (
            <>
              <WifiOff className="h-3.5 w-3.5 text-terracotta animate-pulse" />
              <span className="text-terracotta">RECONNECTING</span>
            </>
          ) : (
            <>
              <Radio className="h-3.5 w-3.5 text-zinc-400 animate-pulse" />
              <span className="text-zinc-400">CONNECTING</span>
            </>
          )}
        </div>
      </div>

      <div className="relative mt-6 grid grid-cols-1 items-end gap-6 md:grid-cols-12">
        <div className="md:col-span-7">
          <div className="flex items-center gap-3 text-xs font-mono uppercase tracking-[0.2em] text-zinc-400">
            <span className="text-volt font-bold">{match?.teamA || 'IND'}</span>
            <span>vs</span>
            <span>{match?.teamB || 'AUS'}</span>
            <span className="text-zinc-600">•</span>
            <span>INN {match?.currentInnings || 1}</span>
          </div>

          <div className="mt-2 flex items-baseline gap-4">
            <AnimatePresence mode="popLayout">
              <motion.span
                key={`${match?.totalRuns}-${match?.wickets}`}
                initial={{ opacity: 0.4, y: -6, scale: 0.96 }}
                animate={{ opacity: 1, y: 0, scale: 1 }}
                transition={{ duration: 0.28, ease: 'easeOut' }}
                className="font-display text-6xl font-bold tracking-tight text-white tabular-nums md:text-7xl"
              >
                {match?.totalRuns ?? 0}
                <span className="text-zinc-500">/</span>
                <span className="text-crimson">{match?.wickets ?? 0}</span>
              </motion.span>
            </AnimatePresence>

            <span className="font-mono text-2xl font-medium text-zinc-300 tabular-nums md:text-3xl">
              ({match?.overs ?? '0.0'})
            </span>
          </div>
        </div>

        <div className="grid grid-cols-3 gap-3 md:col-span-5">
          <div className="rounded-2xl border border-pitch-border bg-pitch-elevated/80 p-3.5">
            <p className="font-mono text-[10px] uppercase tracking-wider text-zinc-400">Run Rate</p>
            <p className="mt-1 font-display text-2xl font-bold text-volt tabular-nums">
              {match?.runRate?.toFixed ? match.runRate.toFixed(2) : '0.00'}
            </p>
          </div>
          <div className="rounded-2xl border border-pitch-border bg-pitch-elevated/80 p-3.5">
            <p className="font-mono text-[10px] uppercase tracking-wider text-zinc-400">Seq</p>
            <p className="mt-1 font-display text-2xl font-bold text-zinc-100 tabular-nums">
              #{lastBall?.seq ?? match?.lastSeq ?? 0}
            </p>
          </div>
          <div className="rounded-2xl border border-pitch-border bg-pitch-elevated/80 p-3.5">
            <p className="font-mono text-[10px] uppercase tracking-wider text-zinc-400">Balls</p>
            <p className="mt-1 font-display text-2xl font-bold text-outfield tabular-nums">
              {match?.legalBalls ?? 0}
            </p>
          </div>
        </div>
      </div>

      <div className="relative mt-7 border-t border-pitch-border/80 pt-5">
        <div className="mb-3 flex items-center justify-between">
          <span className="inline-flex items-center gap-1.5 font-mono text-[11px] uppercase tracking-wider text-zinc-400">
            <Flame className="h-3.5 w-3.5 text-terracotta" />
            Recent Deliveries
          </span>
          {lastBall && (
            <span className="font-mono text-xs text-zinc-400">
              {lastBall.batter} <span className="text-zinc-600">vs</span> {lastBall.bowler}
            </span>
          )}
        </div>

        <div className="flex items-center gap-2 overflow-x-auto pb-1">
          <AnimatePresence initial={false}>
            {recentBalls.map((ball) => (
              <motion.div
                key={ball.seq}
                layout
                initial={{ opacity: 0, scale: 0.6, x: 12 }}
                animate={{ opacity: 1, scale: 1, x: 0 }}
                transition={{ type: 'spring', stiffness: 420, damping: 24 }}
                title={`Over ${ball.overNumber}.${ball.ballInOver} • ${ball.batter}`}
                className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border font-mono text-sm font-bold ${getBallBadgeStyle(ball)}`}
              >
                {getBallLabel(ball)}
              </motion.div>
            ))}
          </AnimatePresence>
        </div>
      </div>
    </motion.section>
  );
}