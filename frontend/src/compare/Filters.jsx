/**
 * Barre "Affiner" : une ou plusieurs competitions, un tour et/ou un adversaire.
 * Toute la comparaison (stats, grands matchs, moments, avec/sans lui...) se recalcule sur ces matchs.
 */
export default function Filters({ options, filter, onChange }) {
  if (!options) return null
  const competitions = filter.competitions ?? []
  const toggleCompetition = (id) => onChange({
    ...filter,
    competitions: competitions.includes(id) ? competitions.filter((c) => c !== id) : [...competitions, id],
  })
  const setStage = (id) => onChange({ ...filter, stage: filter.stage === id ? null : id })
  const active = competitions.length || filter.stage || filter.opponent

  return (
    <div className="card filters">
      <div className="filters-head">
        <h3>🎯 Affiner</h3>
        {active && <button className="link" onClick={() => onChange({})}>Tout effacer</button>}
      </div>

      <p className="filter-label">Compétitions <small>(plusieurs possibles)</small></p>
      <div className="chips">
        {options.competitions.map((o) => (
          <button key={o.id} className={competitions.includes(o.id) ? 'active' : ''} onClick={() => toggleCompetition(o.id)}>
            {competitions.includes(o.id) ? '✓ ' : ''}{o.label} <small>({o.matches})</small>
          </button>
        ))}
      </div>

      <p className="filter-label">Tour</p>
      <div className="chips">
        {options.stages.map((o) => (
          <button key={o.id} className={filter.stage === o.id ? 'active' : ''} onClick={() => setStage(o.id)}>
            {o.label} <small>({o.matches})</small>
          </button>
        ))}
      </div>

      <p className="filter-label">Adversaire</p>
      <select value={filter.opponent ?? ''} onChange={(e) => onChange({ ...filter, opponent: e.target.value || null })}>
        <option value="">Tous les adversaires</option>
        {options.opponents.map((o) => (
          <option key={o.id} value={o.id}>{o.big ? '🔥 ' : ''}{o.label} ({o.matches} matchs)</option>
        ))}
      </select>
      <p className="muted small">Les nombres entre parenthèses comptent les matchs des deux joueurs, avant filtre.</p>
    </div>
  )
}
