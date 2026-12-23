export const enc = encodeURIComponent

export const ms = (n: number) => (n >= 1000 ? `${(n / 1000).toFixed(2)} s` : `${Math.round(n * 100) / 100} ms`)

export const ago = (iso: string | null | undefined) => {
    if (!iso) return '-'
    const s = Math.max(0, Math.round((Date.now() - new Date(iso).getTime()) / 1000))
    if (s < 60) return `${s}s ago`
    if (s < 3600) return `${Math.floor(s / 60)}m ago`
    if (s < 86400) return `${Math.floor(s / 3600)}h ago`
    return `${Math.floor(s / 86400)}d ago`
}

export const methodCls = (m: string) =>
    m === 'DELETE' ? 'bg-red-950/70 text-red-400'
        : m === 'POST' ? 'bg-blue-950/70 text-blue-400'
            : m === 'PUT' || m === 'PATCH' ? 'bg-amber-950/70 text-amber-400'
                : 'bg-emerald-950/70 text-brand-text'

export const statusCls = (code: number | null) => {
    const s = code ?? 200
    return s >= 500 ? 'border-red-800/60 bg-red-950/60 text-red-400'
        : s >= 400 ? 'border-yellow-800/60 bg-yellow-950/60 text-yellow-400'
            : 'border-neutral-700 bg-neutral-900 text-text-main'
}

// Shared row/grid styles
export const selectCls = 'kp-input appearance-none pr-8'