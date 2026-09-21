import request from '@/utils/request'

export function createOrderApi(data: {
  eventId: number
  sessionId: number
  items: { ticketLevelId: number; quantity: number; viewerName: string; viewerIdNumber: string }[]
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

export function createPaymentApi(orderId: string, payChannel: string) {
  return request.post('/pay/create', { orderId, payChannel })
}

export function simulatePayApi(payNo: string) {
  return request.post('/pay/simulate', { orderNo: payNo, amount: 0, payChannel: 2 })
}
