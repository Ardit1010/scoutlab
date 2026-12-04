import { COLORS } from '../metrics.js'

const ROWS = [
  { key: 'goalInvolvement', label: 'Buts de l’équipe où il est impliqué (but ou passe D)' },
  { key: 'keyPassShare', label: 'Passes clés de l’équipe' },
]

const pct = (v) => (v == null ? '–' : `${Math.round(v * 100)} %`)

/** Influence sur le jeu : quelle part du jeu de son equipe passe par le joueur quand il est sur le terrain. */
export default function Influence({ data, scope }) {
  return (
    <div className="card">
      <h3>🧠 Influence sur le jeu</h3>
      <p className="muted small">Part des actions de son équipe réalisées par le joueur pendant qu’il est sur le terrain.</p>
      <div className="pct">
        {ROWS.map((row) => (
          <div className="pct-row" key={row.key}>
            <span className="pct-label">{row.label}</span>
            <div className="pct-bars">
              {data.players.map((p, i) => {
                const v = p.influence[scope]?.[row.key]
                const base = p.influence.all?.[row.key]
                const delta = scope !== 'all' && v != null && base != null ? Math.round((v - base) * 100) : null
                return (
                  <div className="pct-track" key={i} title={p.player.name}>
                    <div className="pct-fill" style={{ width: `${Math.min(100, (v ?? 0) * 100 * 2)}%`, background: COLORS[i] }} />
                    <span className="pct-value">
                      {pct(v)}
                      {delta != null && delta !== 0 && <b className={delta > 0 ? 'up' : 'down'}> {delta > 0 ? '▲' : '▼'}{Math.abs(delta)}</b>}
                    </span>
                  </div>
                )
              })}
            </div>
          </div>
        ))}
      </div>
      <p className="muted small">Barre pleine = 50 % ou plus. ▲▼ = écart avec sa moyenne de la saison.</p>
    </div>
  )
}
