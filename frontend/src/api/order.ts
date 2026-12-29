import request from '@/utils/request'

export function createOrderApi(data: {
  eventId: number
  sessionId: number
  requestId: string
  items: { ticketLevelId: number; seatId: number; viewerName: string; viewerIdNumber: string }[]
}) {
  return request.post('/order/create', data)
}

export function listMyOrdersApi(params?: { status?: number }) {
  return request.get('/order/list', { params })
}

export function getOrderDetailApi(id: string) {
  return request.get(`/order/${id}`)
}

export function cancelOrderApi(id: string) {
  return request.put(`/order/${id}/cancel`)
}

export function refundOrderApi(id: string, reason: string) {
  return request.post(`/order/${id}/refund?reason=${encodeURIComponent(reason)}`)
}

export function fakePayApi(id: string) {
  return request.post(`/order/${id}/fake-pay`)
}

export function createPaymentApi(orderNo: string, amount: number, payChannel: number) {
  return request.post('/pay/create', { orderNo, amount, payChannel })
}

export function simulatePayApi(orderNo: string) {
  return request.post('/pay/simulate', { orderNo })
}
