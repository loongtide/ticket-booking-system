<template>
  <div class="event-detail-page">
    <el-page-header @back="$router.back()" title="返回" />

    <div v-if="event" class="detail-content">
      <!-- 活动信息 -->
      <el-card class="info-card">
        <!-- 封面图 -->
        <div v-if="event.posterUrl" class="event-banner">
          <img :src="event.posterUrl" :alt="event.title" />
        </div>
        <div class="event-header">
          <div>
            <h1>{{ event.title }}</h1>
            <el-tag :type="event.status === 1 ? 'success' : 'info'">
              {{ eventStatusText(event.status) }}
            </el-tag>
          </div>
        </div>
        <el-descriptions :column="2" border style="margin-top: 20px">
          <el-descriptions-item label="演出时间">{{ formatTime(event.saleStartTime) }}</el-descriptions-item>
          <el-descriptions-item label="场馆">{{ event.venueName }}</el-descriptions-item>
          <el-descriptions-item label="城市">{{ event.city }}</el-descriptions-item>
          <el-descriptions-item label="分类">{{ categoryName(event.category) }}</el-descriptions-item>
        </el-descriptions>
        <p class="desc">{{ event.description }}</p>
      </el-card>

      <!-- 选择场次 -->
      <el-card class="session-card" v-if="event.sessions && event.sessions.length > 0">
        <h3>选择场次</h3>
        <el-radio-group v-model="selectedSessionId" style="margin-top: 12px" @change="onSessionChange">
          <el-radio-button v-for="s in event.sessions" :key="s.id" :value="s.id">
            {{ s.sessionName || formatTime(s.showTime) }}
          </el-radio-button>
        </el-radio-group>
      </el-card>

      <!-- 选择票档 -->
      <el-card class="ticket-card" v-if="ticketLevels.length > 0">
        <h3>选择票档</h3>
        <el-table :data="ticketLevels" style="margin-top: 12px" highlight-current-row @current-change="selectTicket">
          <el-table-column prop="levelName" label="票档" />
          <el-table-column prop="price" label="价格">
            <template #default="{ row }">¥{{ row.price }}</template>
          </el-table-column>
          <el-table-column prop="availableStock" label="余票">
            <template #default="{ row }">
              {{ row.availableStock > 0 ? `剩余 ${row.availableStock}` : '已售罄' }}
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <!-- 选座区域 -->
      <el-card class="seat-card" v-if="selectedTicket && seats.length > 0">
        <h3>选择座位 <span style="color:#999;font-size:13px;font-weight:normal">（{{ selectedTicket.levelName }} - {{ selectedTicket.area || '区域' }}）</span></h3>
        <div class="seat-legend">
          <span class="legend-item"><span class="seat-dot available"></span>可选</span>
          <span class="legend-item"><span class="seat-dot selected"></span>已选</span>
          <span class="legend-item"><span class="seat-dot locked"></span>锁定</span>
          <span class="legend-item"><span class="seat-dot sold"></span>已售</span>
        </div>
        <!-- 舞台 -->
        <div class="stage">舞 台</div>
        <!-- 座位网格 -->
        <div class="seat-grid">
          <div v-for="row in seatRows" :key="row.label" class="seat-row">
            <span class="row-label">{{ row.label }}</span>
            <div v-for="seat in row.seats" :key="seat.id"
              :class="['seat', seatClass(seat)]"
              :title="`${seat.area} ${seat.rowNum}排${seat.colNum}号`"
              @click="toggleSeat(seat)">
              {{ seat.colNum }}
            </div>
          </div>
        </div>
        <div v-if="selectedSeats.length > 0" class="selected-info">
          <p>已选 {{ selectedSeats.length }} 个座位：</p>
          <el-tag v-for="s in selectedSeats" :key="s.id" closable @close="toggleSeat(s)" style="margin: 2px">
            {{ s.rowNum }}排{{ s.colNum }}号
          </el-tag>
        </div>
      </el-card>

      <!-- 购买栏 -->
      <div v-if="selectedTicket && selectedSeats.length > 0" class="fixed-buy-bar">
        <div class="buy-bar-content">
          <span>已选 <b>{{ selectedSeats.length }}</b> 座 · 合计</span>
          <span class="total-price">¥{{ selectedTicket.price * selectedSeats.length }}</span>
          <el-button type="primary" size="large" @click="onClickBuy">确认下单</el-button>
        </div>
      </div>
    </div>

    <!-- 下单弹窗 -->
    <el-dialog v-model="showBuyDialog" title="确认订单" width="500px">
      <div v-if="selectedTicket">
        <p><b>活动：</b>{{ event?.title }}</p>
        <p><b>票档：</b>{{ selectedTicket.levelName }}</p>
        <p><b>座位：</b>{{ selectedSeats.map(s => `${s.rowNum}排${s.colNum}号`).join('、') }}</p>
        <p><b>数量：</b>{{ selectedSeats.length }} 张</p>
        <p><b>总价：</b><span style="color: #f56c6c; font-size: 20px">¥{{ selectedTicket.price * selectedSeats.length }}</span></p>
        <el-divider />
        <p>选择观演人（可多选）：</p>
        <el-checkbox-group v-model="selectedViewerIds">
          <el-checkbox v-for="v in viewers" :key="v.id" :value="v.id">{{ v.name }} ({{ v.idCard }})</el-checkbox>
        </el-checkbox-group>
        <p v-if="viewers.length === 0" style="color: #999">
          还没有观演人，<el-link type="primary" @click="$router.push('/profile')">去添加</el-link>
        </p>
      </div>
      <template #footer>
        <el-button @click="showBuyDialog = false">取消</el-button>
        <el-button type="primary" @click="handleCreateOrder" :loading="orderLoading">提交订单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getEventDetailApi, getSessionDetailApi, getSeatsByLevelApi } from '@/api/event'
