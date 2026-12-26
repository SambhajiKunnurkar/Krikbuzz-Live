import { useMemo } from 'react';
import { User, Flame } from 'lucide-react';

export default function BatterStatsBar({ balls }) {
  const { batterStats, bowlerStats } = useMemo(() => {
    if (!balls || balls.length === 0) {
      return { batterStats: null, bowlerStats: null };
    }

    const lastBall = balls[balls.length - 1];
    const currentBatterName = lastBall.batter;
    const currentBowlerName = lastBall.bowler;

    const batter = {
      name: currentBatterName,
      runs: 0,
      balls: 0,
      fours: 0,
      sixes: 0,
      out: false,
    };

    const bowler = {
      name: currentBowlerName,
      runsConceded: 0,
      legalBalls: 0,
      wickets: 0,
    };

    for (const b of balls) {
      if (b.batter === currentBatterName) {
        batter.runs += b.runsScored || 0;
        if (b.legal) batter.balls += 1;
        if (b.runsScored === 4) batter.fours += 1;
        if (b.runsScored === 6) batter.sixes += 1;
        if (b.wicket) batter.out = true;
      }

      if (b.bowler === currentBowlerName) {
        bowler.runsConceded += (b.runsScored || 0) + (b.extras || 0);
        if (b.legal) bowler.legalBalls += 1;
        if (b.wicket) bowler.wickets += 1;
      }
    }

    return { batterStats: batter, bowlerStats: bowler };
  }, [balls]);

  if (!batterStats || !bowlerStats) return null;

  const strikeRate =
    batterStats.balls > 0
      ? ((batterStats.runs / batterStats.balls) * 100).toFixed(1)
      : '0.0';

  const overs = `${Math.floor(bowlerStats.legalBalls / 6)}.${bowlerStats.legalBalls % 6}`;
  const economy =
    bowlerStats.legalBalls > 0
      ? (bowlerStats.runsConceded / (bowlerStats.legalBalls / 6)).toFixed(2)
      : '0.00';

  return (
    <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
      <div className="rounded-2xl border border-pitch-border bg-pitch-surface/95 p-4">
        <div className="mb-3 flex items-center justify-between">
          <span className="inline-flex items-center gap-1.5 font-mono text-[11px] uppercase tracking-wider text-zinc-400">
            <User className="h-3.5 w-3.5 text-volt" />
            On Strike
          </span>
          <span className="rounded-md border border-volt/30 bg-volt/10 px-2 py-0.5 font-mono text-[10px] font-semibold text-volt">
            BATTING
          </span>
        </div>

        <div className="flex items-end justify-between gap-4">
          <div>
            <p className="font-display text-lg font-bold text-white">
              {batterStats.name}
              {!batterStats.out && <span className="ml-1 text-volt">*</span>}
            </p>
            <p className="mt-0.5 font-mono text-xs text-zinc-400 tabular-nums">
              SR {strikeRate}
            </p>
          </div>

          <div className="flex items-baseline gap-4 font-mono">
            <div className="text-right">
              <p className="text-[10px] uppercase tracking-wider text-zinc-500">Runs</p>
              <p className="font-display text-2xl font-bold text-white tabular-nums">
                {batterStats.runs}
                <span className="ml-1 text-sm font-normal text-zinc-400">
                  ({batterStats.balls})
                </span>
              </p>
            </div>
            <div className="text-right">
              <p className="text-[10px] uppercase tracking-wider text-zinc-500">4s</p>
              <p className="text-sm font-bold text-outfield tabular-nums">{batterStats.fours}</p>
            </div>
            <div className="text-right">
              <p className="text-[10px] uppercase tracking-wider text-zinc-500">6s</p>
              <p className="text-sm font-bold text-terracotta tabular-nums">{batterStats.sixes}</p>
            </div>
          </div>
        </div>
      </div>

      <div className="rounded-2xl border border-pitch-border bg-pitch-surface/95 p-4">
        <div className="mb-3 flex items-center justify-between">
          <span className="inline-flex items-center gap-1.5 font-mono text-[11px] uppercase tracking-wider text-zinc-400">
            <Flame className="h-3.5 w-3.5 text-terracotta" />
            Current Bowler
          </span>
          <span className="rounded-md border border-terracotta/30 bg-terracotta/10 px-2 py-0.5 font-mono text-[10px] font-semibold text-terracotta">
            BOWLING
          </span>
        </div>

        <div className="flex items-end justify-between gap-4">
          <div>
            <p className="font-display text-lg font-bold text-white">{bowlerStats.name}</p>
            <p className="mt-0.5 font-mono text-xs text-zinc-400 tabular-nums">
              ECON {economy}
            </p>
          </div>

          <div className="flex items-baseline gap-4 font-mono">
            <div className="text-right">
              <p className="text-[10px] uppercase tracking-wider text-zinc-500">Figures</p>
              <p className="font-display text-2xl font-bold text-white tabular-nums">
                <span className="text-crimson">{bowlerStats.wickets}</span>
                <span className="text-zinc-500">-</span>
                {bowlerStats.runsConceded}
              </p>
            </div>
            <div className="text-right">
              <p className="text-[10px] uppercase tracking-wider text-zinc-500">Overs</p>
              <p className="text-sm font-bold text-zinc-200 tabular-nums">{overs}</p>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}