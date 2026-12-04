// Mot de passe administrateur (version en ligne) : garde uniquement sur cet appareil
const TOKEN_KEY = 'scoutlab.adminToken'
export const adminToken = {
  get: () => localStorage.getItem(TOKEN_KEY) ?? '',
  set: (t) => (t ? localStorage.setItem(TOKEN_KEY, t) : localStorage.removeItem(TOKEN_KEY)),
}

async function get(url, options = {}) {
  const headers = { ...(options.headers ?? {}) }
  if (url.startsWith('/api/admin') && adminToken.get()) headers['X-Admin-Token'] = adminToken.get()
  const res = await fetch(url, { ...options, headers })
  if (!res.ok) {
    const body = await res.json().catch(() => ({}))
    if (res.status === 401 && url.startsWith('/api/admin')) window.dispatchEvent(new Event('admin-auth-required'))
    throw new Error(body.message || body.error || `Erreur ${res.status}`)
  }
  return res.json()
}

const post = (url) => get(url, { method: 'POST' })

export const api = {
  meta: () => get('/api/meta'),
  searchPlayers: (q) => get(`/api/players/search?q=${encodeURIComponent(q)}`),
  trophies: (id) => get(`/api/players/${id}/trophies`),
  // Administration des donnees
  apiStatus: () => post('/api/admin/api-status'),
  importStandings: () => post('/api/admin/import/standings'),
  importSearch: (name, league) => post(`/api/admin/import/player-search?name=${encodeURIComponent(name)}&league=${league}`),
  importMatches: (id) => post(`/api/admin/import/players/${id}/matches`),
  importLeague: (league) => post(`/api/admin/import/leagues/${league}/players`),
  reloadDemo: () => post('/api/admin/demo'),
  teams: (league) => get(`/api/admin/teams?league=${league}`),
  importTeam: (id) => post(`/api/admin/import/teams/${id}`),
  compare: (idA, idB, position, seasons, filter = {}) => {
    const q = new URLSearchParams({ players: `${idA},${idB}` })
    if (position) q.set('position', position)
    if (seasons?.length) q.set('seasons', seasons.join(','))
    if (filter.competitions?.length) q.set('competition', filter.competitions.join(','))
    if (filter.stage) q.set('stage', filter.stage)
    if (filter.opponent) q.set('opponent', filter.opponent)
    if (filter.big?.length && filter.big.length < 3) q.set('big', filter.big.join(','))
    return get(`/api/compare?${q}`)
  },
}