import { createOrderApi } from '@/api/order'
import { listViewersApi } from '@/api/user'
import { ElMessage } from 'element-plus'
import { eventStatusText, categoryName, formatTime } from '@/utils/constants'

const route = useRoute()
const router = useRouter()
const event = ref<any>(null)
const ticketLevels = ref<any[]>([])
const selectedSessionId = ref<number>(0)
const selectedTicket = ref<any>(null)
const showBuyDialog = ref(false)
const selectedViewerIds = ref<number[]>([])
const viewers = ref<any[]>([])
const orderLoading = ref(false)

// 座位相关
const seats = ref<any[]>([])
const selectedSeats = ref<any[]>([])

onMounted(async () => {
  const id = Number(route.params.id)
  try {
    const res = await getEventDetailApi(id)
    event.value = res.data
    if (event.value.sessions && event.value.sessions.length > 0) {
      selectedSessionId.value = event.value.sessions[0].id
      onSessionChange(selectedSessionId.value)
    }
  } catch (e) {
    console.error('加载活动详情失败', e)
  }
  // 加载观演人（未登录时不请求，避免 401 被重定向到登录页）
  if (localStorage.getItem('token')) {
    try {
      const res = await listViewersApi()
      viewers.value = res.data || []
    } catch (e) {
      console.error('加载观演人列表失败', e)
    }
  }
})

