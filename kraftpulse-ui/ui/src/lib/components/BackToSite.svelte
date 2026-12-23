<script lang="ts">
    import { ArrowLeft } from 'lucide-svelte'
    import { siteHref, siteUrl } from '../api/paths'

    export let label = 'Back to site'
</script>

<!-- A plain link, so it leaves the hash-routed dashboard and loads the host app's home page -->
<a
    href={siteHref}
    title={siteUrl}
    class="inline-flex h-8 items-center gap-1.5 rounded-sm px-2 text-sm font-medium text-text-muted transition-colors hover:bg-bg-hover hover:text-text-strong"
>
    <ArrowLeft class="h-4 w-4" />{label}
</a>