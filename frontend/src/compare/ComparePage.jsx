import { useEffect, useState } from 'react'
import { api } from '../api.js'
import { COLORS, fmtSeason } from '../metrics.js'
import PlayerPicker from './PlayerPicker.jsx'
import RadarChart from './RadarChart.jsx'
import StatsTable from './StatsTable.jsx'
import MatchList from './MatchList.jsx'
import Percentiles from './Percentiles.jsx'
import Positions from './Positions.jsx'
import Duel from './Duel.jsx'
import Opponents from './Opponents.jsx'
import BigBreakdown from './BigBreakdown.jsx'
import Influence from './Influence.jsx'
import Presence from './Presence.jsx'
import Filters from './Filters.jsx'
import Trophies from './Trophies.jsx'
import HeadToHead from './HeadToHead.jsx'

const CRITERIA = [
  { id: 'OPPONENT', label: 'Adversaire du top 5', hint: 'des 5 grands championnats' },
  { id: 'STAGE', label: 'Grand moment', hint: 'quart, demi, finale' },
  { id: 'NATION', label: 'Grosse sélection', hint: 'France, Espagne, Argentine…' },
]
const ALL_CRITERIA = CRITERIA.map((c) => c.id)

/** Ce qui compte comme "grand match" : par défaut les trois, au moins un. */
function BigCriteria({ value, onChange }) {
  const selected = value?.length ? value : ALL_CRITERIA
  const toggle = (id) => {
    const next = selected.includes(id) ? selected.filter((c) => c !== id) : [...selected, id]
    if (next.length) onChange(next.length === ALL_CRITERIA.length ? null : next)
  }
  return (
    <div className="chips">
      {CRITERIA.map((c) => (
        <button key={c.id} className={selected.includes(c.id) ? 'active' : ''} onClick={() => toggle(c.id)} title={c.hint}>
          {selected.includes(c.id) ? '☑' : '☐'} {c.label} <small>({c.hint})</small>
        </button>
      ))}
    </div>
  )
}

/**
 * Quels matchs regarder : par défaut les grands matchs ET les grosses perfs,
 * on peut décocher l'un des deux, ou tout voir.
 */
function MatchSelector({ view, onView }) {
  const on = (k) => !view.all && view[k]
  const toggle = (k) => {
    const next = view.all ? { all: false, big: k === 'big', perf: k === 'perf' } : { ...view, [k]: !view[k] }
    if (next.big || next.perf) onView(next)
  }
  return (
    <div className="selector">
      <div className="chips">
        <button className={on('big') ? 'active' : ''} onClick={() => toggle('big')}>
          {on('big') ? '☑' : '☐'} 🔥 Grands matchs
        </button>
        <button className={on('perf') ? 'active' : ''} onClick={() => toggle('perf')}>
          {on('perf') ? '☑' : '☐'} ⭐ Grosses perfs
        </button>
        <button className={view.all ? 'active' : ''}
                onClick={() => onView(view.all ? { all: false, big: true, perf: true } : { ...view, all: true })}>
          Tous les matchs
        </button>
      </div>
    </div>
  )
}

const SECTIONS = {
  big: { title: '🔥 Grands matchs', hint: 'Contre un gros (top 5 des grands championnats, grosse sélection) ou en quart, demi, finale.' },
  perf: { title: '⭐ Grosses perfs', hint: 'Note ≥ 8, 2 buts / passes D ou but décisif, même contre un petit adversaire.' },
  all: { title: 'Tous les matchs', hint: 'Tous les matchs joués.' },
}

const scopeOf = (v) => (v.all ? 'all' : v.big && v.perf ? 'key' : v.big ? 'big' : 'perf')

