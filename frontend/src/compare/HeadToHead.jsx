import { COLORS, fmtDate, fmtSeason } from '../metrics.js'
import VideoLink from './VideoLink.jsx'

/**
 * Confrontations directes : matchs ou les deux joueurs etaient sur le terrain, dans deux equipes adverses.
 */
export default function HeadToHead({ data }) {
  const [a, b] = data.players
  const bMatches = new Map(b.matches.map((m) => [m.fixtureId, m]))
  // Meme match, adversaires differents = ils jouaient l'un contre l'autre (sinon ils sont coequipiers)
  const duels = a.matches
    .filter((m) => bMatches.has(m.fixtureId) && bMatches.get(m.fixtureId).opponent.id !== m.opponent.id)
    .map((m) => ({ a: m, b: bMatches.get(m.fixtureId) }))

  const record = { V: 0, N: 0, D: 0 }
  duels.forEach((d) => { record[d.a.result] = (record[d.a.result] ?? 0) + 1 })
  const total = (side, k) => duels.reduce((t, d) => t + d[side][k], 0)
  const betterRating = [0, 0]
  duels.forEach((d) => {
    if (d.a.rating != null && d.b.rating != null && d.a.rating !== d.b.rating) betterRating[d.a.rating > d.b.rating ? 0 : 1]++
  })

  return (
    <div className="card">
      <h3>🤝 Confrontations directes</h3>
      {duels.length === 0 ? (
        <p className="muted">{a.player.name} et {b.player.name} ne se sont pas encore affrontés cette saison.</p>
      ) : (
        <>
          <div className="h2h-summary">
            <div className="h2h-record">
              <span style={{ color: COLORS[0] }}>{record.V}</span>
              <small>victoires {a.player.name}</small>
            </div>
            <div className="h2h-record">
              <span>{record.N}</span>
              <small>nuls</small>
            </div>
            <div className="h2h-record">
              <span style={{ color: COLORS[1] }}>{record.D}</span>
              <small>victoires {b.player.name}</small>
            </div>
          </div>
          <p className="muted small">
            {duels.length} confrontation{duels.length > 1 ? 's' : ''} :{' '}
            {Object.entries(duels.reduce((acc, d) => ({ ...acc, [d.a.season]: (acc[d.a.season] ?? 0) + 1 }), {}))
              .sort((x, y) => y[0] - x[0])
              .map(([s, n]) => `${fmtSeason(Number(s))} : ${n}`).join(' · ')}
          </p>
          <table className="stats">
            <thead>
              <tr>
                <th></th>
                <th style={{ color: COLORS[0] }}>{a.player.name}</th>
                <th style={{ color: COLORS[1] }}>{b.player.name}</th>
              </tr>
            </thead>
            <tbody>
              <tr><td>Buts</td><td>{total('a', 'goals')}</td><td>{total('b', 'goals')}</td></tr>
              <tr><td>Passes décisives</td><td>{total('a', 'assists')}</td><td>{total('b', 'assists')}</td></tr>
              <tr><td>Penaltys obtenus</td><td>{total('a', 'penaltiesWon')}</td><td>{total('b', 'penaltiesWon')}</td></tr>
              <tr><td>Passes clés</td><td>{total('a', 'keyPasses')}</td><td>{total('b', 'keyPasses')}</td></tr>
              <tr><td>Meilleure note du match</td><td>{betterRating[0]} fois</td><td>{betterRating[1]} fois</td></tr>
            </tbody>
          </table>
          <ul className="matches h2h-list">
            {duels.map(({ a: ma, b: mb }) => (
              <li key={ma.fixtureId} className="big">
                <div className="match-head">
                  <span className={`result r-${ma.result}`}>{ma.result}</span>
                  <span className="match-opp"><strong>{a.player.name}</strong> vs <strong>{b.player.name}</strong></span>
                  <span className="score">{ma.score}</span>
                </div>
                <div className="match-meta">
                  <b className="stage">{ma.stage}</b> · {ma.competition} · {fmtDate(ma.kickoff)} · {fmtSeason(ma.season)}
                  {' '}<VideoLink player={a.player} opponent={ma.opponent.name} competition={ma.competition} kickoff={ma.kickoff}
                                  label={a.player.name} />
                  {' '}<VideoLink player={b.player} opponent={mb.opponent.name} competition={mb.competition} kickoff={mb.kickoff}
                                  label={b.player.name} />
                </div>
                <div className="h2h-sides">
                  {[ma, mb].map((m, i) => (
                    <div key={i} style={{ borderColor: COLORS[i] }} className="common-side">
                      <span>{m.minutes}′ {m.goals > 0 && `· ⚽${m.goals} `}{m.assists > 0 && `· 🅰️${m.assists} `}{m.penaltiesWon > 0 && `· 🎯${m.penaltiesWon}`}</span>
                      <span className="small muted">{m.keyPasses} passes clés · {m.dribbles} dribbles</span>
                      {m.rating != null && <b>Note {m.rating.toFixed(1)}</b>}
                    </div>
                  ))}
                </div>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  )
}
