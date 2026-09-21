<template>
  <div class="my-orders-page">
    <el-page-header @back="$router.push('/')" title="返回首页" />
    <h2 style="margin: 20px 0">我的订单</h2>

    <el-tabs v-model="activeTab" @tab-change="loadOrders">
      <el-tab-pane label="全部" name="all" />
      <el-tab-pane label="待支付" :name="0" />
      <el-tab-pane label="已支付" :name="1" />
      <el-tab-pane label="已退票" :name="3" />
      <el-tab-pane label="已取消" :name="4" />
    </el-tabs>

    <el-table :data="orders" v-loading="loading">
      <el-table-column prop="orderNo" label="订单号" width="200" />
      <el-table-column prop="eventTitle" label="活动" />
      <el-table-column prop="totalAmount" label="金额">
        <template #default="{ row }">¥{{ row.totalAmount }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态">
        <template #default="{ row }">
          <el-tag :type="orderStatusType(row.status)">{{ orderStatusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="180">
        <template #default="{ row }">{{ formatTimeFull(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="200">
        <template #default="{ row }">
          <el-button size="small" @click="$router.push(`/order/${row.id}`)">详情</el-button>
          <el-button v-if="row.status === 0" type="primary" size="small"
            @click="goPay(row)">支付</el-button>
          <el-button v-if="row.status === 0" type="danger" size="small"
            @click="handleCancel(row.id)">取消</el-button>
          <el-button v-if="row.status === 1" type="warning" size="small"
            @click="handleRefund(row.id)">退票</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-empty v-if="orders.length === 0 && !loading" description="暂无订单" />
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { listMyOrdersApi, cancelOrderApi, refundOrderApi, fakePayApi } from '@/api/order'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderStatusText, orderStatusType, formatTimeFull } from '@/utils/constants'

const activeTab = ref<string | number>('all')
const orders = ref<any[]>([])
const loading = ref(false)

onMounted(() => loadOrders())

async function loadOrders() {
  loading.value = true
  try {
    const params: any = {}
    if (activeTab.value !== 'all') {
      params.status = activeTab.value
    }
    const res = await listMyOrdersApi(params)
    orders.value = res.data || []
  } catch (e) {
    console.error('加载订单列表失败', e)
  } finally {
    loading.value = false
  }
}

async function handleCancel(id: string) {
  await ElMessageBox.confirm('确定取消此订单？', '提示')
  try {
    await cancelOrderApi(id)
    ElMessage.success('订单已取消')
    loadOrders()
  } catch (e) {
    console.error('取消订单失败', e)
  }
}

async function handleRefund(id: string) {
  const { value: reason } = await ElMessageBox.prompt('请输入退票原因', '退票', {
    confirmButtonText: '确定',
    cancelButtonText: '取消'
  })
  try {
    await refundOrderApi(id, reason)
    ElMessage.success('退票申请已提交')
    loadOrders()
  } catch (e) {
    console.error('退票申请失败', e)
  }
}

async function goPay(row: any) {
  try {
    await fakePayApi(row.id)
    ElMessage.success('支付成功！')
    loadOrders()
  } catch (e: any) {
    console.error('支付失败', e)
  }
}
</script>

<style scoped>
.my-orders-page {
  max-width: 1000px;
  margin: 20px auto;
  padding: 0 20px;
}
</style>
