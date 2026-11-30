<template>
  <el-dialog
    :model-value="modelValue"
    title="短信设置"
    width="620px"
    append-to-body
    destroy-on-close
    @update:model-value="$emit('update:modelValue', $event)"
  >
    <el-form
      :model="form"
      label-width="150px"
      class="sms-form"
    >
      <el-form-item label="短信通道">
        <span class="readonly-value">阿里云</span>
      </el-form-item>
      <el-form-item label="AccessKey ID">
        <el-input
          v-model="form.appKey"
          placeholder="请输入阿里云短信 AccessKey ID"
          clearable
        />
      </el-form-item>
      <el-form-item label="SECRET_KEY">
        <el-input
          v-model="form.secretKey"
          type="password"
          show-password
          placeholder="已配置密钥显示为掩码；修改时重新输入"
          clearable
        />
        <div class="field-tip">已保存的密钥只显示掩码；保持掩码或留空后保存会保留原密钥。需要更换时再输入新密钥。</div>
      </el-form-item>
      <el-form-item label="短信签名名称">
        <el-input
          v-model="form.signName"
          placeholder="请输入阿里云审核通过的签名名称"
          clearable
        />
      </el-form-item>
      <el-form-item label="服务端点">
        <el-input
          v-model="form.endpoint"
          placeholder="dysmsapi.aliyuncs.com"
          clearable
        />
      </el-form-item>
      <el-form-item label="管理员接收手机号">
        <el-input
          v-model="form.orderAdminMobiles"
          placeholder="手机号；多个号码用英文逗号分隔"
          clearable
        />
        <div class="field-tip">仅模板接收对象选择 ADMIN 时使用；其他接收手机号可直接填写在模板中。</div>
      </el-form-item>
      <el-form-item label="状态">
        <el-switch
          v-model="form.status"
          active-value="1"
          inactive-value="0"
          active-text="开启"
          inactive-text="关闭"
          inline-prompt
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button
        type="primary"
        :loading="saving"
        @click="$emit('save')"
      >
        确定
      </el-button>
      <el-button
        :loading="saving"
        @click="$emit('validate')"
      >
        校验配置
      </el-button>
      <el-button
        :loading="testSaving"
        @click="openTestDialog"
      >
        发送测试
      </el-button>
      <el-button @click="$emit('update:modelValue', false)">
        取消
      </el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="testDialogVisible" title="发送真实测试短信" width="520px" append-to-body>
    <el-alert
      title="将调用阿里云短信接口并产生短信费用。请先保存短信配置；测试短信会发送到下方手机号。"
      type="warning"
      :closable="false"
      show-icon
      class="test-alert"
    />
    <el-form ref="testFormRef" :model="testForm" :rules="testRules" label-width="105px">
      <el-form-item label="测试模板" prop="templateId">
        <el-select v-model="testForm.templateId" class="test-control" placeholder="请选择已启用的模板">
          <el-option
            v-for="template in availableTemplates"
            :key="template.id"
            :label="`${template.name}（${template.templateCode}）`"
            :value="template.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="接收手机号" prop="mobile">
        <el-input v-model="testForm.mobile" maxlength="11" placeholder="请输入本人可接收短信的手机号" />
      </el-form-item>
    </el-form>
    <div class="field-tip test-tip">模板变量会使用测试内容填充，例如验证码 123456、服务名称“测试服务”。</div>
    <template #footer>
      <el-button type="primary" :loading="testSaving" @click="submitTest">发送测试短信</el-button>
      <el-button @click="testDialogVisible = false">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false
  },
  form: {
    type: Object,
    required: true
  },
  saving: {
    type: Boolean,
    default: false
  },
  templates: { type: Array, default: () => [] },
  testSaving: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue', 'save', 'validate', 'test'])
const testDialogVisible = ref(false)
const testFormRef = ref(null)
const testForm = reactive({ templateId: '', mobile: '' })
const availableTemplates = computed(() => props.templates.filter(item => item.enabled))
const testRules = {
  templateId: [{ required: true, message: '请选择短信模板', trigger: 'change' }],
  mobile: [
    { required: true, message: '请输入测试手机号', trigger: 'blur' },
    { pattern: /^1\d{10}$/, message: '请输入有效的11位手机号', trigger: 'blur' }
  ]
}

function openTestDialog () {
  testForm.templateId = availableTemplates.value.some(item => item.id === testForm.templateId)
    ? testForm.templateId
    : (availableTemplates.value[0]?.id || '')
  testDialogVisible.value = true
}

async function submitTest () {
  const valid = await testFormRef.value?.validate().catch(() => false)
  if (valid) {
    emit('test', { ...testForm })
    testDialogVisible.value = false
  }
}
</script>

<style scoped lang="scss">
.sms-form {
  padding: 10px 28px 0 12px;
}

.sms-form :deep(.el-form-item) {
  align-items: flex-start;
  margin-bottom: 22px;
}

.sms-form :deep(.el-form-item__label) {
  line-height: 32px;
}

.readonly-value {
  line-height: 32px;
  color: var(--el-text-color-primary);
}

.field-tip {
  margin-top: 4px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.5;
}

.test-alert {
  margin-bottom: 20px;
}

.test-control {
  width: 100%;
}

.test-tip {
  padding-left: 105px;
  margin-top: -8px;
}

@media (max-width: 768px) {
  .sms-form {
    padding: 0;
  }
}
</style>
