<template>
  <div class="app-container sms-settings">
    <el-card shadow="never">
      <template #header>
        <PageHeader
          title="短信设置"
          hint="配置短信通道和短信发送记录"
        />
      </template>

      <NoticePanel>
        <div>* 配置阿里云 AccessKey、签名和服务端点；短信模板统一在“模板管理”中维护。</div>
        <div>* 短信通道只能开启一个，选择一个启用后，其他通道会自动关闭。</div>
        <div>* 登录、注册验证码模板请在“模板管理”中分别配置，并选择“验证码”作为模板变量内容。</div>
        <div>* 预约、支付和验证码通知统一在“模板管理”中维护。</div>
      </NoticePanel>

      <el-tabs v-model="activeTab">
        <el-tab-pane
          label="短信配置"
          name="config"
        >
          <SmsChannelTable
            :rows="channelRows"
            :loading="loading"
            @config="openConfig"
          />
        </el-tab-pane>
        <el-tab-pane
          label="模板管理"
          name="templates"
        >
          <SmsTemplateTable
            :rows="templateRows"
            :event-options="templateOptions.events"
            :recipient-options="templateOptions.recipients"
            :loading="templateLoading"
            @add="openTemplateDialog()"
            @edit="openTemplateDialog"
            @remove="removeTemplate"
            @manage-options="openOptionsDialog"
          />
        </el-tab-pane>
        <el-tab-pane
          label="发送记录"
          name="records"
        >
          <SmsRecordTable
            :query="recordQuery"
            :rows="filteredRecords"
            @query="queryRecords"
            @reset="resetRecordQuery"
            @view="viewRecord"
          />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <SmsConfigDialog
      v-model="dialogVisible"
      :form="smsForm"
      :templates="templateRows"
      :saving="saving"
      :test-saving="testSaving"
    @save="saveConfig"
    @validate="validateConfig"
    @test="testConfig"
    />
    <SmsRecordDialog
      v-model="recordDialogVisible"
      :record="currentRecord"
    />
    <SmsTemplateDialog
      v-model="templateDialogVisible"
      :form="templateForm"
      :saving="templateSaving"
      :event-options="templateOptions.events"
      :recipient-options="templateOptions.recipients"
      @save="saveTemplate"
    />
    <SmsTemplateOptionsDialog
      v-model="optionsDialogVisible"
      :event-options="templateOptions.events"
      :recipient-options="templateOptions.recipients"
      :saving="optionSaving"
      @add="createTemplateOption"
      @remove="removeTemplateOption"
    />
  </div>
</template>

<script setup name="SmsSettings">
import { ElMessageBox } from 'element-plus'
import { listConfig, saveConfig as savePageConfig, testSms, validateSms, listSmsTemplates, listSmsTemplateOptions, createSmsTemplateOption, deleteSmsTemplateOption, createSmsTemplate, updateSmsTemplate, deleteSmsTemplate } from '@/api/settings/sms'
import NoticePanel from '@/components/Settings/NoticePanel'
import PageHeader from '@/components/Settings/PageHeader'
import SmsChannelTable from './components/SmsChannelTable'
import SmsConfigDialog from './components/SmsConfigDialog'
import SmsRecordDialog from './components/SmsRecordDialog'
import SmsRecordTable from './components/SmsRecordTable'
import SmsTemplateTable from './components/SmsTemplateTable'
import SmsTemplateDialog from './components/SmsTemplateDialog'
import SmsTemplateOptionsDialog from './components/SmsTemplateOptionsDialog'

const { proxy } = getCurrentInstance()

const activeTab = ref('config')
const loading = ref(false)
const saving = ref(false)
const testSaving = ref(false)
const dialogVisible = ref(false)
const recordDialogVisible = ref(false)
const templateDialogVisible = ref(false)
const templateLoading = ref(false)
const templateSaving = ref(false)
const currentRecord = ref(null)
const configRecords = ref({})
const templateRows = ref([])
const templateOptions = ref({ events: [], recipients: [] })
const optionsDialogVisible = ref(false)
const optionSaving = ref(false)

const templateForm = reactive({
  id: '',
  name: '',
  templateCode: '',
  event: '',
  recipient: '',
  variableRows: [],
  enabled: true
})

const smsForm = reactive({
  appKey: '',
  secretKey: '',
  signName: '',
  endpoint: 'dysmsapi.aliyuncs.com',
  orderAdminMobiles: '',
  status: '1'
})

const recordQuery = reactive({
  title: '',
  mobile: '',
  status: '',
  dateRange: []
})

const smsSettings = [
  {
    key: 'sms.aliyun.appKey',
    field: 'appKey',
    label: 'APP_KEY',
    tip: '阿里云短信 APP_KEY'
  },
  {
    key: 'sms.aliyun.signName',
    field: 'signName',
    label: '短信签名名称',
    tip: '阿里云短信控制台审核通过的签名名称'
  },
  {
    key: 'sms.aliyun.endpoint',
    field: 'endpoint',
    label: '服务端点',
    tip: '默认 dysmsapi.aliyuncs.com'
  },
  {
    key: 'sms.aliyun.order.adminMobiles',
    field: 'orderAdminMobiles',
    label: '管理员接收手机号',
    tip: '可填一个或多个手机号，多个号码用英文逗号分隔'
  },
  {
    key: 'sms.aliyun.secretKey',
    field: 'secretKey',
    label: 'SECRET_KEY',
    tip: '阿里云短信 SECRET_KEY'
  },
  {
    key: 'sms.aliyun.status',
    field: 'status',
    label: '状态',
    tip: '短信通道启用状态'
  }
]

const channelRows = computed(() => [
  {
    channel: '阿里云',
    description: '阿里云短信服务（Short Message Service）',
    enabled: smsForm.status === '1'
  }
])

