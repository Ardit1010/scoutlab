import { highlightsUrl } from '../metrics.js'

/** Bouton "▶ Vidéo" : ouvre sur YouTube les résumés du joueur pour ce match. */
export default function VideoLink({ player, opponent, competition, kickoff, label = 'Vidéo' }) {
  return (
    <a className="video" href={highlightsUrl(player, opponent, competition, kickoff)} target="_blank"
       rel="noopener noreferrer" title="Voir les résumés de ce match sur YouTube">
      ▶ {label}
    </a>
  )
}
