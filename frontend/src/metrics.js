// Libelles et ordre d'affichage des indicateurs (cles = Metric.key() cote Java)
export const METRICS = [
  { key: 'decisive', label: 'Implication décisive', hint: 'buts + passes D + penaltys obtenus', radar: true },
  { key: 'goals', label: 'Buts' },
  { key: 'assists', label: 'Passes décisives' },
  { key: 'penaltiesWon', label: 'Penaltys obtenus' },
  { key: 'shots', label: 'Tirs', radar: true },
  { key: 'shotsOn', label: 'Tirs cadrés' },
  { key: 'keyPasses', label: 'Passes clés', radar: true },
  { key: 'passes', label: 'Passes' },
  { key: 'dribbles', label: 'Dribbles réussis', radar: true },
  { key: 'foulsDrawn', label: 'Fautes provoquées', radar: true },
  { key: 'tackles', label: 'Tacles', radar: true },
  { key: 'interceptions', label: 'Interceptions', radar: true },
  { key: 'duelsWon', label: 'Duels gagnés', radar: true },
]

export const RATIOS = [
  { key: 'passAccuracy', label: 'Précision des passes', unit: '%' },
  { key: 'dribbleSuccessRate', label: 'Dribbles réussis (%)', unit: '%' },
  { key: 'avgRating', label: 'Note moyenne', unit: '' },
]

export const COLORS = ['#38bdf8', '#f97316']

export function fmt(value, digits = 2) {
  if (value === null || value === undefined) return '–'
  return Number(value).toFixed(digits)
}

/** Le match (ou le moment) fait-il partie de l'onglet choisi ? */
export function inScope(scope, m) {
  if (scope === 'all') return true
  if (scope === 'perf') return m.bigPerf
  if (scope === 'key') return m.bigMatch || m.bigPerf
  return (scope === 'big') === m.bigMatch
}

/** 2023 -> "2023/24" */
export function fmtSeason(s) {
  return `${s}/${String(s + 1).slice(2)}`
}

/** Regroupe "Championnat · J12" en "Championnat" */
export function stageGroup(stage) {
  return stage?.startsWith('Championnat') ? 'Championnat' : stage || 'Autre'
}

/**
 * Lien vers la recherche YouTube des resumes du joueur pour ce match (gratuit, sans cle API).
 * Ex. "Arda Güler vs Bayern München UEFA Champions League 2026 highlights".
 */
export function highlightsUrl(player, opponent, competition, kickoff) {
  // Nom d'usage ("Pedri"), sauf s'il est abrege ("A. Güler") : on prend alors le nom complet
  const usual = player?.name || player || ''
  const name = usual.includes('.') && player?.fullName ? player.fullName : usual
  const year = new Date(kickoff).getFullYear()
  const q = `${name} vs ${opponent} ${competition} ${year} highlights`
  return `https://www.youtube.com/results?search_query=${encodeURIComponent(q)}`
}

export function fmtDate(iso) {
  return new Date(iso).toLocaleDateString('fr-CH', { day: '2-digit', month: 'short', year: 'numeric' })
}
