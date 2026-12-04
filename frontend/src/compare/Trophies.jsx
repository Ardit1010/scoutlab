import { useEffect, useState } from 'react'
import { api } from '../api.js'
import { COLORS } from '../metrics.js'

const ICON = { Vainqueur: '🏆', Finaliste: '🥈', '3e place': '🥉', '4e place': '🎖️' }

/** Nombre de titres gagnes dans une liste de groupes (club ou selection). */
const wins = (groups) => groups.flatMap((g) => g.titles).filter((t) => t.place === 'Vainqueur')
  .reduce((n, t) => n + Math.max(1, t.seasons.length), 0)

/** Palmares : club, selection et individuel (Wikipedia, sinon API-Football + Wikidata). */
export default function Trophies({ data }) {
  return (
    <div className="card">
      <h3>🏆 Trophées</h3>
      <div className="grid">
        {data.players.map((p, i) => <PlayerTrophies key={p.player.id} player={p.player} color={COLORS[i]} />)}
      </div>
      <p className="muted small">Source : palmarès de l’article Wikipedia du joueur (gratuit), sinon API-Football et Wikidata.</p>
    </div>
  )
}

function PlayerTrophies({ player, color }) {
  const [t, setT] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    setT(null)
    setError(null)
    api.trophies(player.id).then(setT).catch((e) => setError(e.message))
  }, [player.id])

  return (
    <div className="rep-player" style={{ borderTopColor: color }}>
      <h4 style={{ color }}>{player.name}</h4>
      {error && <p className="banner error">{error}</p>}
      {!t && !error && <p className="muted small">Recherche du palmarès…</p>}
      {t && (
        <>
          <Section title="Club" count={wins(t.club)} groups={t.club} />
          <Section title="Sélection" count={wins(t.national)} groups={t.national} />
          <h5 className="trophy-title">Individuels · {t.individual.length}</h5>
          {t.individual.length === 0 ? <p className="muted small">Aucune distinction trouvée.</p> : (
            <ul className="trophies">
              {t.individual.map((x, k) => <TitleLine key={k} t={x} />)}
            </ul>
          )}
          {t.note && <p className="muted small">{t.note}</p>}
          {t.sourceUrl && (
            <a className="source" href={t.sourceUrl} target="_blank" rel="noopener noreferrer">[wikipedia.org]</a>
          )}
        </>
      )}
    </div>
  )
}

function Section({ title, count, groups }) {
  return (
    <>
      <h5 className="trophy-title">{title} · <span className="trophy-count">{count} titre{count > 1 ? 's' : ''}</span></h5>
      {groups.length === 0 ? <p className="muted small">Aucun titre trouvé.</p> : groups.map((g) => (
        <div key={g.team}>
          <p className="trophy-group">{g.team}</p>
          <ul className="trophies">
            {g.titles.map((x, k) => <TitleLine key={k} t={x} />)}
          </ul>
        </div>
      ))}
    </>
  )
}

function TitleLine({ t }) {
  const n = t.seasons.length
  return (
    <li>
      {ICON[t.place] ?? '🏅'} {t.competition}
      {t.place === 'Vainqueur' && n > 1 && <b className="trophy-count"> ×{n}</b>}
      {t.place !== 'Vainqueur' && <span className="muted"> ({t.place.toLowerCase()})</span>}
      {n > 0 && <span className="muted"> · {t.seasons.join(', ')}</span>}
    </li>
  )
}
