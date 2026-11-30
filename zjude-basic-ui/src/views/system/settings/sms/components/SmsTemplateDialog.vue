<template>
  <el-dialog
    :model-value="modelValue"
    :title="form.id ? '编辑短信模板' : '添加短信模板'"
    width="680px"
    append-to-body
    destroy-on-close
    @update:model-value="$emit('update:modelValue', $event)"
  >
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-width="125px"
      class="template-form"
    >
      <el-form-item label="模板名称" prop="name">
        <el-input v-model="form.name" maxlength="60" show-word-limit placeholder="例如：家政预约提交提醒" />
      </el-form-item>
      <el-form-item label="阿里云模板编号" prop="templateCode">
        <el-input v-model="form.templateCode" placeholder="SMS_XXXXXXXX" />
      </el-form-item>
      <el-form-item label="触发场景" prop="event">
        <el-select v-model="form.event" class="field-control" placeholder="请选择短信触发场景">
          <el-option
            v-for="option in eventOptions"
            :key="option.value"
            :label="option.label"
            :value="option.value"
          />
        </el-select>
        <div class="field-tip">
          请选择系统已支持的触发场景。增加新场景后，由系统更新此选项列表。
        </div>
      </el-form-item>
      <el-form-item label="接收对象" prop="recipient">
        <el-select v-model="form.recipient" class="field-control" placeholder="请选择短信接收对象">
          <el-option
            v-for="option in recipientOptions"
            :key="option.value"
            :label="option.label"
            :value="option.value"
          />
        </el-select>
        <div class="field-tip">
          如需同时发送给用户和管理员，请分别创建两条短信模板。
        </div>
      </el-form-item>
      <el-form-item label="模板变量">
        <div class="mapping-editor">
          <div v-for="(row, index) in form.variableRows" :key="index" class="mapping-row">
            <el-input v-model="row.templateVariable" placeholder="阿里云模板中的变量名" />
            <span class="mapping-arrow">对应</span>
            <el-select v-model="row.contextKey" placeholder="请选择业务数据">
              <el-option
                v-for="option in contextOptions"
                :key="option.value"
                :label="option.label"
                :value="option.value"
              />
            </el-select>
            <el-button link type="danger" @click="removeVariable(index)">删除</el-button>
          </div>
          <el-button link type="primary" @click="addVariable">添加变量</el-button>
        </div>
        <div class="field-tip">
          没有模板变量时不用添加。左侧照抄阿里云模板变量名，右侧从中文选项中选择要填入的数据。
        </div>
      </el-form-item>
      <el-form-item label="状态">
        <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" @click="submit">
        保存
      </el-button>
      <el-button @click="$emit('update:modelValue', false)">
        取消
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
const props = defineProps({
  modelValue: { type: Boolean, default: false },
  form: { type: Object, required: true },
  saving: { type: Boolean, default: false },
  eventOptions: { type: Array, default: () => [] },
  recipientOptions: { type: Array, default: () => [] }
})

const emit = defineEmits(['update:modelValue', 'save'])
const formRef = ref(null)
const rules = {
  name: [{ required: true, message: '请输入模板名称', trigger: 'blur' }],
  templateCode: [
    { required: true, message: '请输入阿里云模板编号', trigger: 'blur' },
    { pattern: /^SMS_[A-Za-z0-9_]{3,60}$/, message: '模板编号应为 SMS_ 开头', trigger: 'blur' }
  ],
  event: [{ required: true, message: '请选择触发场景', trigger: 'change' }],
  recipient: [{ required: true, message: '请选择接收对象', trigger: 'change' }]
}
const contextOptions = [
  { label: '验证码', value: 'code' },
  { label: '服务名称', value: 'service' },
  { label: '预约时间', value: 'time' },
  { label: '订单编号', value: 'orderNo' },
  { label: '订单金额', value: 'amount' },
  { label: '用户称呼', value: 'buyer' },
  { label: '用户手机号', value: 'phone' },
  { label: '服务地址', value: 'address' }
]

function addVariable () {
  props.form.variableRows.push({ templateVariable: '', contextKey: '' })
}

function removeVariable (index) {
  props.form.variableRows.splice(index, 1)
}

async function submit () {
  const valid = await formRef.value?.validate().catch(() => false)
  if (valid) emit('save', props.form)
}
</script>

<style scoped lang="scss">
.template-form {
  padding: 8px 18px 0 4px;
}

.field-tip {
  margin-top: 6px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.6;
}

.field-control {
  width: 100%;
}

.mapping-editor {
  width: 100%;
}

.mapping-row {
  display: grid;
  grid-template-columns: minmax(120px, 1fr) 36px minmax(140px, 1fr) 42px;
  gap: 8px;
  align-items: center;
  margin-bottom: 8px;
}

.mapping-arrow {
  color: var(--el-text-color-secondary);
  text-align: center;
}

@media (max-width: 680px) {
  .template-form {
    padding: 0;
  }

  .mapping-row {
    grid-template-columns: 1fr;
    gap: 4px;
  }
}
</style>
