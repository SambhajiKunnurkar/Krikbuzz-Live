import { useMemo } from 'react';
import { User } from 'lucide-react';

export default function BatterStatsBar({ balls }) {
  const stats = useMemo(() => {
    const map = {};
    for (const b of balls) {
      if (!b.batter) continue;
      if (!map[b.batter]) {
        map[b.batter] = { name: b.batter, runs: 0, balls: 0, fours: 0, sixes: 0, out: false };
      }
      const s = map[b.batter];
      s.runs += b.runsScored || 0;
      if (b.legal) s.balls += 1;
      if (b.runsScored === 4) s.fours += 1;
      if (b.runsScored === 6) s.sixes += 1;
      if (b.wicket) s.out = true;
    }
    return Object.values(map).sort((a, b) => b.runs - a.runs);
  }, [balls]);

  if (stats.length === 0) return null;

  return (
    <div className="rounded-2xl border border-pitch-border bg-pitch-surface/95 p-4">
      <div className="mb-3 flex items-center justify-between">
        <span className="inline-flex items-center gap-1.5 font-mono text-[11px] uppercase tracking-wider text-zinc-400">
          <User className="h-3.5 w-3.5 text-volt" />
          Batting Scorecard
        </span>
        <span className="font-mono text-[10px] text-zinc-500">LIVE</span>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left font-mono text-xs">
          <thead>
            <tr className="border-b border-pitch-border/80 text-[10px] uppercase tracking-wider text-zinc-500">
              <th className="pb-2 font-medium">Batter</th>
              <th className="pb-2 text-right font-medium">R</th>
              <th className="pb-2 text-right font-medium">B</th>
              <th className="pb-2 text-right font-medium">4s</th>
              <th className="pb-2 text-right font-medium">6s</th>
              <th className="pb-2 text-right font-medium">SR</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-pitch-border/50">
            {stats.map((s) => {
              const sr = s.balls > 0 ? ((s.runs / s.balls) * 100).toFixed(1) : '0.0';
              return (
                <tr key={s.name} className="text-zinc-200">
                  <td className="py-2 font-sans font-medium">
                    {s.name}
                    {!s.out && <span className="ml-1.5 text-volt">*</span>}
                  </td>
                  <td className="py-2 text-right font-bold text-white tabular-nums">{s.runs}</td>
                  <td className="py-2 text-right text-zinc-400 tabular-nums">{s.balls}</td>
                  <td className="py-2 text-right text-outfield tabular-nums">{s.fours}</td>
                  <td className="py-2 text-right text-terracotta tabular-nums">{s.sixes}</td>
                  <td className="py-2 text-right text-zinc-400 tabular-nums">{sr}</td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
}