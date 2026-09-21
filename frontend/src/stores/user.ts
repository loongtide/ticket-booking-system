import { defineStore } from 'pinia'
import { ref } from 'vue'
import { loginApi, registerApi, getUserInfoApi } from '@/api/user'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const userInfo = ref<any>(null)

  function setToken(t: string) {
    token.value = t
    localStorage.setItem('token', t)
  }

  function clearToken() {
    token.value = ''
    userInfo.value = null
    localStorage.removeItem('token')
  }

  async function login(phone: string, password: string) {
    const res = await loginApi({ phone, password })
    setToken(res.data.token)
    // 存储角色信息
    if (res.data.role !== undefined) {
      userInfo.value = { ...userInfo.value, role: res.data.role }
    }
    return res
  }

  async function register(data: any) {
    return await registerApi(data)
  }

  async function fetchUserInfo() {
    const res = await getUserInfoApi()
    userInfo.value = res.data
    return res
  }

  function isLoggedIn() {
    return !!token.value
  }

  function isAdmin() {
    return userInfo.value?.role === 0
  }

  return { token, userInfo, setToken, clearToken, login, register, fetchUserInfo, isLoggedIn, isAdmin }
})
