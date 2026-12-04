import { useState } from 'react'
import { COLORS, fmtSeason, stageGroup } from '../metrics.js'

const STAGE_ORDER = ['Finale', 'Demi-finale', 'Quart de finale', 'Huitieme de finale', 'Seizieme de finale',
  'Barrage', 'Phase de ligue', 'Phase de groupes', 'Championnat']

const GROUPINGS = [
  { id: 'competition', label: 'Par compétition', key: (m) => [m.competition] },
  { id: 'stage', label: 'Par tour', key: (m) => [stageGroup(m.stage)], sort: (a, b) => STAGE_ORDER.indexOf(a) - STAGE_ORDER.indexOf(b) },
  { id: 'opponent', label: 'Par adversaire', key: (m) => [m.opponent.name] },
  { id: 'season', label: 'Par saison', key: (m) => [fmtSeason(m.season)], sort: (a, b) => b.localeCompare(a) },
  { id: 'reason', label: 'Par raison', key: (m) => m.bigReasons.map(simplifyReason) },
]

// "Top 5 La Liga" et "Top 5 Premier League" -> regroupes en "Adversaire top 5"
function simplifyReason(r) {
  return r.startsWith('Top ') ? 'Adversaire du top 5' : r
}

/** Resume d'un ensemble de matchs pour un joueur. */
function summarize(matches) {
  const sum = (k) => matches.reduce((t, m) => t + m[k], 0)
  const rated = matches.filter((m) => m.rating != null)
  return {
    matches: matches.length,
    minutes: sum('minutes'),
    goals: sum('goals'),
    assists: sum('assists'),
    pens: sum('penaltiesWon'),
    decisive: matches.filter((m) => m.goals + m.assists + m.penaltiesWon > 0).length,
    rating: rated.length ? rated.reduce((t, m) => t + m.rating, 0) / rated.length : null,
    wins: matches.filter((m) => m.result === 'V').length,
  }
}

/**
 * Detail des grands matchs : contre qui, dans quelle competition, pour quelle raison,
 * et face aux adversaires que les deux joueurs ont affrontes.
 */
export default function BigBreakdown({ data, initialGrouping = 'competition' }) {
  const [grouping, setGrouping] = useState(initialGrouping)
  const g = GROUPINGS.find((x) => x.id === grouping)
  const bigByPlayer = data.players.map((p) => p.matches.filter((m) => m.bigMatch))

  // Groupes presents chez l'un ou l'autre joueur
  const groups = new Map()
  bigByPlayer.forEach((matches, i) => {
    matches.forEach((m) => {
      g.key(m).forEach((k) => {
        if (!groups.has(k)) groups.set(k, [[], []])
        groups.get(k)[i].push(m)
      })
    })
  })
  const rows = [...groups.entries()].sort((a, b) => g.sort
    ? g.sort(a[0], b[0])
    : b[1][0].length + b[1][1].length - (a[1][0].length + a[1][1].length))


  return (
    <>
      <div className="card breakdown">
        <h3>Grands matchs par compétition, tour, adversaire</h3>
        <div className="chips">
          {GROUPINGS.map((x) => (
            <button key={x.id} className={grouping === x.id ? 'active' : ''} onClick={() => setGrouping(x.id)}>
              {x.label}
            </button>
          ))}
        </div>
        <div className="table-scroll">
          <table className="stats breakdown-table">
            <thead>
              <tr>
                <th></th>
                {data.players.map((p, i) => (
                  <th key={p.player.id} style={{ color: COLORS[i] }}>{p.player.name}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {rows.length === 0 && (
                <tr><td colSpan={3} className="muted">Aucun grand match pour l'instant.</td></tr>
              )}
              {rows.map(([group, perPlayer]) => {
                const s = perPlayer.map(summarize)
                const best = s[0].matches && s[1].matches
                  ? (s[0].rating ?? 0) > (s[1].rating ?? 0) ? 0 : (s[1].rating ?? 0) > (s[0].rating ?? 0) ? 1 : null
                  : null
                return (
                  <tr key={group}>
                    <td>{group}</td>
                    {s.map((x, i) => (
                      <td key={i} className={best === i ? 'best' : ''}>
                        {x.matches === 0 ? <span className="muted">–</span> : (
                          <>
                            <span className="bd-main" style={best === i ? { color: COLORS[i] } : undefined}>
                              {x.rating != null ? x.rating.toFixed(2) : '–'} <small>note</small>
                            </span>
                            <span className="bd-sub">
                              {x.matches} m. · {x.wins} V · {x.goals} B · {x.assists} PD{x.pens ? ` · ${x.pens} pen.` : ''}
                            </span>
                            <span className="bd-sub">décisif {x.decisive}/{x.matches}</span>
                          </>
                        )}
                      </td>
                    ))}
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
        <p className="muted small">m. = matchs · V = victoires · B = buts · PD = passes décisives · pen. = penaltys obtenus</p>
      </div>
    </>
  )
}
