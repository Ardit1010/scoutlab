import { Chart as ChartJS, RadialLinearScale, PointElement, LineElement, Filler, Tooltip, Legend } from 'chart.js'
import { Radar } from 'react-chartjs-2'
import { COLORS, METRICS } from '../metrics.js'

ChartJS.register(RadialLinearScale, PointElement, LineElement, Filler, Tooltip, Legend)

/**
 * Radar sur une echelle relative : sur chaque axe, le meilleur des deux joueurs vaut 100.
 * Les vraies valeurs (par 90 min) s'affichent au survol.
 */
export default function RadarChart({ lines, names }) {
  const axes = METRICS.filter((m) => m.radar)
  const datasets = lines.map((line, i) => ({
    label: names[i],
    data: axes.map((m) => {
      const max = Math.max(...lines.map((l) => l.per90[m.key] || 0))
      return max === 0 ? 0 : Math.round((100 * (line.per90[m.key] || 0)) / max)
    }),
    raw: axes.map((m) => line.per90[m.key]),
    backgroundColor: COLORS[i] + '33',
    borderColor: COLORS[i],
    pointBackgroundColor: COLORS[i],
    borderWidth: 2,
  }))

  return (
    <div className="radar">
      <Radar
        data={{ labels: axes.map((m) => m.label), datasets }}
        options={{
          responsive: true,
          maintainAspectRatio: true,
          scales: {
            r: {
              min: 0,
              max: 100,
              ticks: { display: false, stepSize: 25 },
              grid: { color: '#ffffff1a' },
              angleLines: { color: '#ffffff1a' },
              pointLabels: { color: '#cbd5e1', font: { size: 11 } },
            },
          },
          plugins: {
            legend: { labels: { color: '#e2e8f0' } },
            tooltip: {
              callbacks: {
                label: (ctx) => `${ctx.dataset.label} : ${ctx.dataset.raw[ctx.dataIndex]} / 90 min`,
              },
            },
          },
        }}
      />
    </div>
  )
}
