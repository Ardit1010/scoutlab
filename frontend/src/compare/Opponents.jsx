import { useState } from 'react'
import { COLORS, fmtDate, highlightsUrl, inScope } from '../metrics.js'

const LIMIT = 8

/**
 * "Contre qui ?" : une ligne par adversaire, les deux joueurs cote a cote
 * (matchs, victoires, buts, passes D, note). Un clic ouvre le detail des matchs, avec la video.
 * Les adversaires affrontes par les deux passent en premier : c'est la comparaison la plus directe.
 */
export default function Opponents({ data, scope }) {
  const [showAll, setShowAll] = useState(false)
  const [open, setOpen] = useState(null)
  const groups = new Map()
  data.players.forEach((p, i) => {
    p.matches.filter((m) => inScope(scope, m)).forEach((m) => {
      const k = m.opponent.name
      if (!groups.has(k)) groups.set(k, { name: k, big: false, rank: null, per: [[], []] })
      const g = groups.get(k)
      g.per[i].push(m)
      g.big ||= m.bigMatch
      g.rank ??= m.opponentRank
    })
  })
  const both = (g) => (g.per[0].length && g.per[1].length ? 1 : 0)
  const rows = [...groups.values()].sort((a, b) =>
    both(b) - both(a) || Number(b.big) - Number(a.big)
    || b.per[0].length + b.per[1].length - (a.per[0].length + a.per[1].length))
  const visible = showAll ? rows : rows.slice(0, LIMIT)

  return (
    <div className="card opponents">
      <h3>Contre qui ?</h3>
      <p className="muted small">Touchez un adversaire pour voir chaque match et sa vidéo. V = victoires · ⚽ buts · 🅰️ passes D</p>
      {rows.length === 0 && <p className="muted">Aucun match pour l'instant.</p>}
      {visible.map((g) => {
        const s = g.per.map(summarize)
        const best = s[0].n && s[1].n && s[0].rating != null && s[1].rating != null && s[0].rating !== s[1].rating
          ? (s[0].rating > s[1].rating ? 0 : 1) : null
        const isOpen = open === g.name
        return (
          <div key={g.name} className={`opp-row ${isOpen ? 'open' : ''}`}>
            <button className="opp-line" onClick={() => setOpen(isOpen ? null : g.name)}>
              <span className="opp-name">
                {g.big ? '🔥 ' : ''}<strong>{g.name}</strong>
                {g.rank && <small className="muted"> · {g.rank}</small>}
              </span>
              {s.map((x, i) => (
                <span key={i} className="opp-sum" style={{ borderColor: COLORS[i] }}>
                  {x.n === 0 ? <span className="muted">pas joué</span> : <>
                    <span>{x.n} m. · {x.wins} V</span>
                    <span>{x.goals ? `⚽${x.goals} ` : ''}{x.assists ? `🅰️${x.assists}` : ''}</span>
                    <b style={best === i ? { color: COLORS[i] } : undefined}>{x.rating == null ? '–' : x.rating.toFixed(1)}</b>
                  </>}
                </span>
              ))}
              <span className="opp-chevron">{isOpen ? '▾' : '▸'}</span>
            </button>
            {isOpen && (
              <div className="opp-sides">
                {g.per.map((ms, i) => (
                  <div key={i} className="opp-side" style={{ borderColor: COLORS[i] }}>
                    <small style={{ color: COLORS[i] }}>{data.players[i].player.name}</small>
                    {ms.length === 0 ? <span className="muted small">pas joué</span> : ms.map((m) => (
                      <a key={m.fixtureId} className="opp-match" target="_blank" rel="noopener noreferrer"
                         href={highlightsUrl(data.players[i].player, m.opponent.name, m.competition, m.kickoff)}
                         title="Voir le résumé vidéo sur YouTube">
                        <span className={`result r-${m.result}`}>{m.result}</span>
                        <span>{m.score}</span>
                        {m.goals > 0 && <span>⚽{m.goals > 1 ? m.goals : ''}</span>}
                        {m.assists > 0 && <span>🅰️{m.assists > 1 ? m.assists : ''}</span>}
                        {m.rating != null && <b className={m.rating >= 8 ? 'top' : ''}>{m.rating.toFixed(1)}</b>}
                        <small className="muted">▶ {shortStage(m)} · {fmtDate(m.kickoff)}</small>
                      </a>
                    ))}
                  </div>
                ))}
              </div>
            )}
          </div>
        )
      })}
      {rows.length > LIMIT && (
        <button className="link" onClick={() => setShowAll(!showAll)}>
          {showAll ? 'Voir moins' : `Voir les ${rows.length} adversaires`}
        </button>
      )}
    </div>
  )
}

function summarize(ms) {
  const rated = ms.filter((m) => m.rating != null)
  return {
    n: ms.length,
    wins: ms.filter((m) => m.result === 'V').length,
    goals: ms.reduce((t, m) => t + m.goals, 0),
    assists: ms.reduce((t, m) => t + m.assists, 0),
    rating: rated.length ? rated.reduce((t, m) => t + m.rating, 0) / rated.length : null,
  }
}

/** "Demi-finale · LdC", "Liga" : court, pour tenir sur une ligne. */
function shortStage(m) {
  const comp = m.competition
    .replace('UEFA Champions League', 'LdC').replace('UEFA Europa League', 'LE')
    .replace('Copa del Rey', 'Coupe du Roi').replace('World Cup', 'CdM')
  return m.stage && !m.stage.startsWith('Championnat') ? `${m.stage} · ${comp}` : comp
}
