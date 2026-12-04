import { useEffect, useState } from 'react'
import { adminToken, api } from './api.js'
import { fmtSeason } from './metrics.js'

const LEAGUES = [
  { id: 140, name: 'La Liga' },
  { id: 39, name: 'Premier League' },
  { id: 135, name: 'Serie A' },
  { id: 78, name: 'Bundesliga' },
  { id: 61, name: 'Ligue 1' },
]

/**
 * Importer une equipe entiere via PitchAPI (saisons recentes, 15 000 requetes/jour) :
 * tous ses matchs, donc tous ses joueurs deviennent comparables. L'equipe est ensuite mise a jour chaque nuit.
 */
function TeamImport({ meta, busy, run }) {
  const [league, setLeague] = useState(140)
  const [teams, setTeams] = useState([])
  const [teamId, setTeamId] = useState('')
  const [error, setError] = useState(null)

  const load = () => {
    setError(null)
    api.teams(league)
      .then((list) => {
        setTeams(list)
        setTeamId((cur) => (list.some((t) => String(t.id) === String(cur)) ? cur : list[0]?.id ?? ''))
      })
      .catch((e) => setError(e.message))
  }
  useEffect(load, [league])

  const team = teams.find((t) => String(t.id) === String(teamId))
  const recent = (meta?.seasons ?? []).slice(-2).map(fmtSeason).join(' et ')

  return (
    <div className="card">
      <h3>🏟️ Importer une équipe</h3>
      <p className="muted small">
        Tous les matchs de l’équipe en {recent || 'saisons récentes'} (championnat + Coupes d’Europe) : <b>tous ses
        joueurs</b> deviennent comparables. Via PitchAPI (gratuit, environ 5 minutes par équipe), sans toucher au
        quota API-Football. L’équipe est ensuite mise à jour chaque nuit.
      </p>
      {!meta?.pitchKeyConfigured && <p className="banner error">Clé PitchAPI absente : ajoutez PITCHAPI_KEY dans secrets.properties.</p>}
      <div className="inline-form">
        <select value={league} onChange={(e) => setLeague(Number(e.target.value))}>
          {LEAGUES.map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}
        </select>
        <select value={teamId} onChange={(e) => setTeamId(e.target.value)} disabled={teams.length === 0}>
          {teams.length === 0 && <option>Aucune équipe : importez d’abord les classements</option>}
          {teams.map((t) => (
            <option key={t.id} value={t.id}>{t.rank}. {t.name}{t.followed ? ' ✓ importée' : ''}</option>
          ))}
        </select>
        <button disabled={!!busy || !team || !meta?.pitchKeyConfigured}
                onClick={() => run(`Équipe ${team.name}`, () => api.importTeam(team.id), load)}>
          Importer l’équipe
        </button>
      </div>
      {error && <p className="banner error">{error}</p>}
      {busy?.startsWith('Équipe') && <p className="muted">⏳ Import de {team?.name} en cours… (quelques minutes)</p>}
    </div>
  )
}

