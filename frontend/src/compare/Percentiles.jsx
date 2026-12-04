import { COLORS, METRICS } from '../metrics.js'

const ROWS = [...METRICS, { key: 'passAccuracy', label: 'Précision des passes' }]

/** Rang de chaque joueur parmi les joueurs du meme poste de son championnat (0 = dernier, 100 = meilleur). */
export default function Percentiles({ data }) {
  const withPct = data.players.filter((p) => p.percentiles)
  if (withPct.length === 0) return null

  return (
    <div className="card">
      <h3>Percentiles de la saison</h3>
      <p className="muted small">
        {withPct.map((p) => `${p.player.name} : vs ${p.percentiles.poolSize} ${p.percentiles.position.toLowerCase()}s de ${p.percentiles.league}`).join(' · ')}
        {' '}(min. 450 minutes jouées)
      </p>
      <div className="pct">
        {ROWS.map((row) => (
          <div className="pct-row" key={row.key}>
            <span className="pct-label">{row.label}</span>
            <div className="pct-bars">
              {data.players.map((p, i) => {
                const v = p.percentiles?.values?.[row.key]
                return (
                  <div className="pct-track" key={i} title={`${p.player.name} : ${v ?? '–'}e percentile`}>
                    <div className="pct-fill" style={{ width: `${v ?? 0}%`, background: COLORS[i] }} />
                    <span className="pct-value">{v ?? '–'}</span>
                  </div>
                )
              })}
            </div>
          </div>
        ))}
      </div>
    </div>
  )
}
