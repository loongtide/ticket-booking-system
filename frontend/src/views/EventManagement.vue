<template>
  <div class="admin-page">
    <el-page-header @back="$router.push('/')" title="返回首页">
      <template #content><h2 style="margin:0">活动管理</h2></template>
    </el-page-header>

    <!-- 搜索栏 -->
    <el-card style="margin-top: 20px">
      <el-row :gutter="16" align="middle">
        <el-col :span="8">
          <el-input v-model="keyword" placeholder="搜索活动标题..." clearable @keyup.enter="loadEvents" @clear="loadEvents">
            <template #append><el-button @click="loadEvents">搜索</el-button></template>
          </el-input>
        </el-col>
        <el-col :span="5">
          <el-select v-model="statusFilter" placeholder="全部状态" clearable @change="loadEvents" style="width:100%">
            <el-option label="草稿" :value="0" />
            <el-option label="售票中" :value="1" />
            <el-option label="已下架" :value="2" />
            <el-option label="已结束" :value="3" />
          </el-select>
        </el-col>
        <el-col :span="4">
          <el-button type="primary" @click="$router.push('/organizer/create')">+ 发布活动</el-button>
        </el-col>
      </el-row>
    </el-card>

    <!-- 活动列表 -->
    <el-card style="margin-top: 16px">
      <el-table :data="events" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="活动标题" min-width="180" show-overflow-tooltip />
        <el-table-column prop="city" label="城市" width="80" />
        <el-table-column prop="venueName" label="场馆" width="150" show-overflow-tooltip />
        <el-table-column prop="category" label="分类" width="90">
          <template #default="{ row }">{{ categoryName(row.category) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="eventStatusType(row.status)">{{ eventStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="minPrice" label="最低价" width="90">
          <template #default="{ row }">
            <span v-if="row.minPrice">¥{{ row.minPrice }}</span>
            <span v-else style="color:#999">-</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="340" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="openEditDialog(row)">编辑</el-button>
            <el-button v-if="row.status === 0 || row.status === 2" type="success" size="small" @click="handleShelf(row, 1)">上架</el-button>
            <el-button v-if="row.status === 1" type="warning" size="small" @click="handleShelf(row, 2)">下架</el-button>
            <el-button type="primary" size="small" @click="openSessionDialog(row)">场次/票档</el-button>
            <el-popconfirm title="确定删除此活动？" @confirm="handleDelete(row.id)">
              <template #reference><el-button type="danger" size="small">删除</el-button></template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
      <div style="display:flex;justify-content:center;margin-top:16px">
        <el-pagination v-model:current-page="page" v-model:page-size="pageSize" :total="total"
          :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
          @current-change="loadEvents" @size-change="loadEvents" />
      </div>
    </el-card>

    <!-- 编辑活动弹窗 -->
    <el-dialog v-model="editDialogVisible" title="编辑活动" width="600px">
      <el-form :model="editForm" label-width="80px">
        <el-form-item label="标题"><el-input v-model="editForm.title" /></el-form-item>
        <el-form-item label="描述"><el-input v-model="editForm.description" type="textarea" :rows="3" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="editForm.category" style="width:100%">
            <el-option label="演唱会" :value="1" /><el-option label="话剧歌剧" :value="2" />
            <el-option label="音乐会" :value="3" /><el-option label="体育赛事" :value="4" />
            <el-option label="展览休闲" :value="5" />
          </el-select>
        </el-form-item>
        <el-form-item label="城市"><el-input v-model="editForm.city" /></el-form-item>
        <el-form-item label="场馆"><el-input v-model="editForm.venueName" /></el-form-item>
        <el-form-item label="图片URL"><el-input v-model="editForm.posterUrl" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleEditSave" :loading="saving">保存</el-button>
      </template>
    </el-dialog>

    <!-- 场次/票档管理弹窗 -->
    <el-dialog v-model="sessionDialogVisible" :title="`场次 & 票档管理 - ${currentEvent?.title}`" width="1050px">
      <div v-loading="sessionLoading">
        <div v-for="session in sessions" :key="session.id" class="session-block">
          <div class="session-header">
            <el-tag>{{ session.sessionName || `场次${session.id}` }}</el-tag>
            <span class="session-time">{{ formatTime(session.showTime) }} ~ {{ formatTime(session.showEndTime) }}</span>
            <div class="session-actions">
              <el-popconfirm title="删除此场次及所有票档？" @confirm="handleDeleteSession(session.id)">
                <template #reference><el-button type="danger" size="small">删除场次</el-button></template>
              </el-popconfirm>
            </div>
          </div>
          <!-- 票档列表 -->
          <el-table :data="session.ticketLevels" size="small" style="margin-top:8px">
            <el-table-column prop="levelName" label="票档名称" />
            <el-table-column prop="price" label="价格" width="100">
              <template #default="{ row }">¥{{ row.price }}</template>
            </el-table-column>
            <el-table-column prop="area" label="区域" width="100" />
            <el-table-column prop="totalStock" label="座位数" width="80" />
            <el-table-column prop="availableStock" label="可选座" width="70" />
            <el-table-column label="操作" width="160">
              <template #default="{ row }">
                <el-button type="success" size="small" link @click="openSeatGen(row)">生成座位</el-button>
                <el-popconfirm title="确定删除此票档？" @confirm="handleDeleteTicketLevel(row.id)">
                  <template #reference><el-button type="danger" size="small" link>删除</el-button></template>
                </el-popconfirm>
              </template>
            </el-table-column>
          </el-table>
          <!-- 添加票档 -->
          <el-row :gutter="8" style="margin-top:8px" align="middle">
            <el-col :span="5"><el-select v-model="newLevel.area" placeholder="选择区域" size="small" style="width:100%">
              <el-option v-for="a in seatAreas" :key="a" :label="a" :value="a" />
            </el-select></el-col>
            <el-col :span="4"><el-input v-model="newLevel.levelName" placeholder="票档名称" size="small" /></el-col>
            <el-col :span="4"><el-input-number v-model="newLevel.price" :min="0" :precision="2" size="small" controls-position="right" placeholder="价格" style="width:100%" /></el-col>
            <el-col :span="4"><el-input-number v-model="newLevel.seatCount" :min="1" size="small" controls-position="right" placeholder="座位数" style="width:100%" /></el-col>
            <el-col :span="4"><el-button type="success" size="small" @click="handleAddTicketLevel(session.id)">添加票档</el-button></el-col>
          </el-row>
        </div>
        <el-empty v-if="sessions.length === 0" description="暂无场次" />
        <!-- 添加场次 -->
        <el-divider />
        <el-row :gutter="8" align="middle">
          <el-col :span="6"><el-input v-model="newSession.sessionName" placeholder="场次名称" size="small" /></el-col>
          <el-col :span="6"><el-date-picker v-model="newSession.showTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="开始时间" size="small" style="width:100%" /></el-col>
          <el-col :span="6"><el-date-picker v-model="newSession.showEndTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="结束时间" size="small" style="width:100%" /></el-col>
          <el-col :span="4"><el-button type="primary" size="small" @click="handleAddSession">添加场次</el-button></el-col>
        </el-row>
      </div>
    </el-dialog>

    <!-- 座位生成弹窗 -->
    <el-dialog v-model="seatGenDialogVisible" title="生成座位" width="450px">
      <el-form :model="seatGenForm" label-width="80px">
        <el-form-item label="票档"><span>{{ seatGenForm.levelName }}</span></el-form-item>
        <el-form-item label="区域名称"><el-input v-model="seatGenForm.area" placeholder="如：内场VIP" /></el-form-item>
        <el-form-item label="行数"><el-input-number v-model="seatGenForm.rows" :min="1" :max="30" controls-position="right" style="width:100%" /></el-form-item>
        <el-form-item label="每行座位数"><el-input-number v-model="seatGenForm.cols" :min="1" :max="50" controls-position="right" style="width:100%" /></el-form-item>
        <el-alert :title="`将生成 ${seatGenForm.rows} × ${seatGenForm.cols} = ${seatGenForm.rows * seatGenForm.cols} 个座位，已有座位将被覆盖`" type="warning" :closable="false" />
      </el-form>
      <template #footer>
        <el-button @click="seatGenDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleGenerateSeats">确认生成</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  adminListEventsApi, adminUpdateEventApi, adminDeleteEventApi,
  adminDeleteSessionApi,
  adminDeleteTicketLevelApi,
  onShelfEventApi, offShelfEventApi,
  getEventDetailApi, addSessionApi, addTicketLevelApi,
  adminGenerateSeatsApi, getSeatAreasApi
} from '@/api/event'
import { eventStatusText, eventStatusType, categoryName, formatTime } from '@/utils/constants'