const sendRecords = ref([])
const filteredRecords = computed(() => {
  return sendRecords.value.filter(item => {
    const matchesTitle = !recordQuery.title || item.title?.includes(recordQuery.title)
    const matchesMobile = !recordQuery.mobile || item.mobile?.includes(recordQuery.mobile)
    const matchesStatus = !recordQuery.status || item.status === recordQuery.status
    const matchesStart = !recordQuery.dateRange?.[0] || item.createTime?.slice(0, 10) >= recordQuery.dateRange[0]
    const matchesEnd = !recordQuery.dateRange?.[1] || item.createTime?.slice(0, 10) <= recordQuery.dateRange[1]
    return matchesTitle && matchesMobile && matchesStatus && matchesStart && matchesEnd
  })
})

function getList () {
  loading.value = true
  listConfig({ pageNum: 1, pageSize: 100 }).then(response => {
    const records = {}
    response.rows.forEach(item => {
      const setting = smsSettings.find(config => config.key === item.configKey)
      if (setting) {
        records[item.configKey] = item
        smsForm[setting.field] = item.configValue
      }
    })
    configRecords.value = records
  }).finally(() => {
    loading.value = false
  })
}

function openConfig () {
  dialogVisible.value = true
}

async function getTemplates () {
  templateLoading.value = true
  try {
    const response = await listSmsTemplates()
    templateRows.value = response.data || []
  } finally {
    templateLoading.value = false
  }
}

async function getTemplateOptions () {
  const response = await listSmsTemplateOptions()
  templateOptions.value = response.data || { events: [], recipients: [] }
}

async function openOptionsDialog () {
  await getTemplateOptions()
  optionsDialogVisible.value = true
}

async function createTemplateOption (option) {
  optionSaving.value = true
  try {
    await createSmsTemplateOption(option)
    proxy.$modal.msgSuccess('下拉选项已添加')
    await getTemplateOptions()
  } finally {
    optionSaving.value = false
  }
}

async function removeTemplateOption (option) {
  try {
    await ElMessageBox.confirm(`确定删除“${option.label}”吗？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  await deleteSmsTemplateOption(option.type, option.id)
  proxy.$modal.msgSuccess('下拉选项已删除')
  await getTemplateOptions()
}

async function openTemplateDialog (row) {
  if (!templateOptions.value.events.length || !templateOptions.value.recipients.length) {
    await getTemplateOptions()
  }
  let variableRows = []
  try {
    variableRows = Object.entries(JSON.parse(row?.variableMapping || '{}')).map(([templateVariable, contextKey]) => ({
      templateVariable,
      contextKey
    }))
  } catch (error) {
    variableRows = []
  }
  const configuredEvent = templateOptions.value.events.some(option => option.value === row?.event)
    ? row?.event
    : ''
  const configuredRecipient = templateOptions.value.recipients.some(option => option.value === row?.recipient)
    ? row?.recipient
    : ''
  Object.assign(templateForm, {
    id: row?.id || '',
    name: row?.name || '',
    templateCode: row?.templateCode || '',
    event: configuredEvent,
    recipient: configuredRecipient,
    variableRows,
    enabled: row?.enabled ?? true
  })
  templateDialogVisible.value = true
}

async function saveTemplate (form) {
  templateSaving.value = true
  try {
    const variableMapping = {}
    for (const row of form.variableRows) {
      if (!row.templateVariable || !row.contextKey) {
        proxy.$modal.msgError('请完整填写每一项模板变量')
        return
      }
      variableMapping[row.templateVariable.trim()] = row.contextKey
    }
    const data = { ...form, variableMapping: JSON.stringify(variableMapping) }
    delete data.variableRows
    if (data.id) {
      await updateSmsTemplate(data.id, data)
      proxy.$modal.msgSuccess('模板更新成功')
    } else {
      await createSmsTemplate(data)
      proxy.$modal.msgSuccess('模板添加成功')
    }
    templateDialogVisible.value = false
    await getTemplates()
  } finally {
    templateSaving.value = false
  }
}

async function removeTemplate (row) {
  try {
    await ElMessageBox.confirm(`确定删除短信模板“${row.name}”吗？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  await deleteSmsTemplate(row.id)
  proxy.$modal.msgSuccess('模板删除成功')
  await getTemplates()
}

async function saveConfig () {
  saving.value = true
  try {
    await savePageConfig({
      'sms.aliyun.appKey': String(smsForm.appKey ?? ''),
      'sms.aliyun.secretKey': String(smsForm.secretKey ?? ''),
      'sms.aliyun.signName': String(smsForm.signName ?? ''),
      'sms.aliyun.endpoint': String(smsForm.endpoint ?? ''),
      'sms.aliyun.order.adminMobiles': String(smsForm.orderAdminMobiles ?? ''),
      'sms.aliyun.status': String(smsForm.status ?? '')
    })
    proxy.$modal.msgSuccess('保存成功')
    dialogVisible.value = false
  } finally {
    saving.value = false
  }
}

async function validateConfig () {
  await validateSms()
  proxy.$modal.msgSuccess('短信配置完整')
}

async function testConfig ({ templateId, mobile }) {
  testSaving.value = true
  try {
    await testSms({ templateId, mobile })
    proxy.$modal.msgSuccess('测试短信已通过阿里云接口发送')
  } finally {
    testSaving.value = false
  }
}

function queryRecords () {
  activeTab.value = 'records'
}

function resetRecordQuery () {
  recordQuery.title = ''
  recordQuery.mobile = ''
  recordQuery.status = ''
  recordQuery.dateRange = []
}

function viewRecord (row) {
  currentRecord.value = row
  recordDialogVisible.value = true
}

getList()
getTemplates()
getTemplateOptions()
</script>
