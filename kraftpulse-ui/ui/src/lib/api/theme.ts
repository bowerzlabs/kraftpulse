// Chart colours for scripts. SVG attributes can't read CSS variables reliably, so charts import these.
// Keep them in sync with --chart-neutral, --chart-orange, --success, --danger and --warning in app.css.
export const chart = {
    neutral: '#8e8e98',
    amber: '#f59e0b',
    red: '#ef4444',
    orange: '#f97316',
    green: '#22c55e'
} as const