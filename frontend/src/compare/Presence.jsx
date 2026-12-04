import { COLORS } from '../metrics.js'

const pct = (r) => (r.matches ? Math.round((100 * r.wins) / r.matches) : null)
const ppm = (r) => (r.matches ? (3 * r.wins + r.draws) / r.matches : null)
const per = (n, r) => (r.matches ? (n / r.matches).toFixed(1) : '–')

/**
 * Avec lui / sans lui : resultats de son club quand il joue et quand il ne joue pas.
 */
export default function Presence({ data, scope }) {
  return (
    <div className="card">
      <h3>✅ Avec lui / sans lui</h3>
      <p className="muted small">
        Résultats de son club quand il joue (au moins une minute) et quand il ne joue pas (blessure, repos, suspension…).
      </p>
      <div className="impact-grid">
        {data.players.map((p, i) => {
          const { with: w, without: wo } = p.presence?.[scope] ?? { with: {}, without: {} }
          const diff = pct(w) != null && pct(wo) != null ? pct(w) - pct(wo) : null
          return (
            <div key={p.player.id} className="impact" style={{ borderTopColor: COLORS[i] }}>
              <h4 style={{ color: COLORS[i] }}>{p.player.name}</h4>
              <table className="stats presence">
                <thead>
                  <tr><th></th><th>Avec lui</th><th>Sans lui</th></tr>
                </thead>
                <tbody>
                  <tr><td>Matchs</td><td>{w.matches ?? 0}</td><td>{wo.matches ?? 0}</td></tr>
                  <tr>
                    <td>Victoires</td>
                    <td className="best">{pct(w) ?? '–'}{pct(w) != null && ' %'}</td>
                    <td>{pct(wo) ?? '–'}{pct(wo) != null && ' %'}</td>
                  </tr>
                  <tr><td>Bilan V-N-D</td><td>{w.wins}-{w.draws}-{w.losses}</td><td>{wo.wins}-{wo.draws}-{wo.losses}</td></tr>
                  <tr>
                    <td>Points par match</td>
                    <td>{ppm(w)?.toFixed(2) ?? '–'}</td>
                    <td>{ppm(wo)?.toFixed(2) ?? '–'}</td>
                  </tr>
                  <tr><td>Buts marqués / match</td><td>{per(w.goalsFor, w)}</td><td>{per(wo.goalsFor, wo)}</td></tr>
                  <tr><td>Buts encaissés / match</td><td>{per(w.goalsAgainst, w)}</td><td>{per(wo.goalsAgainst, wo)}</td></tr>
                </tbody>
              </table>
              {diff != null && (
                <p className={`presence-verdict ${diff > 0 ? 'up' : diff < 0 ? 'down' : ''}`}>
                  {diff > 0 ? '▲' : diff < 0 ? '▼' : '='} {diff > 0 ? '+' : ''}{diff} points de % de victoires quand il joue
                </p>
              )}
              {(wo.matches ?? 0) < 5 && (
                <p className="muted small">⚠️ Peu de matchs sans lui ({wo.matches ?? 0}) : comparaison peu fiable.</p>
              )}
            </div>
          )
        })}
      </div>
    </div>
  )
}
