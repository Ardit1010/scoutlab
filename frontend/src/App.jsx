import { useCallback, useEffect, useState } from 'react'
import { api } from './api.js'
import ComparePage from './compare/ComparePage.jsx'
import DataPage from './DataPage.jsx'
import { fmtSeason } from './metrics.js'

const TABS = [
  { id: 'compare', icon: '⚖️', label: 'Comparer' },
  { id: 'scouting', icon: '🔍', label: 'Scouting', soon: true },
  { id: 'recruit', icon: '📋', label: 'Recrutement', soon: true },
  { id: 'assistant', icon: '💬', label: 'Assistant IA', soon: true },
]

export default function App() {
  const [tab, setTab] = useState('compare')
  const [meta, setMeta] = useState(null)
  const [metaError, setMetaError] = useState(null)
  const [version, setVersion] = useState(0)

  const loadMeta = useCallback(() => {
    api.meta().then((m) => { setMeta(m); setMetaError(null) }).catch((e) => setMetaError(e.message))
  }, [])
  useEffect(loadMeta, [loadMeta])

  // Apres un import, on recharge la meta et on remonte le comparateur
  const onDataChanged = () => {
    loadMeta()
    setVersion((v) => v + 1)
  }

  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">
          <img src="/icon.svg" alt="" width="28" height="28" />
          <span>ScoutLab</span>
        </div>
        <div className="topbar-right">
          {meta?.seasons?.length > 0 && (
            <span className="season">
              {meta.seasons.length > 1
                ? `Saisons ${fmtSeason(meta.seasons[0])} → ${fmtSeason(meta.seasons[meta.seasons.length - 1])}`
                : `Saison ${fmtSeason(meta.seasons[0])}`}
            </span>
          )}
          <button className={`gear ${tab === 'data' ? 'active' : ''}`} title="Données et clés API" onClick={() => setTab('data')}>
            ⚙️
          </button>
        </div>
      </header>

      {meta?.dataset === 'DEMO' && tab !== 'data' && (
        <div className="banner">
          Données de démonstration <strong>fictives</strong> : les noms sont réels mais les statistiques sont
          inventées. <button className="link" onClick={() => setTab('data')}>Importer les vraies données</button>
        </div>
      )}
      {metaError && <div className="banner error">Backend injoignable : {metaError}. Lancez le serveur Spring Boot.</div>}

      <main className="content">
        {tab === 'compare' && <ComparePage key={version} meta={meta} />}
        {tab === 'data' && <DataPage meta={meta} onChanged={onDataChanged} />}
        {TABS.some((t) => t.id === tab && t.soon) && (
          <div className="soon">
            <p className="soon-icon">{TABS.find((t) => t.id === tab).icon}</p>
            <h2>{TABS.find((t) => t.id === tab).label}</h2>
            <p>Bientôt disponible : prochaine étape du projet.</p>
          </div>
        )}
      </main>

      <nav className="bottomnav">
        {TABS.map((t) => (
          <button key={t.id} className={tab === t.id ? 'active' : ''} onClick={() => setTab(t.id)}>
            <span className="nav-icon">{t.icon}</span>
            <span className="nav-label">{t.label}</span>
            {t.soon && <span className="nav-soon">bientôt</span>}
          </button>
        ))}
      </nav>
    </div>
  )
}
