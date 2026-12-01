import { browseLocation } from './locations.js'
import { defaultKind } from './mock-data.js'

// Order and placement describe this design, not the media type or list contents.
// Keep More reachable when moving a destination into it; retired routes can redirect separately.
const destinations = [
  { id: 'browse', label: '浏览', icon: 'browse', placement: 'primary' },
  { id: 'history', label: '历史', icon: 'history', placement: 'primary' },
  { id: 'favorites', label: '收藏', icon: 'bookmark', placement: 'primary' },
  { id: 'more', label: '更多', icon: 'more', placement: 'primary' },
]

export const primaryDestinations = destinations.filter(({ placement }) => placement === 'primary')
export const moreDestinations = destinations.filter(({ id, placement }) => id !== 'more' && placement === 'more')
export const destinationById = (id) => destinations.find((destination) => destination.id === id)
export const startupDestinationId = primaryDestinations.find(({ id }) => id === 'browse')?.id ?? primaryDestinations[0]?.id ?? 'more'

export function destinationLocation(id, kind = defaultKind) {
  return id === 'browse' ? browseLocation(kind) : { name: id }
}
