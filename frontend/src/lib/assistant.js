/**
 * Cine Cinema Manager AI Assistant configuration.
 *
 * React communicates with the authenticated Spring Boot API.
 * It never connects directly to n8n.
 */
export const N8N_ASSISTANT_CONFIG = Object.freeze({
  statusLabel: 'Manager AI Assistant',
  endpoint: '/api/chatbot/message',
});

/**
 * Approved navigation actions.
 *
 * AI සහ n8n වලින් එන arbitrary URLs භාවිත නොකර,
 * frontend එකේ අපි define කරන safe routes පමණක් භාවිත කරයි.
 */
export const MANAGER_ACTIONS = Object.freeze({

  OPEN_DASHBOARD: {
    path: '/',
    label: 'Open Dashboard',
  },

  OPEN_MOVIES: {
    path: '/movies',
    label: 'Open Movies',
  },

  OPEN_SHOWTIMES: {
    path: '/showtimes',
    label: 'Open Showtimes',
  },

  OPEN_SEATS: {
    path: '/seats',
    label: 'Open Seat Overview',
  },

  OPEN_RESERVATIONS: {
    path: '/reservations',
    label: 'Open Reservations',
  },

  OPEN_PROFILE: {
    path: '/profile',
    label: 'Open Cinema Profile',
  },

});