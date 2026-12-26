import { useMemo } from 'react';
import { User, Flame } from 'lucide-react';

export default function BatterStatsBar({ balls }) {
  const { striker, nonStriker, bowlerStats } = useMemo(() => {
    if (!balls || balls.length === 0) {
      return { striker: null, nonStriker: null, bowlerStats: null };
    }

    const batterMap = {};
    const lastBall = balls[balls.length - 1];
    const currentBowlerName = lastBall.bowler;

    const bowler = {
      name: currentBowlerName,
      runsConceded: 0,
      legalBalls: 0,
      wickets: 0,
    };

    for (const b of balls) {
      if (b.batter) {
        if (!batterMap[b.batter]) {
          batterMap[b.batter] = {
            name: b.batter,
            runs: 0,
            balls: 0,
            fours: 0,
            sixes: 0,
            out: false,
            lastSeq: 0,
          };
        }
        const s = batterMap[b.batter];
        s.runs += b.runsScored || 0;
        if (b.legal) s.balls += 1;
        if (b.runsScored === 4) s.fours += 1;
        if (b.runsScored === 6) s.sixes += 1;
        if (b.wicket) s.out = true;
        s.lastSeq = b.seq;
      }

      if (b.bowler === currentBowlerName) {
        bowler.runsConceded += (b.runsScored || 0) + (b.extras || 0);
        if (b.legal) bowler.legalBalls += 1;
        if (b.wicket) bowler.wickets += 1;
      }
    }

    const notOutBatters = Object.values(batterMap)
      .filter((b) => !b.out)
      .sort((a, b) => b.lastSeq - a.lastSeq);

    const activeStriker = notOutBatters.find((b) => b.name === lastBall.batter) || notOutBatters[0] || batterMap[lastBall.batter];
    const activeNonStriker = notOutBatters.find((b) => b.name !== activeStriker?.name) || null;

    return {
      striker: activeStriker,
      nonStriker: activeNonStriker,
      bowlerStats: bowler,
    };
  }, [balls]);

  if (!striker || !bowlerStats) return null;

  const battersAtCrease = [
    { ...striker, onStrike: true },
    ...(nonStriker ? [{ ...nonStriker, onStrike: false }] : []),
  ];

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
            At the Crease
          </span>
          <span className="rounded-md border border-volt/30 bg-volt/10 px-2 py-0.5 font-mono text-[10px] font-semibold text-volt">
            BATTING
          </span>
        </div>

        <div className="divide-y divide-pitch-border/60">
          {battersAtCrease.map((batter) => {
            const sr =
              batter.balls > 0
                ? ((batter.runs / batter.balls) * 100).toFixed(1)
                : '0.0';

            return (
              <div
                key={batter.name}
                className="flex items-center justify-between gap-4 py-2 first:pt-0 last:pb-0"
              >
                <div>
                  <p className="font-display text-base font-bold text-white">
                    {batter.name}
                    {batter.onStrike && <span className="ml-1 text-volt">*</span>}
                  </p>
                  <p className="font-mono text-[11px] text-zinc-400 tabular-nums">
                    {batter.onStrike ? 'On Strike' : 'Non-Striker'} · SR {sr}
                  </p>
                </div>

                <div className="flex items-baseline gap-4 font-mono">
                  <div className="text-right">
                    <p className="text-[10px] uppercase tracking-wider text-zinc-500">Runs</p>
                    <p className="font-display text-xl font-bold text-white tabular-nums">
                      {batter.runs}
                      <span className="ml-1 text-xs font-normal text-zinc-400">
                        ({batter.balls})
                      </span>
                    </p>
                  </div>
                  <div className="text-right">
                    <p className="text-[10px] uppercase tracking-wider text-zinc-500">4s</p>
                    <p className="text-xs font-bold text-outfield tabular-nums">{batter.fours}</p>
                  </div>
                  <div className="text-right">
                    <p className="text-[10px] uppercase tracking-wider text-zinc-500">6s</p>
                    <p className="text-xs font-bold text-terracotta tabular-nums">{batter.sixes}</p>
                  </div>
                </div>
              </div>
            );
          })}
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