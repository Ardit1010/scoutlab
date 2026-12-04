import { COLORS, fmtDate, inScope } from '../metrics.js'
import VideoLink from './VideoLink.jsx'

const TITLES = {
  all: 'Tous les matchs', big: 'Grands matchs', others: 'Autres matchs', perf: 'Grosses perfs',
  key: 'Grands matchs + grosses perfs',
}

/** Liste des matchs de chaque joueur (date, adversaire, score, poste, stats, note), filtree selon l'onglet. */
export default function MatchList({ data, scope }) {
  return (
    <div className="grid">
      {data.players.map((p, i) => {
        const matches = p.matches.filter((m) => inScope(scope, m))
        return (
          <div className="card" key={p.player.id}>
            <h3 style={{ color: COLORS[i] }}>
              {p.player.name} · {TITLES[scope]} ({matches.length})
            </h3>
            {matches.length === 0 && <p className="muted">Aucun match.</p>}
            <ul className="matches">
              {matches.map((m) => (
                <li key={m.fixtureId} className={m.bigMatch ? 'big' : ''}>
                  <div className="match-head">
                    <span className={`result r-${m.result}`}>{m.result}</span>
                    <span className="match-opp">
                      {m.home ? 'vs' : '@'} <strong>{m.opponent.name}</strong>
                      {m.opponentRank && <small> {m.opponentRank}</small>}
                      {(m.bigMatch || m.bigPerf) && (
                        <span className="reasons">
                          {m.bigReasons.map((r) => (
                            <span key={r} className="reason">🔥 {r}</span>
                          ))}
                          {m.bigPerf && <span className="reason perf">⭐ Grosse perf</span>}
                        </span>
                      )}
                    </span>
                    <span className="score">{m.score}</span>
                    {m.rating != null && <span className={`rating ${ratingClass(m.rating)}`}>{m.rating.toFixed(1)}</span>}
                  </div>
                  <div className="match-meta">
                    <b className="stage">{m.stage}</b> · {m.competition} · {fmtDate(m.kickoff)} · {m.position ?? '?'} · {m.minutes}′
                    {' '}<VideoLink player={p.player} opponent={m.opponent.name} competition={m.competition} kickoff={m.kickoff} />
                  </div>
                  <div className="match-stats">
                    {m.goals > 0 && <span className="hl">⚽ {m.goals} but{m.goals > 1 ? 's' : ''}</span>}
                    {m.assists > 0 && <span className="hl">🅰️ {m.assists} passe{m.assists > 1 ? 's' : ''} D</span>}
                    {m.penaltiesWon > 0 && <span className="hl">🎯 {m.penaltiesWon} penalty obtenu</span>}
                    <span>🔑 {m.keyPasses} passes clés</span>
                    <span>💨 {m.dribbles} dribbles</span>
                    <span>🤕 {m.foulsDrawn} fautes subies</span>
                  </div>
                </li>
              ))}
            </ul>
          </div>
        )
      })}
    </div>
  )
}

function ratingClass(r) {
  if (r >= 7.5) return 'high'
  if (r >= 6.8) return 'mid'
  return 'low'
}
