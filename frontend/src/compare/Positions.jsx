import { COLORS } from '../metrics.js'

/**
 * Postes reellement occupes match par match, + filtre "comparer au meme poste".
 */
export default function Positions({ data, filter, onFilter }) {
  const [a, b] = data.players
  const label = (p) => p.positions[0]?.label?.toLowerCase() ?? '?'

  return (
    <div className="card positions">
      <h3>Postes joués cette saison</h3>

      {data.players.map((p, i) => (
        <div className="pos-row" key={p.player.id}>
          <span className="pos-name" style={{ color: COLORS[i] }}>{p.player.name}</span>
          <div className="pos-bar">
            {p.positions.map((s, j) => (
              <span key={s.code} className="pos-seg" title={`${s.matches} matchs · ${s.minutes} min`}
                    style={{ width: `${Math.max(s.percent, 8)}%`, background: COLORS[i], opacity: j === 0 ? 1 : 0.45 }}>
                {s.label} {s.percent}%
              </span>
            ))}
          </div>
        </div>
      ))}

      {!data.samePosition && (
        <p className="warning">
          ⚖️ Postes différents : {a.player.name} joue surtout {label(a)}, {b.player.name} surtout {label(b)}.
          Leurs stats dépendent de leur rôle. Pour une comparaison plus juste, compare-les uniquement sur
          les matchs joués au même poste.
        </p>
      )}

      <div className="chips">
        <button className={!filter ? 'active' : ''} onClick={() => onFilter(null)}>Tous les postes</button>
        {data.commonPositions.map((pos) => (
          <button key={pos.code} className={filter === pos.code ? 'active' : ''} onClick={() => onFilter(pos.code)}>
            Seulement {pos.label.toLowerCase()} <small>(min. {pos.matches} match{pos.matches > 1 ? 's' : ''})</small>
          </button>
        ))}
      </div>
      <p className="muted small">
        Source : poste indiqué par match (gardien, défenseur, milieu, attaquant). Les percentiles comparent chaque
        joueur aux joueurs de son propre poste.
      </p>
    </div>
  )
}
