<template>
  <div class="home-page">
    <!-- 顶部导航 -->
    <el-header class="header">
      <div class="header-content">
        <h1 class="logo" @click="$router.push('/')">🎫 票秀 TicketShow</h1>
        <div class="nav-right">
          <template v-if="userStore.isLoggedIn()">
            <el-button v-if="userStore.isAdmin()" type="warning" @click="$router.push('/admin/events')">活动管理</el-button>
            <el-button v-if="userStore.isAdmin()" @click="$router.push('/organizer/create')">发布活动</el-button>
            <el-button @click="$router.push('/orders')">我的订单</el-button>
            <el-dropdown @command="handleCommand">
              <span class="user-info">{{ userStore.userInfo?.nickname || '用户' }}</span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                  <el-dropdown-item command="logout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <el-button type="primary" @click="$router.push('/login')">登录</el-button>
            <el-button @click="$router.push('/register')">注册</el-button>
          </template>
        </div>
      </div>
    </el-header>

    <!-- 搜索栏 -->
    <div class="search-section">
      <div class="search-content">
        <h2>发现精彩演出</h2>
        <el-input v-model="keyword" placeholder="搜索演出、艺人、场馆..." size="large" class="search-input"
          @keyup.enter="searchEvents">
          <template #append>
            <el-button @click="searchEvents">搜索</el-button>
          </template>
        </el-input>
      </div>
    </div>

    <!-- 活动列表 -->
    <div class="events-section">
      <div class="events-content">
        <el-row :gutter="20">
          <el-col :span="6" v-for="event in events" :key="event.id">
            <el-card class="event-card" @click="$router.push(`/event/${event.id}`)">
              <div class="event-poster">
                <img v-if="event.posterUrl" :src="event.posterUrl" :alt="event.title" class="poster-img" />
                <el-tag :type="eventStatusType(event.status)" class="status-tag">{{ eventStatusText(event.status) }}</el-tag>
              </div>
              <h3 class="event-title">{{ event.title }}</h3>
              <p class="event-info">{{ formatTime(event.saleStartTime) }}</p>
              <p class="event-info">{{ event.venueName }}</p>
              <p class="event-price">¥{{ event.minPrice }} 起</p>
            </el-card>
          </el-col>
        </el-row>
        <el-empty v-if="events.length === 0" description="暂无活动" />
        <div class="pagination" v-if="total > 0">
          <el-pagination v-model:current-page="page" v-model:page-size="pageSize" :total="total"
            :page-sizes="[8, 12, 20, 40]" layout="total, sizes, prev, pager, next, jumper"
            @current-change="loadEvents" @size-change="handleSizeChange" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { listEventsApi } from '@/api/event'
import { eventStatusText, eventStatusType, formatTime } from '@/utils/constants'

const router = useRouter()
const userStore = useUserStore()

const keyword = ref('')
const events = ref<any[]>([])
const page = ref(1)
const pageSize = ref(12)
const total = ref(0)

onMounted(() => {
  loadEvents()
  if (userStore.isLoggedIn() && !userStore.userInfo) {
    userStore.fetchUserInfo().catch(() => { /* 未登录时忽略 */ })
  }
})

async function loadEvents() {
  try {
    const res = await listEventsApi({ page: page.value, size: pageSize.value, keyword: keyword.value || undefined })
    events.value = res.data.records || []
    total.value = res.data.total || 0
  } catch (e) {
    console.error('加载活动列表失败', e)
  }
}

function searchEvents() {
  page.value = 1
  loadEvents()
}

function handleSizeChange() {
  page.value = 1
  loadEvents()
}



function handleCommand(cmd: string) {
  if (cmd === 'profile') router.push('/profile')
  else if (cmd === 'logout') {
    userStore.clearToken()
    router.push('/')
  }
}
</script>

<style scoped>
.header {
  background: #fff;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  z-index: 100;
}

.header-content {
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  justify-content: space-between;
  align-items: center;
  height: 60px;
}

.logo {
  font-size: 22px;
  cursor: pointer;
  color: #409eff;
}

.nav-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-info {
  cursor: pointer;
  color: #333;
}

.search-section {
  margin-top: 60px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  padding: 60px 20px;
}

.search-content {
  max-width: 600px;
  margin: 0 auto;
  text-align: center;
}

.search-content h2 {
  color: #fff;
  margin-bottom: 20px;
  font-size: 28px;
}

.search-input {
  width: 100%;
}

.events-section {
  max-width: 1200px;
  margin: 30px auto;
  padding: 0 20px;
}

.event-card {
  cursor: pointer;
  margin-bottom: 20px;
  transition: transform 0.2s;
}

.event-card:hover {
  transform: translateY(-4px);
}

.event-poster {
  height: 180px;
  background: linear-gradient(135deg, #f093fb 0%, #f5576c 100%);
  border-radius: 8px;
  margin-bottom: 12px;
  position: relative;
  overflow: hidden;
}

.poster-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.status-tag {
  position: absolute;
  top: 10px;
  right: 10px;
}

.event-title {
  font-size: 16px;
  margin-bottom: 8px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.event-info {
  color: #999;
  font-size: 13px;
  margin-bottom: 4px;
}

.event-price {
  color: #f56c6c;
  font-size: 18px;
  font-weight: bold;
  margin-top: 8px;
}

.pagination {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
