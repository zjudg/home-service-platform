<template>
  <view class="settings-page">
    <UiNavbar
      :back="true"
      :title="isProfile ? '个人资料' : '设置'"
    />

    <template v-if="isProfile">
      <view class="settings-card card profile-card">
        <view
          class="profile-avatar-row"
          @click="editAvatar"
        >
          <text class="setting-title">
            头像
          </text>
          <image
            v-if="userAvatar"
            class="profile-avatar"
            :src="userAvatar"
            mode="aspectFill"
          />
          <view
            v-else
            class="profile-avatar profile-avatar--empty"
          >
            <uni-icons
              type="person-filled"
              size="24"
              color="#c9582d"
            />
          </view>
          <uni-icons
            type="right"
            size="14"
            color="#c4bcb6"
          />
        </view>
        <view class="profile-field-row">
          <text class="setting-title">
            昵称
          </text>
          <input
            v-model="nickname"
            class="profile-input"
            maxlength="30"
            placeholder="请输入昵称"
            placeholder-class="field-placeholder"
          >
        </view>
        <view class="profile-field-row profile-field-row--last">
          <text class="setting-title">
            手机号
          </text>
          <text class="profile-phone">
            {{ authStore.user?.phoneNumber || '尚未授权' }}
          </text>
          <button
            class="phone-authorize"
            open-type="getPhoneNumber"
            :loading="phoneLoading"
            :disabled="phoneLoading"
            @getphonenumber="onGetPhoneNumber"
          >
            {{ authStore.user?.phoneNumber ? '重新授权' : '授权手机号' }}
          </button>
        </view>
      </view>
      <button
        class="save-button"
        :loading="saving"
        :disabled="saving || avatarUploading"
        @click="saveProfile"
      >
        保存资料
      </button>
    </template>

    <view
      v-else
      class="settings-card card"
    >
      <view
        class="setting-row"
        @click="showAbout"
      >
        <view class="row-copy">
          <text class="setting-title">
            关于应用
          </text>
          <text class="setting-desc">
            {{ appStore.appName }} 基础移动端
          </text>
        </view>
        <uni-icons
          type="right"
          size="14"
          color="#c4bcb6"
        />
      </view>
      <view
        class="setting-row"
        @click="clearCache"
      >
        <view class="row-copy">
          <text class="setting-title">
            清理缓存
          </text>
          <text class="setting-desc">
            清理本地临时数据
          </text>
        </view>
        <uni-icons
          type="right"
          size="14"
          color="#c4bcb6"
        />
      </view>
      <view class="setting-row setting-row--static">
        <view class="row-copy">
          <text class="setting-title">
            运行环境
          </text>
          <text class="setting-desc">
            {{ appStore.platform }}
          </text>
        </view>
        <text class="version">
          v1.0.0
        </text>
      </view>
    </view>

    <text class="footer">
      © {{ appStore.appName }}
    </text>
  </view>
  <AppFeedback />
</template>

