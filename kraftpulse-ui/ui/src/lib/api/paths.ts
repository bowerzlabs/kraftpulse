// The dashboard is served by the host application, so everything here is derived from where the
// page was loaded from: scheme, host, port and context path never need to be configured.

const MARKER = '/kraft/pulse'
const at = location.pathname.indexOf(MARKER)

/** Context path the host app is served under, or '' when it runs at the root. */
export const contextPath = at > 0 ? location.pathname.slice(0, at) : ''

/** Where the dashboard itself lives, e.g. '/kraft/pulse' or '/myapp/kraft/pulse'. */
export const dashboardBase = `${contextPath}${MARKER}`

/** Base of the dashboard's JSON API. */
export const apiBase = `${dashboardBase}/api`

/** Path of the host app's home page. */
export const siteHref = `${contextPath}/`

/** Absolute URL of the host app's home page, for tooltips. */
export const siteUrl = `${location.origin}${siteHref}`