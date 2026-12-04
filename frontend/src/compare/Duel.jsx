import { COLORS, inScope } from '../metrics.js'

/** Totaux simples sur les matchs choisis : ce qu'on regarde en premier. */
function totals(matches) {
  const sum = (k) => matches.reduce((t, m) => t + m[k], 0)
  const rated = matches.filter((m) => m.rating != null)
  const n = matches.length
  return {
    matches: n,
    winRate: n ? matches.filter((m) => m.result === 'V').length / n : null,
    goals: n ? sum('goals') / n : null,
    assists: n ? sum('assists') / n : null,
    totalGoals: sum('goals'),
    totalAssists: sum('assists'),
    decisive: n ? matches.filter((m) => m.goals + m.assists + m.penaltiesWon > 0).length / n : null,
    rating: rated.length ? rated.reduce((t, m) => t + m.rating, 0) / rated.length : null,
    raw: { wins: matches.filter((m) => m.result === 'V').length, decisive: matches.filter((m) => m.goals + m.assists + m.penaltiesWon > 0).length },
  }
}

const pct = (v) => (v == null ? '–' : `${Math.round(v * 100)} %`)

const ROWS = [
  { key: 'rating', label: 'Note moyenne', show: (t) => (t.rating == null ? '–' : t.rating.toFixed(2)) },
  { key: 'goals', label: 'Buts par match', show: (t) => <>{t.goals.toFixed(2)} <small>({t.totalGoals} au total)</small></> },
  { key: 'assists', label: 'Passes D par match', show: (t) => <>{t.assists.toFixed(2)} <small>({t.totalAssists} au total)</small></> },
  { key: 'decisive', label: 'Décisif (but ou passe D)', show: (t) => <>{pct(t.decisive)} <small>({t.raw.decisive}/{t.matches})</small></> },
  { key: 'winRate', label: 'Victoires', show: (t) => <>{pct(t.winRate)} <small>({t.raw.wins}/{t.matches})</small></> },
]

/**
 * Le duel en un coup d'oeil : les deux joueurs cote a cote sur les matchs choisis,
 * le meilleur de chaque ligne est mis en couleur.
 */
export default function Duel({ data, scope, title }) {
  const t = data.players.map((p) => totals(p.matches.filter((m) => inScope(scope, m))))
  const score = [0, 0]
  const best = ROWS.map((r) => {
    const a = t[0][r.key], b = t[1][r.key]
    if (a == null || b == null || a === b || !t[0].matches || !t[1].matches) return null
    const w = a > b ? 0 : 1
    score[w]++
    return w
  })

  return (
    <div className="card duel">
      <h3>{title}</h3>
      <div className="duel-head">
        {data.players.map((p, i) => (
          <div key={p.player.id} className="duel-player" style={{ color: COLORS[i] }}>
            <b>{p.player.name}</b>
            <span className="duel-score">{score[i]}</span>
            <small className="muted">{t[i].matches} match{t[i].matches > 1 ? 's' : ''}</small>
          </div>
        ))}
      </div>
      <table className="duel-table">
        <tbody>
          {ROWS.map((r, k) => (
            <tr key={r.key}>
              <td className={best[k] === 0 ? 'win' : ''} style={best[k] === 0 ? { color: COLORS[0] } : undefined}>
                {t[0].matches ? r.show(t[0]) : '–'}
              </td>
              <th>{r.label}</th>
              <td className={best[k] === 1 ? 'win' : ''} style={best[k] === 1 ? { color: COLORS[1] } : undefined}>
                {t[1].matches ? r.show(t[1]) : '–'}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
