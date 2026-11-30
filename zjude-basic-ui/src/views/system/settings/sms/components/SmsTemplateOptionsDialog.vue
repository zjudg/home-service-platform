<template>
  <div>
    <el-dialog
      :model-value="modelValue"
      title="下拉选项管理"
      width="760px"
      append-to-body
      @update:model-value="$emit('update:modelValue', $event)"
    >
      <el-tabs v-model="activeTab">
        <el-tab-pane label="触发场景" name="events">
          <div class="option-toolbar">
            <span class="field-tip">新增场景名称使用中文；需要对应业务流程发送同名场景。</span>
            <el-button type="primary" @click="openEditor('EVENT')">添加场景</el-button>
          </div>
          <el-table :data="eventOptions" border>
            <el-table-column label="场景名称" prop="label" min-width="220" />
            <el-table-column label="来源" width="140">
              <template #default="{ row }">
                <el-tag :type="row.system === 'true' ? 'info' : 'success'">
                  {{ row.system === 'true' ? '系统默认' : '自定义' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100" align="center">
              <template #default="{ row }">
                <el-button v-if="row.system !== 'true'" link type="danger" @click="$emit('remove', row)">删除</el-button>
                <span v-else class="field-tip">内置</span>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
        <el-tab-pane label="接收对象" name="recipients">
          <div class="option-toolbar">
            <span class="field-tip">系统默认对象外，也可配置一个手机号组供模板选择。</span>
            <el-button type="primary" @click="openEditor('RECIPIENT')">添加接收对象</el-button>
          </div>
          <el-table :data="recipientOptions" border>
            <el-table-column label="接收对象名称" prop="label" min-width="180" />
            <el-table-column label="接收内容" min-width="220">
              <template #default="{ row }">
                {{ recipientContent(row) }}
              </template>
            </el-table-column>
            <el-table-column label="来源" width="120">
              <template #default="{ row }">
                <el-tag :type="isSystemRecipient(row) ? 'info' : 'success'">
                  {{ isSystemRecipient(row) ? '系统默认' : '自定义' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100" align="center">
              <template #default="{ row }">
                <el-button v-if="!isSystemRecipient(row)" link type="danger" @click="$emit('remove', row)">删除</el-button>
                <span v-else class="field-tip">内置</span>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
      <template #footer>
        <el-button @click="$emit('update:modelValue', false)">关闭</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editorVisible" :title="editorTitle" width="520px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item :label="form.type === 'EVENT' ? '场景名称' : '接收对象名称'" prop="label">
          <el-input v-model="form.label" maxlength="60" placeholder="请输入中文名称" />
        </el-form-item>
        <el-form-item v-if="form.type === 'RECIPIENT'" label="接收手机号" prop="recipientMobiles">
          <el-input v-model="form.recipientMobiles" type="textarea" :rows="3" placeholder="输入手机号，多个号码用逗号分隔" />
        </el-form-item>
      </el-form>
      <div v-if="form.type === 'EVENT'" class="field-tip editor-tip">
        新增后场景名称会作为内部匹配标识；需要对应业务流程触发该场景，单独添加不会自动产生业务事件。
      </div>
      <template #footer>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
        <el-button @click="editorVisible = false">取消</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
const props = defineProps({
  modelValue: { type: Boolean, default: false },
  eventOptions: { type: Array, default: () => [] },
  recipientOptions: { type: Array, default: () => [] },
  saving: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue', 'add', 'remove'])
const activeTab = ref('events')
const editorVisible = ref(false)
const formRef = ref(null)
const form = reactive({ type: 'EVENT', label: '', recipientMobiles: '' })
const editorTitle = computed(() => form.type === 'EVENT' ? '添加触发场景' : '添加接收对象')
const rules = {
  label: [{ required: true, message: '请输入中文名称', trigger: 'blur' }],
  recipientMobiles: [{ required: true, message: '请输入接收手机号', trigger: 'blur' }]
}
const builtInRecipientText = {
  USER: '当前用户手机号',
  ADMIN: '短信设置中的管理员号码'
}

function isSystemRecipient (row) {
  return row.system === 'true' || Object.prototype.hasOwnProperty.call(builtInRecipientText, row.value)
}

function recipientContent (row) {
  return builtInRecipientText[row.value] || row.value || '-'
}

function openEditor (type) {
  Object.assign(form, { type, label: '', recipientMobiles: '' })
  editorVisible.value = true
}

async function submit () {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  emit('add', { ...form })
}
</script>

<style scoped lang="scss">
.option-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.field-tip {
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.6;
}

.editor-tip {
  padding-left: 120px;
  margin-top: -12px;
}
</style>