export default function ComparePage({ meta }) {
  const [players, setPlayers] = useState([null, null])
  const [view, setView] = useState({ all: false, big: true, perf: true })
  const [position, setPosition] = useState(null)
  const [season, setSeason] = useState(null) // null = toutes les saisons
  const [filter, setFilter] = useState({}) // competition, tour, adversaire, criteres de grand match
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(false)

  // Comparaison proposee par defaut : Pedri vs Arda Guler
  useEffect(() => {
    Promise.all([api.searchPlayers('pedri'), api.searchPlayers('guler')])
      .then(([a, b]) => setPlayers((cur) => [cur[0] ?? a[0] ?? null, cur[1] ?? b[0] ?? null]))
      .catch(() => {})
  }, [])

  useEffect(() => {
    const [a, b] = players
    if (!a || !b) return
    setLoading(true)
    setError(null)
    api
      .compare(a.id, b.id, position, season ? [season] : null, filter)
      .then(setData)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false))
  }, [players, position, season, filter])

  const seasonOptions = meta?.availableSeasons?.length ? meta.availableSeasons : meta?.seasons ?? []

  const pick = (index) => (p) => {
    setPosition(null)
    setFilter({})
    setPlayers((cur) => cur.map((x, i) => (i === index ? p : x)))
  }
  const scope = scopeOf(view)
  const ready = data && data.players.length === 2
  const names = ready ? data.players.map((p) => p.player.name) : []
  const lines = ready ? data.players.map((p) => p[scope]) : []
  const positionLabel = ready && position ? data.commonPositions.find((p) => p.code === position)?.label : null
  const refining = filter.competitions?.length || filter.stage || filter.opponent || filter.big || position

  return (
    <section className="compare">
      <div className="pickers">
        <PlayerPicker color={COLORS[0]} player={players[0]} onSelect={pick(0)} placeholder="Joueur 1 (ex. Pedri)" />
        <span className="vs">vs</span>
        <PlayerPicker color={COLORS[1]} player={players[1]} onSelect={pick(1)} placeholder="Joueur 2 (ex. Güler)" />
      </div>

      {seasonOptions.length > 1 && (
        <div className="chips season-chips">
          <button className={!season ? 'active' : ''} onClick={() => setSeason(null)}>
            Toutes les saisons ({fmtSeason(seasonOptions[0])} → {fmtSeason(seasonOptions[seasonOptions.length - 1])})
          </button>
          {[...seasonOptions].reverse().map((s) => (
            <button key={s} className={season === s ? 'active' : ''} onClick={() => setSeason(s)}>{fmtSeason(s)}</button>
          ))}
        </div>
      )}

      <MatchSelector view={view} onView={setView} />

      <details className="refine" open={refining ? true : undefined}>
        <summary>🎯 Affiner <small>(compétition, tour, adversaire, poste, ce qui compte comme grand match)</small></summary>
        <div className="card">
          <p className="filter-label">Compte comme grand match</p>
          <BigCriteria value={filter.big} onChange={(big) => setFilter({ ...filter, big })} />
        </div>
        {data && <Filters options={data.filterOptions} filter={filter} onChange={setFilter} />}
        {ready && <Positions data={data} filter={position} onFilter={setPosition} />}
      </details>

      {positionLabel && <p className="rule">Filtre actif : uniquement les matchs joués comme <b>{positionLabel.toLowerCase()}</b>.</p>}
      {error && <p className="banner error">{error}</p>}
      {loading && !ready && <p className="muted">Chargement…</p>}

      {ready && (
        <div className={loading ? 'dim' : ''}>
          {/* 1. Grands matchs en haut, puis grosses perfs : chacun avec son duel et "contre qui" */}
          {(view.all ? ['all'] : ['big', 'perf'].filter((k) => view[k])).map((k) => (
            <section key={k} className={`block block-${k}`}>
              <h2 className="block-title">{SECTIONS[k].title}</h2>
              <p className="muted small">{SECTIONS[k].hint}</p>
              <Duel data={data} scope={k} title="Le duel" />
              <Opponents data={data} scope={k} />
            </section>
          ))}

          {/* 3. Quand ils se sont affrontes */}
          <HeadToHead data={data} />

          {/* 4. Le reste, replie pour garder la page claire */}
          <details className="more">
            <summary>📊 Plus de détails <small>(par compétition, liste des matchs, influence, trophées, statistiques)</small></summary>
            {lines.some((l) => l.lowSample) && (
              <p className="warning">
                ⚠️ Petit échantillon :{' '}
                {lines.map((l, i) => (l.lowSample ? `${names[i]} n'a joué que ${l.minutes} min` : null))
                  .filter(Boolean).join(', ')}
                . Les moyennes par 90 minutes sont encore peu fiables.
              </p>
            )}
            {view.big && !view.all && <BigBreakdown data={data} />}
            <MatchList data={data} scope={scope} />
            <Influence data={data} scope={scope} />
            <Presence data={data} scope={scope} />
            <Trophies data={data} />
            <div className="grid">
              <div className="card">
                <h3>📊 Statistiques</h3>
                <StatsTable data={data} scope={scope} />
              </div>
              <div className="card">
                <h3>Profil (par 90 min)</h3>
                <RadarChart lines={lines} names={names} />
                <p className="muted small">Échelle relative : sur chaque axe, le meilleur des deux vaut 100.</p>
              </div>
            </div>
            {scope === 'all' && !position && <Percentiles data={data} />}
          </details>
        </div>
      )}
    </section>
  )
}
