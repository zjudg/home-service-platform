<template>
  <div class="app-container decoration-page">
    <main
      v-loading="loading"
      class="decoration-editor"
    >
      <h3>客服设置</h3>

      <el-form label-width="110px">
        <el-form-item label="客服电话">
          <el-input
            v-model="customer.servicePhone"
            placeholder="如 400-000-0000"
            maxlength="32"
          />
        </el-form-item>

        <el-form-item label="服务时间">
          <el-input
            v-model="customer.serviceHours"
            placeholder="如 工作日 9:00 - 21:00"
            maxlength="64"
          />
        </el-form-item>

        <el-form-item label="客服微信二维码">
          <MaterialImageField
            v-model="customer.serviceQrCode"
            :limit="1"
            :file-size="2"
            :is-show-tip="false"
          />
          <div class="decoration-tip">
            上传客服微信二维码后，用户可在小程序客服页面查看并识别。
          </div>
        </el-form-item>
      </el-form>

      <p class="decoration-tip">
        修改后小程序「我的 - 联系客服」立即生效。
      </p>

      <el-button
        type="primary"
        class="save-button"
        :loading="saving"
        @click="save"
      >
        保存设置
      </el-button>
    </main>
  </div>
</template>

<script setup name="ZjudgDecoration">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import MaterialImageField from '@/components/MaterialImageField'
import { getWebsiteSettings, saveWebsiteSettings } from '@/api/settings/website'

const loading = ref(false)
const saving = ref(false)

const customer = reactive({
  servicePhone: '',
  serviceHours: '',
  serviceQrCode: ''
})

async function loadCustomer () {
  const response = await getWebsiteSettings()
  const data = response.data || {}
  customer.servicePhone = data.servicePhone || ''
  customer.serviceHours = data.serviceHours || ''
  customer.serviceQrCode = data.serviceQrCode || ''
}

async function loadCustomerSettings () {
  loading.value = true
  try {
    await loadCustomer()
  } catch (e) {
    ElMessage.error(e?.message || '客服配置加载失败')
  } finally {
    loading.value = false
  }
}

async function saveCustomer () {
  // 专用网站设置接口只接收业务字段名；不可调用页面装修白名单接口。
  const response = await getWebsiteSettings()
  const current = response.data || {}
  await saveWebsiteSettings({
    ...current,
    servicePhone: customer.servicePhone,
    serviceHours: customer.serviceHours,
    serviceQrCode: customer.serviceQrCode
  })
}

async function save () {
  saving.value = true
  try {
    await saveCustomer()
    ElMessage.success('保存成功')
  } catch (e) {
    ElMessage.error(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(loadCustomerSettings)
</script>

<style scoped>
.decoration-editor { min-height: 650px; padding: 0 30px; position: relative; }
.decoration-editor h3 { font-weight: 500; border-left: 3px solid #405dff; padding-left: 10px; }
.decoration-tip { max-width: 760px; margin: 8px 0 0; color: var(--el-text-color-secondary); font-size: 13px; line-height: 1.6; }
.save-button { margin-top: 20px; }
.decoration-editor :deep(.el-input) { max-width: 360px; }
</style>