function onClickBuy() {
  if (!localStorage.getItem('token')) {
    ElMessage.warning('请先登录后再下单')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  showBuyDialog.value = true
}

async function onSessionChange(sessionId: number) {
  try {
    const res = await getSessionDetailApi(sessionId)
    ticketLevels.value = res.data.ticketLevels || []
    selectedTicket.value = null
    seats.value = []
    selectedSeats.value = []
  } catch (e) {
    console.error('加载场次详情失败', e)
  }
}

async function selectTicket(row: any) {
  if (!row) return
  selectedTicket.value = row
  selectedSeats.value = []
  // 加载该票档的座位
  try {
    const res = await getSeatsByLevelApi(row.id)
    seats.value = res.data || []
  } catch (e) {
    console.error('加载座位失败', e)
    seats.value = []
  }
}

// 按行分组座位
const seatRows = computed(() => {
  const rowMap = new Map<string, any[]>()
  for (const seat of seats.value) {
    const key = seat.rowNum
    if (!rowMap.has(key)) rowMap.set(key, [])
    rowMap.get(key)!.push(seat)
  }
  return Array.from(rowMap.entries()).map(([label, seats]) => ({
    label,
    seats: seats.sort((a, b) => Number(a.colNum) - Number(b.colNum))
  })).sort((a, b) => a.label.localeCompare(b.label))
})

function seatClass(seat: any) {
  if (selectedSeats.value.some(s => s.id === seat.id)) return 'selected'
  if (seat.status === 1) return 'locked'
  if (seat.status === 2) return 'sold'
  return 'available'
}

function toggleSeat(seat: any) {
  if (seat.status === 1 || seat.status === 2) return // 锁定或已售不可选
  const idx = selectedSeats.value.findIndex(s => s.id === seat.id)
  if (idx >= 0) {
    selectedSeats.value.splice(idx, 1)
  } else {
    if (selectedSeats.value.length >= 6) {
      ElMessage.warning('最多选择6个座位')
      return
    }
    selectedSeats.value.push(seat)
  }
}

async function handleCreateOrder() {
  if (selectedViewerIds.value.length === 0) {
    ElMessage.warning('请选择至少一位观演人')
    return
  }
  orderLoading.value = true
  try {
    const selectedViewers = viewers.value.filter(v => selectedViewerIds.value.includes(v.id))
    // 每个座位对应一个观演人
    const items = selectedSeats.value.map((seat, idx) => ({
      ticketLevelId: selectedTicket.value.id,
      seatId: seat.id,
      viewerName: selectedViewers[idx]?.name || selectedViewers[0]?.name,
      viewerIdNumber: selectedViewers[idx]?.idCard || selectedViewers[0]?.idCard
    }))
    
    const res = await createOrderApi({
      eventId: event.value.id,
      sessionId: selectedSessionId.value,
      requestId: crypto.randomUUID(),
      items
    })
    ElMessage.success('订单创建成功')
    showBuyDialog.value = false
    router.push(`/order/${res.data}`)
  } catch (e) {
    console.error('创建订单失败', e)
  } finally {
    orderLoading.value = false
  }
}
</script>

<style scoped>
.event-detail-page { max-width: 900px; margin: 20px auto; padding: 0 20px; }
.detail-content > * { margin-bottom: 20px; }

.event-banner {
  margin: -20px -20px 16px -20px;
  border-radius: 8px 8px 0 0;
  overflow: hidden;
  max-height: 300px;
}
.event-banner img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.event-header h1 { font-size: 24px; margin-bottom: 8px; }
.desc { margin-top: 16px; color: #666; line-height: 1.8; }

/* 座位图 */
.seat-legend { display: flex; gap: 16px; margin: 12px 0; font-size: 13px; color: #666; }
.legend-item { display: flex; align-items: center; gap: 4px; }
.seat-dot { width: 16px; height: 16px; border-radius: 3px; display: inline-block; }
.seat-dot.available { background: #e8f5e9; border: 1px solid #4caf50; }
.seat-dot.selected { background: #1976d2; border: 1px solid #0d47a1; }
.seat-dot.locked { background: #fff3e0; border: 1px solid #ff9800; }
.seat-dot.sold { background: #eee; border: 1px solid #bbb; }

.stage {
  background: linear-gradient(135deg, #667eea, #764ba2);
  color: #fff; text-align: center; padding: 8px;
  border-radius: 20px; margin: 16px auto; max-width: 300px;
  font-size: 16px; letter-spacing: 8px;
}

.seat-grid { margin-top: 16px; overflow-x: auto; }
.seat-row { display: flex; align-items: center; gap: 4px; margin-bottom: 4px; }
.row-label { width: 24px; text-align: center; font-size: 12px; color: #999; flex-shrink: 0; }

.seat {
  width: 28px; height: 28px; display: flex; align-items: center; justify-content: center;
  border-radius: 4px; font-size: 10px; cursor: pointer; transition: all 0.15s;
  user-select: none; flex-shrink: 0;
}
.seat.available { background: #e8f5e9; border: 1px solid #4caf50; color: #2e7d32; }
.seat.available:hover { background: #c8e6c9; transform: scale(1.1); }
.seat.selected { background: #1976d2; border: 1px solid #0d47a1; color: #fff; }
.seat.locked { background: #fff3e0; border: 1px solid #ff9800; color: #e65100; cursor: not-allowed; }
.seat.sold { background: #eee; border: 1px solid #bbb; color: #999; cursor: not-allowed; }

.selected-info { margin-top: 16px; padding: 12px; background: #f5f5f5; border-radius: 8px; }
.selected-info p { margin-bottom: 8px; font-weight: 500; }

/* 底部购买栏 */
.fixed-buy-bar {
  position: fixed; bottom: 0; left: 0; right: 0;
  background: #fff; box-shadow: 0 -2px 8px rgba(0,0,0,0.1);
  padding: 12px 20px; z-index: 100;
}
.buy-bar-content {
  max-width: 900px; margin: 0 auto;
  display: flex; align-items: center; justify-content: flex-end; gap: 20px;
}
.total-price { color: #f56c6c; font-size: 24px; font-weight: bold; }

.buy-section { display: flex; align-items: center; gap: 20px; justify-content: flex-end; }
</style>
