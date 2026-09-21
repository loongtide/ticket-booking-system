<template>
  <div class="my-events-page">
    <el-page-header @back="$router.push('/')" title="返回首页" />
    <h2 style="margin: 20px 0">我发布的活动</h2>

    <el-button type="primary" @click="$router.push('/organizer/create')" style="margin-bottom: 16px">
      + 发布新活动
    </el-button>

    <el-table :data="events" v-loading="loading">
      <el-table-column prop="title" label="活动标题" />
      <el-table-column prop="city" label="城市" width="100" />
      <el-table-column prop="venueName" label="场馆" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="eventStatusType(row.status)">{{ eventStatusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="200">
        <template #default="{ row }">
          <el-button v-if="row.status === 0 || row.status === 2" type="success" size="small"
            @click="handleOnShelf(row.id)">上架</el-button>
          <el-button v-if="row.status === 1" type="warning" size="small"
            @click="handleOffShelf(row.id)">下架</el-button>
          <el-button size="small" @click="$router.push(`/event/${row.id}`)">查看</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-empty v-if="events.length === 0 && !loading" description="还没有发布活动" />
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getMyEventsApi, onShelfEventApi, offShelfEventApi } from '@/api/event'
import { ElMessage } from 'element-plus'
import { eventStatusText, eventStatusType } from '@/utils/constants'

const events = ref<any[]>([])
const loading = ref(false)

onMounted(() => loadEvents())

async function loadEvents() {
  loading.value = true
  try {
    const res = await getMyEventsApi()
    events.value = res.data || []
  } catch (e) {
    console.error('加载我的活动失败', e)
  } finally {
    loading.value = false
  }
}

async function handleOnShelf(id: number) {
  try {
    await onShelfEventApi(id)
    ElMessage.success('已上架')
    loadEvents()
  } catch (e) {
    console.error('上架失败', e)
  }
}

async function handleOffShelf(id: number) {
  try {
    await offShelfEventApi(id)
    ElMessage.success('已下架')
    loadEvents()
  } catch (e) {
    console.error('下架失败', e)
  }
}
</script>

<style scoped>
.my-events-page {
  max-width: 1000px;
  margin: 20px auto;
  padding: 0 20px;
}
</style>
