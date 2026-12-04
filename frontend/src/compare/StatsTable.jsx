import { COLORS, METRICS, RATIOS, fmt } from '../metrics.js'

/** Valeur d'un indicateur dans une StatLine (par 90 min ou ratio). */
function valueOf(line, key) {
  return key in line.per90 ? line.per90[key] : line[key]
}

/**
 * Tableau comparatif. Hors onglet "Global", chaque valeur est suivie de l'ecart
 * avec la moyenne globale du joueur (▲ mieux que d'habitude, ▼ moins bien).
 */
export default function StatsTable({ data, scope }) {
  const [a, b] = data.players
  const rows = [...METRICS.map((m) => ({ ...m, digits: 2 })), ...RATIOS.map((r) => ({ ...r, digits: r.unit === '%' ? 0 : 2 }))]
  const showDelta = scope !== 'all'

  return (
    <table className="stats">
      <thead>
        <tr>
          <th></th>
          <th style={{ color: COLORS[0] }}>{a.player.name}</th>
          <th style={{ color: COLORS[1] }}>{b.player.name}</th>
        </tr>
      </thead>
      <tbody>
        <tr>
          <td>Matchs · minutes</td>
          <td>{a[scope].matches} · {a[scope].minutes}′</td>
          <td>{b[scope].matches} · {b[scope].minutes}′</td>
        </tr>
        {rows.map((row) => {
          const va = valueOf(a[scope], row.key)
          const vb = valueOf(b[scope], row.key)
          const best = va == null || vb == null || va === vb ? null : va > vb ? 0 : 1
          return (
            <tr key={row.key}>
              <td>{row.label}</td>
              {[a, b].map((p, i) => (
                <td key={i} className={best === i ? 'best' : ''} style={best === i ? { color: COLORS[i] } : undefined}>
                  {fmt(i === 0 ? va : vb, row.digits)}
                  {row.unit === '%' && (i === 0 ? va : vb) != null ? '%' : ''}
                  {showDelta && <Delta now={i === 0 ? va : vb} base={valueOf(p.all, row.key)} digits={row.digits} />}
                </td>
              ))}
            </tr>
          )
        })}
      </tbody>
    </table>
  )
}

function Delta({ now, base, digits }) {
  if (now == null || base == null) return null
  const d = now - base
  if (Math.abs(d) < (digits === 0 ? 0.5 : 0.005)) return <span className="delta flat">=</span>
  return (
    <span className={`delta ${d > 0 ? 'up' : 'down'}`}>
      {d > 0 ? '▲' : '▼'} {d > 0 ? '+' : ''}{d.toFixed(digits)}
    </span>
  )
}