const loading = ref(false)
const saving = ref(false)
const events = ref<any[]>([])
const page = ref(1)
const pageSize = ref(10)
const total = ref(0)
const keyword = ref('')
const statusFilter = ref<number | undefined>(undefined)

// 编辑活动
const editDialogVisible = ref(false)
const editForm = reactive<any>({})

// 场次/票档管理
const sessionDialogVisible = ref(false)
const sessionLoading = ref(false)
const currentEvent = ref<any>(null)
const sessions = ref<any[]>([])
const newSession = reactive({ sessionName: '', showTime: '', showEndTime: '' })
const newLevel = reactive({ levelName: '', price: 0, area: '', seatCount: 100 })
const seatAreas = ref<string[]>([])

// 座位生成
const seatGenDialogVisible = ref(false)
const seatGenForm = reactive({ ticketLevelId: 0, sessionId: 0, area: '', rows: 10, cols: 10, levelName: '' })

onMounted(() => {
  loadEvents()
  loadSeatAreas()
})

async function loadSeatAreas() {
  try {
    const res = await getSeatAreasApi()
    seatAreas.value = res.data
  } catch (e) {
    console.error('加载区域列表失败', e)
    seatAreas.value = ['大厅一区', '大厅二区', '大厅三区', 'VIP区', '内场A区', '内场B区']
  }
}

