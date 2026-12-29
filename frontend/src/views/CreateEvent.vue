<template>
  <div class="create-event-page">
    <el-page-header @back="$router.push('/')" title="返回首页" />
    <h2 style="margin: 20px 0">发布演出活动</h2>

    <el-card>
      <el-form :model="form" label-width="100px">
        <el-divider content-position="left">基本信息</el-divider>
        <el-form-item label="活动标题" required>
          <el-input v-model="form.title" placeholder="如：周杰伦2026巡回演唱会" />
        </el-form-item>
        <el-form-item label="活动描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="活动简介..." />
        </el-form-item>
        <el-form-item label="活动分类">
          <el-select v-model="form.categoryId" placeholder="选择分类">
            <el-option label="演唱会" :value="1" />
            <el-option label="话剧歌剧" :value="2" />
            <el-option label="音乐会" :value="3" />
            <el-option label="体育赛事" :value="4" />
            <el-option label="展览休闲" :value="5" />
          </el-select>
        </el-form-item>
        <el-form-item label="城市" required>
          <el-input v-model="form.city" placeholder="如：北京" />
        </el-form-item>
        <el-form-item label="场馆" required>
          <el-input v-model="form.venueName" placeholder="如：国家体育场（鸟巢）" />
        </el-form-item>
        <el-form-item label="活动主图">
          <el-input v-model="form.posterUrl" placeholder="图片URL（可选）" />
        </el-form-item>

        <el-divider content-position="left">场次设置</el-divider>
        <div v-for="(session, index) in form.sessions" :key="index" class="session-item">
          <el-row :gutter="10">
            <el-col :span="7">
              <el-form-item :label="`场次${index + 1} 开始`">
                <el-date-picker v-model="session.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="开始时间"
                  style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="7">
              <el-form-item label="结束时间">
                <el-date-picker v-model="session.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="结束时间"
                  style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="2">
              <el-button type="danger" link @click="form.sessions.splice(index, 1)" style="margin-top: 30px">
                删除
              </el-button>
            </el-col>
          </el-row>
        </div>
        <el-button type="dashed" style="width: 100%; margin-bottom: 20px" @click="addSession">
          + 添加场次
        </el-button>

        <el-divider content-position="left">票档设置</el-divider>
        <div v-for="(level, index) in form.ticketLevels" :key="index" class="ticket-item">
          <el-row :gutter="12" align="middle">
            <el-col :span="6">
              <el-form-item :label="`票档${index + 1}`" label-width="60px">
                <el-select v-model="level.area" placeholder="选择区域" style="width: 100%">
                  <el-option v-for="area in seatAreas" :key="area" :label="area" :value="area" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="票档名" label-width="60px">
                <el-input v-model="level.levelName" placeholder="如：普通票" />
              </el-form-item>
            </el-col>
            <el-col :span="5">
              <el-form-item label="价格" label-width="50px">
                <el-input-number v-model="level.price" :min="0" :precision="2" controls-position="right" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="5">
              <el-form-item label="座位数" label-width="60px">
                <el-input-number v-model="level.seatCount" :min="1" controls-position="right" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="2">
              <el-button type="danger" link @click="form.ticketLevels.splice(index, 1)" style="margin-top: 4px">
                删除
              </el-button>
            </el-col>
          </el-row>
        </div>
        <el-button type="dashed" style="width: 100%; margin-bottom: 20px" @click="addTicketLevel">
          + 添加票档
        </el-button>

        <el-form-item>
          <el-button type="primary" size="large" @click="handleSubmit" :loading="loading">保存为草稿</el-button>
          <el-button type="success" size="large" @click="handleSaveAndShelf" :loading="loading">保存并上架</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { createEventApi, addSessionApi, addTicketLevelApi, onShelfEventApi, getSeatAreasApi } from '@/api/event'
import { ElMessage } from 'element-plus'

const router = useRouter()
const loading = ref(false)

const form = reactive({
  title: '',
  description: '',
  categoryId: 1,
  city: '',
  venueName: '',
  posterUrl: '',
  sessions: [{ startTime: '', endTime: '' }] as any[],
  ticketLevels: [{ area: '', levelName: '', price: 0, seatCount: 100 }] as any[]
})

const seatAreas = ref<string[]>([])

function addSession() {
  form.sessions.push({ startTime: '', endTime: '' })
}
function addTicketLevel() {
  form.ticketLevels.push({ area: '', levelName: '', price: 0, seatCount: 100 })
}

// 加载固定区域列表
async function loadSeatAreas() {
  try {
    const res = await getSeatAreasApi()
    seatAreas.value = res.data
  } catch (e) {
    console.error('加载区域列表失败', e)
    seatAreas.value = ['大厅一区', '大厅二区', '大厅三区', 'VIP区', '内场A区', '内场B区']
  }
}
loadSeatAreas()

async function handleSubmit(): Promise<number | null> {
  if (!form.title || !form.city || !form.venueName) {
    ElMessage.warning('请填写必要信息')
    return null
  }
  loading.value = true
  try {
    const res = await createEventApi({
      title: form.title,
      description: form.description,
      category: form.categoryId,
      city: form.city,
      venueName: form.venueName,
      posterUrl: form.posterUrl
    })
    const eventId = res.data
    // 添加场次，获取第一个场次ID
    let firstSessionId = 0
    for (const s of form.sessions) {
      if (s.startTime) {
        const sessionRes = await addSessionApi({ eventId, showTime: s.startTime, showEndTime: s.endTime })
        if (firstSessionId === 0) {
          firstSessionId = sessionRes.data
        }
      }
    }
    // 添加票档（关联第一个场次）
    for (const l of form.ticketLevels) {
      if (l.area) {
        await addTicketLevelApi({
          sessionId: firstSessionId,
          area: l.area,
          levelName: l.levelName || l.area,
          price: l.price,
          seatCount: l.seatCount
        })
      }
    }
    ElMessage.success('保存成功')
    return eventId
  } catch (e) {
    console.error('保存活动失败', e)
    return null
  } finally {
    loading.value = false
  }
}

async function handleSaveAndShelf() {
  const eventId = await handleSubmit()
  if (eventId) {
    try {
      await onShelfEventApi(eventId)
      ElMessage.success('活动已上架')
      router.push('/')
    } catch (e) {
      console.error('上架活动失败', e)
    }
  }
}
</script>

<style scoped>
.create-event-page {
  max-width: 900px;
  margin: 20px auto;
  padding: 0 20px;
}

.session-item, .ticket-item {
  background: #fafafa;
  padding: 10px 16px;
  border-radius: 8px;
  margin-bottom: 10px;
}
</style>
