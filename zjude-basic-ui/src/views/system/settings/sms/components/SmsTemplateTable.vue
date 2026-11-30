<template>
  <div>
    <div class="template-toolbar">
      <span class="template-hint">每条启用的模板会在对应事件触发时单独发送一次，请留意短信费用。</span>
      <div class="template-actions">
        <el-button v-hasPerm="['settings:sms:edit']" type="primary" @click="$emit('add')">
          添加模板
        </el-button>
        <el-button v-hasPerm="['settings:sms:edit']" @click="$emit('manage-options')">
          管理下拉选项
        </el-button>
      </div>
    </div>
    <el-table
      v-loading="loading"
      :data="rows"
      border
      class="template-table"
      empty-text="还没有配置短信模板"
    >
      <el-table-column label="模板名称" prop="name" min-width="160" />
      <el-table-column label="阿里云模板编号" prop="templateCode" min-width="170" />
      <el-table-column label="变量映射" min-width="220" show-overflow-tooltip>
        <template #default="{ row }">
          {{ mappingLabel(row.variableMapping) }}
        </template>
      </el-table-column>
      <el-table-column label="触发场景" min-width="150">
        <template #default="{ row }">
          {{ optionLabel(eventOptions, row.event, '其他场景') }}
        </template>
      </el-table-column>
      <el-table-column label="接收对象" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">
          {{ optionLabel(recipientOptions, row.recipient, '其他接收对象') }}
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.enabled ? 'success' : 'info'">
            {{ row.enabled ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150" align="center">
        <template #default="{ row }">
          <el-button v-hasPerm="['settings:sms:edit']" link type="primary" @click="$emit('edit', row)">
            编辑
          </el-button>
          <el-button v-hasPerm="['settings:sms:edit']" link type="danger" @click="$emit('remove', row)">
            删除
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
defineProps({
  rows: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  eventOptions: { type: Array, default: () => [] },
  recipientOptions: { type: Array, default: () => [] }
})

defineEmits(['add', 'edit', 'remove', 'manage-options'])

const optionLabel = (options, value, fallback) => options.find(option => option.value === value)?.label || fallback || '-'
const contextLabels = {
  code: '验证码',
  service: '服务名称',
  time: '预约时间',
  orderNo: '订单编号',
  amount: '订单金额',
  buyer: '用户称呼',
  phone: '用户手机号',
  address: '服务地址'
}
const mappingLabel = value => {
  try {
    const mapping = JSON.parse(value || '{}')
    return Object.keys(mapping).length
      ? Object.entries(mapping).map(([name, source]) => `${name} ← ${contextLabels[source] || source}`).join('，')
      : '无变量'
  } catch {
    return value || '无变量'
  }
}
</script>

<style scoped lang="scss">
.template-toolbar {
  display: flex;
  align-items: center;
  justify-content: flex-start;
  gap: 16px;
  margin-bottom: 14px;
}

.template-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-left: auto;
  flex-shrink: 0;
}

.template-hint {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.template-table {
  width: 100%;
}

@media (max-width: 720px) {
  .template-toolbar {
    align-items: flex-start;
    flex-direction: column;
  }

  .template-actions {
    align-self: flex-end;
  }
}
</style>
