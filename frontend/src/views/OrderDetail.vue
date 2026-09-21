<template>
  <div class="order-detail-page">
    <el-page-header @back="$router.push('/orders')" title="返回订单列表" />

    <div v-if="order" class="detail-content">
      <el-card>
        <template #header>
          <div style="display: flex; justify-content: space-between; align-items: center">
            <h2>订单详情</h2>
            <div style="display: flex; align-items: center; gap: 12px">
              <el-tag v-if="order.status === 0 && countdown > 0" type="danger" size="large">
                剩余支付时间：{{ formatCountdown(countdown) }}
              </el-tag>
              <el-tag :type="orderStatusType(order.status)" size="large">{{ orderStatusText(order.status) }}</el-tag>
            </div>
          </div>
        </template>

        <el-descriptions :column="2" border>
          <el-descriptions-item label="订单号">{{ order.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ formatTimeFull(order.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="活动">{{ order.eventTitle }}</el-descriptions-item>
          <el-descriptions-item label="场次">{{ formatTimeFull(order.sessionStartTime) }}</el-descriptions-item>
        </el-descriptions>

        <h3 style="margin-top: 20px">票品信息</h3>
        <el-table :data="order.items" style="margin-top: 10px">
          <el-table-column prop="levelName" label="票档" />
          <el-table-column label="座位">
            <template #default="{ row }">
              <span v-if="row.rowNum && row.colNum">{{ row.rowNum }}排{{ row.colNum }}座</span>
              <span v-else style="color:#999">未选座</span>
            </template>
          </el-table-column>
          <el-table-column prop="price" label="单价">
            <template #default="{ row }">¥{{ row.price }}</template>
          </el-table-column>
          <el-table-column prop="viewerName" label="观演人" />
          <el-table-column prop="viewerIdNumber" label="身份证号" />
        </el-table>

        <div class="total-section">
          <span>合计：</span>
          <span class="total-amount">¥{{ order.totalAmount }}</span>
          <span style="color:#999;margin-left:12px">（{{ order.items?.length || 0 }} 张）</span>
        </div>

        <div class="action-section" v-if="order.status === 0 || order.status === 1">
          <el-button v-if="order.status === 0" type="primary" size="large" @click="showPayDialog = true">
            立即支付 ¥{{ order.totalAmount }}
          </el-button>
          <el-button v-if="order.status === 0" @click="handleCancel">取消订单</el-button>
          <el-button v-if="order.status === 1" type="warning" @click="handleRefund">申请退票</el-button>
        </div>
      </el-card>
    </div>

    <!-- 支付确认弹窗 -->
    <el-dialog v-model="showPayDialog" title="确认支付" width="400px" :close-on-click-modal="false">
      <div style="text-align: center; padding: 20px 0">
        <p style="font-size: 16px; margin-bottom: 16px">订单号：{{ order?.orderNo }}</p>
        <p style="font-size: 24px; color: #f56c6c; font-weight: bold; margin-bottom: 24px">
          ¥{{ order?.totalAmount }}
        </p>
        <p style="color: #666; margin-bottom: 8px">选择支付方式</p>
        <el-radio-group v-model="payMethod" size="large">
          <el-radio-button label="WECHAT">微信支付</el-radio-button>
          <el-radio-button label="ALIPAY">支付宝</el-radio-button>
        </el-radio-group>
      </div>
      <template #footer>
        <el-button @click="showPayDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmPay" :loading="payLoading">确认支付</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getOrderDetailApi, cancelOrderApi, refundOrderApi, fakePayApi } from '@/api/order'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderStatusText, orderStatusType, formatTimeFull, formatCountdown } from '@/utils/constants'

const route = useRoute()
const router = useRouter()
const order = ref<any>(null)
const showPayDialog = ref(false)
const payMethod = ref('WECHAT')
const payLoading = ref(false)
const countdown = ref(0) // 剩余秒数
let countdownTimer: any = null

onMounted(async () => {
  const id = route.params.id as string
  await loadOrder(id)
})

onUnmounted(() => {
  if (countdownTimer) clearInterval(countdownTimer)
})

async function loadOrder(id: string) {
  try {
    const res = await getOrderDetailApi(id)
    order.value = res.data
    startCountdown()
  } catch (e) {
    console.error('加载订单详情失败', e)
  }
}

function startCountdown() {
  if (countdownTimer) clearInterval(countdownTimer)
  if (order.value?.status !== 0 || !order.value?.expireTime) {
    countdown.value = 0
    return
  }
  const expireTime = new Date(order.value.expireTime).getTime()
  const updateCountdown = () => {
    const now = Date.now()
    const remaining = Math.max(0, Math.floor((expireTime - now) / 1000))
    countdown.value = remaining
    if (remaining <= 0) {
      clearInterval(countdownTimer!)
      // 刷新订单状态
      const id = route.params.id as string
      loadOrder(id)
    }
  }
  updateCountdown()
  countdownTimer = setInterval(updateCountdown, 1000)
}

async function confirmPay() {
  payLoading.value = true
  try {
    await fakePayApi(order.value.id)
    ElMessage.success('支付成功！')
    showPayDialog.value = false
    const id = route.params.id as string
    await loadOrder(id)
  } catch (e) {
    console.error('支付失败', e)
  } finally {
    payLoading.value = false
  }
}

async function handleCancel() {
  await ElMessageBox.confirm('确定取消此订单？')
  try {
    await cancelOrderApi(order.value.id)
    ElMessage.success('订单已取消')
    const id = route.params.id as string
    await loadOrder(id)
  } catch (e) {
    console.error('取消订单失败', e)
  }
}

async function handleRefund() {
  const { value: reason } = await ElMessageBox.prompt('请输入退票原因', '退票')
  try {
    await refundOrderApi(order.value.id, reason)
    ElMessage.success('退票申请已提交')
    const id = route.params.id as string
    await loadOrder(id)
  } catch (e) {
    console.error('退票申请失败', e)
  }
}
</script>

<style scoped>
.order-detail-page {
  max-width: 900px;
  margin: 20px auto;
  padding: 0 20px;
}

.total-section {
  text-align: right;
  margin-top: 16px;
  font-size: 16px;
}

.total-amount {
  color: #f56c6c;
  font-size: 24px;
  font-weight: bold;
}

.action-section {
  margin-top: 24px;
  text-align: center;
}
</style>