/** Page d'administration : cles, test de l'API, import des vraies donnees. */
export default function DataPage({ meta, onChanged }) {
  const [status, setStatus] = useState(null)
  const [busy, setBusy] = useState(null)
  const [log, setLog] = useState([])
  const [name, setName] = useState('')
  const [league, setLeague] = useState(140)
  const [found, setFound] = useState([])
  const [locked, setLocked] = useState(false)
  const [password, setPassword] = useState('')

  // Version en ligne : l'administration demande un mot de passe
  useEffect(() => {
    const onLocked = () => setLocked(true)
    window.addEventListener('admin-auth-required', onLocked)
    return () => window.removeEventListener('admin-auth-required', onLocked)
  }, [])

  if (locked) {
    return (
      <section className="data-page">
        <h2>⚙️ Données</h2>
        <div className="card">
          <h3>🔒 Administration</h3>
          <p className="muted small">Les imports et la gestion des données sont réservés à l’administrateur.</p>
          <form className="inline-form" onSubmit={(e) => { e.preventDefault(); adminToken.set(password); location.reload() }}>
            <input type="password" value={password} placeholder="Mot de passe" autoComplete="current-password"
                   onChange={(e) => setPassword(e.target.value)} />
            <button className="primary" disabled={!password}>Entrer</button>
          </form>
        </div>
      </section>
    )
  }

  const run = async (label, fn, after) => {
    setBusy(label)
    try {
      const res = await fn()
      after?.(res)
      setLog((l) => [`✅ ${label} : ${res?.message ?? 'OK'}`, ...l])
      onChanged?.()
    } catch (e) {
      setLog((l) => [`❌ ${label} : ${e.message}`, ...l])
    } finally {
      setBusy(null)
    }
  }

  return (
    <section className="data-page">
      <h2>⚙️ Données</h2>

      <TeamImport meta={meta} busy={busy} run={run} />

      <div className="card">
        <h3>État</h3>
        <ul className="kv">
          <li><span>Données affichées</span><b>{meta?.dataset === 'DEMO' ? 'Démo fictive' : meta?.dataset === 'API' ? 'Réelles (API-Football)' : 'Vide'}</b></li>
          <li><span>Saisons (gratuites)</span><b>{meta?.seasons?.map(fmtSeason).join(', ') ?? '–'}</b></li>
          <li><span>Clé API-Football</span><b>{meta?.apiKeyConfigured ? '✅ configurée' : '❌ absente'}</b></li>
          <li><span>Clé PitchAPI (saisons récentes, 15 000 req./jour)</span><b>{meta?.pitchKeyConfigured ? '✅ configurée' : '❌ absente'}</b></li>
          <li><span>Wikidata (distinctions individuelles)</span><b>✅ gratuit, sans clé</b></li>
        </ul>
        {!meta?.apiKeyConfigured && (
          <p className="muted small">
            Pour ajouter la clé API-Football gratuite : copiez <code>backend/secrets.properties.example</code> en
            {' '}<code>backend/secrets.properties</code>, collez la clé, puis redémarrez le backend.
          </p>
        )}
        <button className="primary" disabled={!!busy || !meta?.apiKeyConfigured}
                onClick={() => run('Test de la clé', api.apiStatus, setStatus)}>
          Tester ma clé API-Football (2 requêtes)
        </button>
        {status && (
          <ul className="kv">
            <li><span>Plan</span><b>{status.plan ?? '?'}</b></li>
            <li><span>Requêtes aujourd'hui</span><b>{status.requestsToday ?? '?'} / {status.limitDay ?? '?'}</b></li>
            <li><span>Saison en cours accessible</span><b>{status.seasonAccessible ? '✅ oui' : '❌ non'}</b></li>
          </ul>
        )}
      </div>

      <div className="card">
        <h3>Importer les vraies données</h3>
        <p className="muted small">
          Le premier import remplace la démo. Plan gratuit : environ 100 requêtes par jour ; l'import s'arrête avant
          la limite et reprend le lendemain sans redemander les matchs déjà importés.
        </p>

        <ol className="steps">
          <li>
            <b>Classements des 5 grands championnats</b> (5 requêtes par saison) : définit les grosses équipes de chaque saison.
            <br />
            <button disabled={!!busy || !meta?.apiKeyConfigured} onClick={() => run('Classements', api.importStandings)}>
              Importer les classements
            </button>
          </li>
          <li>
            <b>Chercher un joueur</b> (1 requête) : il sera suivi et mis à jour chaque nuit.
            <div className="inline-form">
              <input value={name} placeholder="ex. pedri" onChange={(e) => setName(e.target.value)} />
              <select value={league} onChange={(e) => setLeague(Number(e.target.value))}>
                {LEAGUES.map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}
              </select>
              <button disabled={!!busy || !meta?.apiKeyConfigured || name.trim().length < 3}
                      onClick={() => run(`Recherche « ${name} »`, () => api.importSearch(name.trim(), league), setFound)}>
                Chercher
              </button>
            </div>
            {found.length > 0 && (
              <ul className="found">
                {found.map((p) => (
                  <li key={p.id}>
                    <span><b>{p.name}</b> <small className="muted">{p.team?.name} · {p.position}</small></span>
                    <button disabled={!!busy} onClick={() => run(`Matchs de ${p.name}`, () => api.importMatches(p.id))}>
                      Importer ses matchs (toutes les saisons, club + sélection)
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </li>
          <li>
            <b>Joueurs du championnat</b> (1 requête par page de 20) : nécessaire pour les percentiles.
            <br />
            <button disabled={!!busy || !meta?.apiKeyConfigured} onClick={() => run('Joueurs du championnat', () => api.importLeague(league))}>
              Importer les joueurs de {LEAGUES.find((l) => l.id === league).name}
            </button>
          </li>
        </ol>
        {busy && <p className="muted">⏳ {busy} en cours… (le plan gratuit impose une pause entre les requêtes)</p>}
      </div>

      {log.length > 0 && (
        <div className="card">
          <h3>Journal</h3>
          <ul className="small log">{log.map((l, i) => <li key={i}>{l}</li>)}</ul>
        </div>
      )}

      <button className="link" disabled={!!busy} onClick={() => run('Démo rechargée', api.reloadDemo)}>
        Revenir aux données de démonstration
      </button>
    </section>
  )
}