<script setup>
import { computed, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import uniIcons from '@dcloudio/uni-ui/lib/uni-icons/uni-icons.vue'
import UiNavbar from '@/components/ui/UiNavbar.vue'
import AppFeedback from '@/components/AppFeedback.vue'
import { bindWechatPhoneNumber } from '@/api/auth'
import { updateProfile } from '@/api/user'
import { useAuthStore } from '@/stores/auth'
import { useAppStore } from '@/stores/app'
import { assetUrl } from '@/utils/assets'
import { goLogin } from '@/utils/guard'
import { clearCache as clearLocalCache } from '@/utils/cache'
import { showDialog, showToast, toastSuccess } from '@/utils/feedback'
import { saveUserAvatar } from '@/utils/user-avatar'

const appStore = useAppStore()
const authStore = useAuthStore()
const isProfile = ref(false)
const nickname = ref('')
const saving = ref(false)
const phoneLoading = ref(false)
const avatarUploading = ref(false)
const userAvatar = computed(() => assetUrl(authStore.user?.avatar || authStore.user?.avatarUrl || ''))

onLoad(options => {
  isProfile.value = options?.section === 'profile'
})

onShow(async () => {
  if (!isProfile.value) return
  await authStore.restore()
  if (!authStore.isLoggedIn) {
    goLogin('/pages/settings/index?section=profile')
    return
  }
  nickname.value = authStore.user?.nickName || ''
})

async function editAvatar () {
  if (avatarUploading.value) return
  try {
    const result = await new Promise((resolve, reject) => {
      uni.chooseImage({ count: 1, sizeType: ['compressed'], sourceType: ['album', 'camera'], success: resolve, fail: reject })
    })
    const filePath = result?.tempFilePaths?.[0]
    if (!filePath) return
    avatarUploading.value = true
    await saveUserAvatar(filePath, authStore)
    toastSuccess('头像已更新')
  } catch (error) {
    if (!String(error?.errMsg || error?.message || '').includes('cancel')) showToast(error.message || '头像上传失败，请重试')
  } finally {
    avatarUploading.value = false
  }
}

async function saveProfile () {
  const nextNickname = nickname.value.trim()
  if (!nextNickname) return showToast('请输入昵称')
  saving.value = true
  try {
    await updateProfile({
      nickName: nextNickname,
      email: authStore.user?.email || '',
      phoneNumber: authStore.user?.phoneNumber || '',
      sex: authStore.user?.sex || ''
    })
    await authStore.loadUser()
    toastSuccess('资料已保存')
    uni.navigateBack()
  } catch (error) {
    showToast(error.message || '保存失败，请稍后重试')
  } finally {
    saving.value = false
  }
}

async function onGetPhoneNumber (event) {
  const code = event.detail?.code
  if (!code) return showToast('未授权手机号')
  phoneLoading.value = true
  try {
    await bindWechatPhoneNumber(code)
    await authStore.loadUser()
    toastSuccess('手机号已更新')
  } catch (error) {
    showToast(error.message || '手机号授权失败，请重试')
  } finally {
    phoneLoading.value = false
  }
}

function showAbout () {
  showDialog({ title: '关于应用', content: `${appStore.appName} 通用移动端基础框架`, showCancel: false })
}

async function clearCache () {
  const confirmed = await showDialog({
    title: '清理缓存',
    content: '将清空本地表单草稿与临时数据，登录状态和所选城市会保留。',
    confirmText: '清理'
  })
  if (!confirmed) return
  try {
    const result = await clearLocalCache()
    if (result.cleared === 0) {
      showToast('没有可清理的缓存')
      return
    }
    toastSuccess(`已清理 ${result.cleared} 项缓存`)
  } catch (e) {
    showToast('清理失败，请稍后重试')
  }
}
</script>

<style lang="scss" scoped>
@import '@/styles/tokens.scss';

.settings-page {
  min-height: 100vh;
  padding: 0 $page-gutter $space-6;
  background: $bg;
}

.settings-head {
  margin: 0 (-$page-gutter);
  padding: $space-4 $page-gutter $space-6;
  background: linear-gradient(180deg, $brand-100 0%, $brand-50 100%);
}

.head-title {
  display: block;
  font-size: 42rpx;
  font-weight: $weight-heavy;
  color: $ink-900;
  letter-spacing: -0.5rpx;
}

.head-sub { display: block; margin-top: 6rpx; font-size: $font-caption; color: $ink-500; }

.settings-card {
  margin-top: $space-3;
  padding: 0 $space-4;
}

.profile-card { padding: 0 $space-4; }
.profile-avatar-row, .profile-field-row { display: flex; align-items: center; gap: $space-3; min-height: 108rpx; border-bottom: 1rpx solid $line-soft; }
.profile-avatar-row { min-height: 144rpx; }
.profile-avatar-row:active { opacity: 0.78; }
.profile-avatar { width: 88rpx; height: 88rpx; margin-left: auto; border-radius: 50%; background: $brand-100; }
.profile-avatar--empty { display: flex; align-items: center; justify-content: center; }
.profile-field-row { justify-content: space-between; }
.profile-field-row--last { border-bottom: 0; }
.profile-input { flex: 1; min-width: 0; font-size: $font-caption; color: $ink-900; text-align: right; }
.profile-phone { flex: 1; font-size: $font-caption; color: $ink-500; text-align: right; }
.phone-authorize { flex: 0 0 auto; height: 52rpx; margin: 0; padding: 0 16rpx; border-radius: $radius-sm; background: $brand-100; color: $brand-700; font-size: $font-micro; line-height: 52rpx; }
.phone-authorize::after { border: 0; }
.save-button { height: 88rpx; margin-top: $space-4; border-radius: $radius-pill; background: $brand-500; color: #fff; font-size: $font-body; font-weight: $weight-semibold; line-height: 88rpx; }
.save-button::after { border: 0; }

.setting-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: $space-3;
  padding: $space-4 0;
  border-bottom: 1rpx solid $line-soft;
}
.setting-row:last-child { border-bottom: 0; }
.setting-row:active { opacity: 0.75; }

.row-copy { display: flex; flex-direction: column; }

.setting-title { font-size: $font-caption; font-weight: $weight-semibold; color: $ink-900; }
.setting-desc { margin-top: 4rpx; font-size: $font-micro; color: $ink-400; }

.version { font-size: $font-micro; color: $ink-400; }

.footer {
  display: block;
  margin-top: $space-6;
  text-align: center;
  font-size: $font-micro;
  color: $ink-300;
}
</style>
