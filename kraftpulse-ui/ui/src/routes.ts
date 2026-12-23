import Dashboard from './lib/pages/Dashboard.svelte'
import RequestDetails from './lib/pages/inbound-requests/RequestDetails.svelte'
import Requests from './lib/pages/inbound-requests/Requests.svelte'
import OutboundDetails from './lib/pages/outbound-requests/OutboundDetails.svelte'
import OutboundRequests from './lib/pages/outbound-requests/Outbound.svelte'
import ExceptionsPage from './lib/pages/exceptions/Exceptions.svelte'
import ExceptionDetails from './lib/pages/exceptions/ExceptionDetails.svelte'
import QueriesPage from './lib/pages/queries/queries.svelte'
import QueryDetails from './lib/pages/queries/QueryDetails.svelte'
import ScheduledTasksPage from './lib/pages/scheduled/SheduledTasks.svelte'
import ScheduledTaskDetails from './lib/pages/scheduled/ScheduledTaskDetails.svelte'
import NotFound from './lib/pages/NotFound.svelte'

export const routes = {
    '/': Dashboard,

    // requests
    '/requests': Requests,
    '/requests/:traceId': RequestDetails,

    // outbound-requests
    '/outbound': OutboundRequests,
    '/outbound/:id': OutboundDetails,

    // exceptions
    '/exceptions': ExceptionsPage,
    '/exceptions/:id': ExceptionDetails,

    // queries
    '/queries' : QueriesPage,
    '/queries/:id': QueryDetails,

    // scheduled tasks
    '/scheduled': ScheduledTasksPage,
    '/scheduled/:id': ScheduledTaskDetails,

    '*': NotFound
}