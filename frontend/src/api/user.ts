import request from '@/utils/request'

export function loginApi(data: { phone: string; password: string }) {
  return request.post('/user/login', data)
}

export function registerApi(data: { nickname: string; phone: string; password: string }) {
  return request.post('/user/register', data)
}

export function getUserInfoApi() {
  return request.get('/user/info')
}

export function updateUserInfoApi(data: any) {
  return request.put('/user/info', data)
}

export function addViewerApi(data: { name: string; idCard: string; phone: string }) {
  return request.post('/user/viewer', data)
}

export function listViewersApi() {
  return request.get('/user/viewer/list')
}

export function deleteViewerApi(id: number) {
  return request.delete(`/user/viewer/${id}`)
}
