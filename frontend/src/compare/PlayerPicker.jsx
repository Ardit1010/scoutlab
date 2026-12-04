import { useEffect, useRef, useState } from 'react'
import { api } from '../api.js'

/** Champ de recherche avec suggestions, pour choisir un joueur. */
export default function PlayerPicker({ color, player, onSelect, placeholder }) {
  const [query, setQuery] = useState('')
  const [results, setResults] = useState([])
  const [open, setOpen] = useState(false)
  const timer = useRef(null)

  useEffect(() => {
    clearTimeout(timer.current)
    if (query.trim().length < 2) {
      setResults([])
      return
    }
    timer.current = setTimeout(() => {
      api.searchPlayers(query).then(setResults).catch(() => setResults([]))
    }, 250)
    return () => clearTimeout(timer.current)
  }, [query])

  if (player && !open) {
    return (
      <button className="picked" style={{ borderColor: color }} onClick={() => setOpen(true)}>
        <Avatar player={player} color={color} />
        <span className="picked-text">
          <strong>{player.name}</strong>
          <small>{player.team?.name} · {player.position}{player.age ? ` · ${player.age} ans` : ''}</small>
        </span>
        <span className="picked-change">changer</span>
      </button>
    )
  }

  return (
    <div className="picker" style={{ borderColor: color }}>
      <input
        autoFocus={open}
        value={query}
        placeholder={placeholder}
        onChange={(e) => setQuery(e.target.value)}
        onBlur={() => setTimeout(() => player && setOpen(false), 200)}
      />
      {results.length > 0 && (
        <ul className="suggestions">
          {results.map((p) => (
            <li key={p.id}>
              <button
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => {
                  onSelect(p)
                  setQuery('')
                  setOpen(false)
                }}
              >
                <Avatar player={p} color={color} />
                <span>
                  <strong>{p.name}</strong> <small>{p.team?.name}</small>
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

export function Avatar({ player, color }) {
  if (player.photo) return <img className="avatar" src={player.photo} alt="" />
  const initials = player.name
    .split(/[\s.]+/)
    .filter(Boolean)
    .map((w) => w[0])
    .slice(0, 2)
    .join('')
  return (
    <span className="avatar" style={{ background: color }}>
      {initials}
    </span>
  )
}
