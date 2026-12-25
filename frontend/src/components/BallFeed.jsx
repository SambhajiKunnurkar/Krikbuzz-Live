import { motion, AnimatePresence } from 'motion/react';
import { Sparkles } from 'lucide-react';

function getOutcomeBadge(ball) {
  if (ball.wicket) {
    return {
      text: 'WICKET',
      cls: 'bg-crimson/15 text-crimson border-crimson/40',
    };
  }
  if (!ball.legal) {
    return {
      text: ball.extraType === 'NO_BALL' ? 'NO BALL' : 'WIDE',
      cls: 'bg-volt/15 text-volt border-volt/40',
    };
  }
  if (ball.runsScored === 6) {
    return {
      text: 'SIX',
      cls: 'bg-terracotta/15 text-terracotta border-terracotta/40',
    };
  }
  if (ball.runsScored === 4) {
    return {
      text: 'FOUR',
      cls: 'bg-outfield/15 text-outfield border-outfield/40',
    };
  }
  return {
    text: ball.runsScored === 0 ? 'DOT' : `${ball.runsScored} RUN${ball.runsScored > 1 ? 'S' : ''}`,
    cls: 'bg-pitch-elevated text-zinc-300 border-pitch-border',
  };
}

export default function BallFeed({ balls }) {
  const ordered = [...balls].reverse().slice(0, 30);

  return (
    <div className="space-y-3">
      <AnimatePresence initial={false}>
        {ordered.map((ball) => {
          const badge = getOutcomeBadge(ball);
          return (
            <motion.article
              key={ball.seq}
              layout
              initial={{ opacity: 0, y: -14, scale: 0.98 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={{ opacity: 0, scale: 0.97 }}
              transition={{ duration: 0.25, ease: [0.22, 1, 0.36, 1] }}
              className="group rounded-2xl border border-pitch-border bg-pitch-surface/90 p-4 transition-colors hover:border-volt/35"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-3">
                  <span className="font-mono text-sm font-bold text-volt tabular-nums">
                    {ball.overNumber}.{ball.ballInOver}
                  </span>
                  <span className={`rounded-md border px-2 py-0.5 font-mono text-[11px] font-semibold tracking-wider ${badge.cls}`}>
                    {badge.text}
                  </span>
                  <span className="text-sm font-medium text-zinc-200">
                    {ball.bowler} <span className="text-zinc-500">to</span> {ball.batter}
                  </span>
                </div>
                <span className="font-mono text-[10px] text-zinc-500">seq #{ball.seq}</span>
              </div>

              <p className="mt-2.5 flex items-start gap-2 text-sm leading-relaxed text-zinc-300">
                <Sparkles className="mt-0.5 h-3.5 w-3.5 shrink-0 text-volt/70" />
                <span>
                  {ball.commentary || 'Generating live AI commentary...'}
                </span>
              </p>
            </motion.article>
          );
        })}
      </AnimatePresence>

      {ordered.length === 0 && (
        <div className="rounded-2xl border border-dashed border-pitch-border p-10 text-center text-sm text-zinc-400">
          Waiting for the next delivery from the live simulator...
        </div>
      )}
    </div>
  );
}