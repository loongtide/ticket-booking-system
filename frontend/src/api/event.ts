import request from '@/utils/request'

export function listEventsApi(params: { page: number; size: number; keyword?: string; categoryId?: number; city?: string }) {
  return request.get('/event/list', { params })
}

export function getEventDetailApi(id: number) {
  return request.get(`/event/detail/${id}`)
}

export function getSessionDetailApi(sessionId: number) {
  return request.get(`/event/session/${sessionId}`)
}

export function createEventApi(data: any) {
  return request.post('/event/create', data)
}

export function addSessionApi(data: any) {
  return request.post('/event/session', data)
}

export function addTicketLevelApi(data: any) {
  return request.post('/event/ticket-level', data)
}

export function getSeatAreasApi() {
  return request.get('/event/seat-areas')
}

export function onShelfEventApi(id: number) {
  return request.put(`/event/${id}/on-shelf`)
}

export function offShelfEventApi(id: number) {
  return request.put(`/event/${id}/off-shelf`)
}

// ==================== 管理端接口 ====================

export function adminListEventsApi(params: { page: number; size: number; keyword?: string; status?: number }) {
  return request.get('/event/admin/list', { params })
}

export function adminUpdateEventApi(id: number, data: any) {
  return request.put(`/event/admin/${id}`, data)
}

export function adminDeleteEventApi(id: number) {
  return request.delete(`/event/admin/${id}`)
}

export function adminDeleteSessionApi(id: number) {
  return request.delete(`/event/admin/session/${id}`)
}

export function adminDeleteTicketLevelApi(id: number) {
  return request.delete(`/event/admin/ticket-level/${id}`)
}

export function adminGenerateSeatsApi(data: { sessionId: number; ticketLevelId: number; area: string; rows: number; cols: number }) {
  return request.post('/event/admin/generate-seats', data)
}

// ==================== 座位接口 ====================

export function getSeatsByLevelApi(ticketLevelId: number) {
  return request.get(`/event/seats/${ticketLevelId}`)
}
