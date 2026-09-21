<template>
  <div class="profile-page">
    <el-page-header @back="$router.push('/')" title="返回首页" />
    <h2 style="margin: 20px 0">个人中心</h2>

    <el-row :gutter="20">
      <!-- 个人信息 -->
      <el-col :span="12">
        <el-card>
          <template #header><h3>个人信息</h3></template>
          <el-form :model="userForm" label-width="80px">
            <el-form-item label="昵称">
              <el-input v-model="userForm.nickname" />
            </el-form-item>
            <el-form-item label="手机号">
              <el-input v-model="userForm.phone" disabled />
            </el-form-item>
            <el-form-item label="头像URL">
              <el-input v-model="userForm.avatar" placeholder="头像链接" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="handleUpdateInfo" :loading="infoLoading">保存修改</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>

      <!-- 观演人管理 -->
      <el-col :span="12">
        <el-card>
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center">
              <h3>观演人管理</h3>
              <el-button type="primary" size="small" @click="showViewerDialog = true">添加观演人</el-button>
            </div>
          </template>
          <el-table :data="viewers" v-loading="viewersLoading">
            <el-table-column prop="name" label="姓名" />
            <el-table-column prop="idCard" label="身份证号" />
            <el-table-column prop="phone" label="手机号" />
            <el-table-column label="操作" width="80">
              <template #default="{ row }">
                <el-button type="danger" link @click="handleDeleteViewer(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="viewers.length === 0 && !viewersLoading" description="暂无观演人" :image-size="60" />
        </el-card>
      </el-col>
    </el-row>

    <!-- 添加观演人弹窗 -->
    <el-dialog v-model="showViewerDialog" title="添加观演人" width="400px">
      <el-form :model="viewerForm" label-width="80px">
        <el-form-item label="姓名">
          <el-input v-model="viewerForm.name" placeholder="真实姓名" />
        </el-form-item>
        <el-form-item label="身份证号">
          <el-input v-model="viewerForm.idCard" placeholder="身份证号码" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="viewerForm.phone" placeholder="手机号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showViewerDialog = false">取消</el-button>
        <el-button type="primary" @click="handleAddViewer" :loading="viewerLoading">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { getUserInfoApi, updateUserInfoApi, addViewerApi, listViewersApi, deleteViewerApi } from '@/api/user'
import { ElMessage, ElMessageBox } from 'element-plus'

const userForm = reactive({ nickname: '', phone: '', avatar: '' })
const infoLoading = ref(false)
const viewers = ref<any[]>([])
const viewersLoading = ref(false)
const showViewerDialog = ref(false)
const viewerForm = reactive({ name: '', idCard: '', phone: '' })
const viewerLoading = ref(false)

onMounted(async () => {
  try {
    const res = await getUserInfoApi()
    Object.assign(userForm, res.data)
  } catch (e) {
    console.error('加载用户信息失败', e)
  }
  loadViewers()
})

async function loadViewers() {
  viewersLoading.value = true
  try {
    const res = await listViewersApi()
    viewers.value = res.data || []
  } catch (e) {
    console.error('加载观演人列表失败', e)
  } finally {
    viewersLoading.value = false
  }
}

async function handleUpdateInfo() {
  infoLoading.value = true
  try {
    await updateUserInfoApi({ nickname: userForm.nickname, avatar: userForm.avatar })
    ElMessage.success('修改成功')
  } catch (e) {
    console.error('修改个人信息失败', e)
  } finally {
    infoLoading.value = false
  }
}

async function handleAddViewer() {
  if (!viewerForm.name || !viewerForm.idCard) {
    ElMessage.warning('请填写完整信息')
    return
  }
  viewerLoading.value = true
  try {
    await addViewerApi({ ...viewerForm })
    ElMessage.success('添加成功')
    showViewerDialog.value = false
    viewerForm.name = ''
    viewerForm.idCard = ''
    viewerForm.phone = ''
    loadViewers()
  } catch (e) {
    console.error('添加观演人失败', e)
  } finally {
    viewerLoading.value = false
  }
}

async function handleDeleteViewer(id: number) {
  await ElMessageBox.confirm('确定删除此观演人？')
  try {
    await deleteViewerApi(id)
    ElMessage.success('已删除')
    loadViewers()
  } catch (e) {
    console.error('删除观演人失败', e)
  }
}
</script>

<style scoped>
.profile-page {
  max-width: 1000px;
  margin: 20px auto;
  padding: 0 20px;
}
</style>