async function loadEvents() {
  loading.value = true
  try {
    const res = await adminListEventsApi({
      page: page.value, size: pageSize.value,
      keyword: keyword.value || undefined,
      status: statusFilter.value
    })
    events.value = res.data.records || []
    total.value = res.data.total || 0
  } catch (e) {
    console.error('加载活动列表失败', e)
  } finally { loading.value = false }
}

function openEditDialog(row: any) {
  Object.assign(editForm, { id: row.id, title: row.title, description: row.description, category: row.category, city: row.city, venueName: row.venueName, posterUrl: row.posterUrl })
  editDialogVisible.value = true
}

async function handleEditSave() {
  saving.value = true
  try {
    await adminUpdateEventApi(editForm.id, editForm)
    ElMessage.success('修改成功')
    editDialogVisible.value = false
    loadEvents()
  } catch (e) {
    console.error('修改活动失败', e)
  } finally { saving.value = false }
}

async function handleShelf(row: any, status: number) {
  try {
    if (status === 1) await onShelfEventApi(row.id)
    else await offShelfEventApi(row.id)
    ElMessage.success(status === 1 ? '已上架' : '已下架')
    loadEvents()
  } catch (e) {
    console.error('上下架操作失败', e)
  }
}

async function handleDelete(id: number) {
  try {
    await adminDeleteEventApi(id)
    ElMessage.success('已删除')
    loadEvents()
  } catch (e) {
    console.error('删除活动失败', e)
  }
}

async function openSessionDialog(row: any) {
  currentEvent.value = row
  sessionDialogVisible.value = true
  await loadSessions(row.id)
}

async function loadSessions(eventId: number) {
  sessionLoading.value = true
  try {
    const detail = await getEventDetailApi(eventId)
    sessions.value = detail.data.sessions || []
  } catch (e) {
    console.error('加载场次信息失败', e)
  } finally { sessionLoading.value = false }
}

async function handleDeleteSession(sessionId: number) {
  try {
    await adminDeleteSessionApi(sessionId)
    ElMessage.success('场次已删除')
    loadSessions(currentEvent.value.id)
  } catch (e) {
    console.error('删除场次失败', e)
  }
}

async function handleDeleteTicketLevel(levelId: number) {
  try {
    await adminDeleteTicketLevelApi(levelId)
    ElMessage.success('票档已删除')
    loadSessions(currentEvent.value.id)
  } catch (e) {
    console.error('删除票档失败', e)
  }
}

async function handleAddSession() {
  if (!newSession.showTime) { ElMessage.warning('请填写开始时间'); return }
  try {
    await addSessionApi({ eventId: currentEvent.value.id, sessionName: newSession.sessionName, showTime: newSession.showTime, showEndTime: newSession.showEndTime })
    ElMessage.success('场次添加成功')
    newSession.sessionName = ''; newSession.showTime = ''; newSession.showEndTime = ''
    loadSessions(currentEvent.value.id)
  } catch (e) {
    console.error('添加场次失败', e)
  }
}

async function handleAddTicketLevel(sessionId: number) {
  if (!newLevel.area) { ElMessage.warning('请选择区域'); return }
  if (!newLevel.levelName) { ElMessage.warning('请填写票档名称'); return }
  try {
    await addTicketLevelApi({ sessionId, area: newLevel.area, levelName: newLevel.levelName, price: newLevel.price, seatCount: newLevel.seatCount })
    ElMessage.success('票档添加成功')
    newLevel.levelName = ''; newLevel.price = 0; newLevel.seatCount = 100
    loadSessions(currentEvent.value.id)
  } catch (e) {
    console.error('添加票档失败', e)
  }
}

function openSeatGen(row: any) {
  seatGenForm.ticketLevelId = row.id
  seatGenForm.sessionId = row.sessionId
  seatGenForm.levelName = row.levelName
  seatGenForm.area = row.levelName
  seatGenForm.rows = 10
  seatGenForm.cols = 10
  seatGenDialogVisible.value = true
}

async function handleGenerateSeats() {
  try {
    await adminGenerateSeatsApi({
      sessionId: seatGenForm.sessionId,
      ticketLevelId: seatGenForm.ticketLevelId,
      area: seatGenForm.area,
      rows: seatGenForm.rows,
      cols: seatGenForm.cols
    })
    ElMessage.success(`座位生成成功：${seatGenForm.rows * seatGenForm.cols} 个`)
    seatGenDialogVisible.value = false
  } catch (e) {
    console.error('生成座位失败', e)
  }
}
</script>

<style scoped>
.admin-page { max-width: 1200px; margin: 20px auto; padding: 0 20px; }
.session-block { background: #f9f9f9; border-radius: 8px; padding: 16px; margin-bottom: 16px; }
.session-header { display: flex; align-items: center; gap: 12px; margin-bottom: 8px; }
.session-time { color: #666; font-size: 13px; flex: 1; }
.session-actions { display: flex; gap: 8px; }
</style>
