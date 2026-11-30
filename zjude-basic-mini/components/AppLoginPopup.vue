<template>
  <view
    v-if="loginPopup.visible"
    class="login-popup-mask"
    @tap.self="cancel"
  >
    <view
      class="login-popup"
      @tap.stop
    >
      <view class="login-popup__handle" />
      <view class="login-popup__identity">
        <button
          class="login-popup__avatar"
          open-type="chooseAvatar"
          :disabled="avatarUploading || loading"
          @chooseavatar="onChooseAvatar"
        >
          <image
            v-if="avatarUrl"
            class="login-popup__avatar-image"
            :src="avatarUrl"
            mode="aspectFill"
          />
          <uni-icons
            v-else
            type="person-filled"
            size="52"
            color="#f9d5c5"
          />
          <view class="login-popup__avatar-edit">
            <uni-icons
              type="compose"
              size="11"
              color="#ffffff"
            />
          </view>
        </button>
        <text class="login-popup__title">
          欢迎加入{{ configStore.appTitle || '妙洁家政' }}
        </text>
        <text class="login-popup__desc">
          请完善个人信息完成注册
        </text>
      </view>

      <view class="login-popup__field">
        <text class="login-popup__label">
          昵称<text class="required">
            *
          </text>
        </text>
        <input
          v-model="nickname"
          class="login-popup__input"
          type="nickname"
          maxlength="30"
          placeholder="请输入昵称"
          placeholder-class="login-popup__placeholder"
        >
      </view>

      <view class="login-popup__field login-popup__field--phone">
        <text class="login-popup__label">
          手机号
        </text>
        <input
          v-model="phoneNumber"
          class="login-popup__input login-popup__phone-input"
          type="number"
          maxlength="11"
          placeholder="请输入手机号"
          placeholder-class="login-popup__placeholder"
        >
        <button
          class="login-popup__authorize"
          open-type="getPhoneNumber"
          :loading="phoneLoading"
          :disabled="loading || phoneLoading"
          @getphonenumber="onGetPhoneNumber"
        >
          {{ phoneAuthorized ? '重新授权' : '授权手机号' }}
        </button>
      </view>

      <view class="login-popup__actions">
        <button
          class="login-popup__button login-popup__button--primary"
          :loading="loading"
          :disabled="avatarUploading || phoneLoading || loading"
          @click="quickRegister"
        >
          快速注册
        </button>
        <button
          class="login-popup__button login-popup__button--cancel"
          :disabled="loading || phoneLoading"
          @click="cancel"
        >
          取消
        </button>
      </view>

      <view
        class="login-popup__agreement"
        @click="agreed = !agreed"
      >
        <view
          class="login-popup__check"
          :class="{ 'login-popup__check--on': agreed }"
        >
          <uni-icons
            v-if="agreed"
            type="checkmarkempty"
            size="11"
            color="#ffffff"
          />
        </view>
        <text>我已阅读并同意</text>
        <text
          class="login-popup__link"
          @click.stop="showPolicy('用户协议')"
        >
          《用户协议》
        </text>
        <text>和</text>
        <text
          class="login-popup__link"
          @click.stop="showPolicy('隐私政策')"
        >
          《隐私政策》
        </text>
      </view>
      <view
        class="login-popup__account"
        @click="startStargateLogin"
      >
        <text>使用星图账号登录</text>
        <uni-icons
          type="right"
          size="12"
          color="#a39b95"
        />
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import uniIcons from '@dcloudio/uni-ui/lib/uni-icons/uni-icons.vue'
import { getWechatPhoneNumber } from '@/api/auth'
import { updateAvatar, updateProfile } from '@/api/user'
import { useAuthStore } from '@/stores/auth'
import { useConfigStore } from '@/stores/config'
import { assetUrl } from '@/utils/assets'
import { showToast, toastSuccess } from '@/utils/feedback'
import { closeLoginPopup, loginPopup } from '@/utils/login-popup'
import { sanitizeRedirect } from '@/utils/guard'
import { uploadAvatarToStorage } from '@/utils/user-avatar'
import { startStargateLogin } from '@/utils/stargate-login'

const authStore = useAuthStore()
const configStore = useConfigStore()
const nickname = ref('')
const avatarUrl = ref('')
const avatarFilePath = ref('')
const phoneNumber = ref('')
const agreed = ref(false)
const loading = ref(false)
const phoneLoading = ref(false)
const avatarUploading = ref(false)
const phoneAuthorized = ref(false)
const initialAvatar = computed(() => assetUrl(authStore.user?.avatar || authStore.user?.avatarUrl || ''))

watch(() => loginPopup.visible, visible => {
  if (!visible) return
  nickname.value = authStore.user?.nickName || ''
  avatarUrl.value = initialAvatar.value
  avatarFilePath.value = ''
  phoneNumber.value = authStore.user?.phoneNumber || ''
  phoneAuthorized.value = false
  agreed.value = false
})

function cancel () {
  if (!loading.value && !phoneLoading.value) closeLoginPopup()
}

function showPolicy (name) {
  const type = name === '隐私政策' ? 'privacy' : 'agreement'
  uni.navigateTo({ url: `/pages/legal/index?type=${type}`, fail: () => showToast(`${name}暂时无法打开，请稍后重试`) })
}

function onChooseAvatar (event) {
  const filePath = event.detail?.avatarUrl
  if (!filePath || avatarUploading.value || loading.value) return
  // 选择时仅本地预览，等用户同意协议并提交注册后再上传。
  avatarFilePath.value = filePath
  avatarUrl.value = filePath
}

async function onGetPhoneNumber (event) {
  const code = event.detail?.code
  if (!code) {
    const errMsg = event.detail?.errMsg || ''
    if (errMsg.includes('deny') || errMsg.includes('cancel')) {
      showToast('你已取消手机号授权')
    } else if (errMsg) {
      showToast(`手机号授权失败：${errMsg}`)
    } else {
      showToast('微信未返回手机号授权凭证，请检查小程序手机号权限配置')
    }
    return
  }
  // 微信手机号授权码只能兑换一次；此处只换取并展示号码，不登录或修改用户资料。
  phoneLoading.value = true
  try {
    const response = await getWechatPhoneNumber(code)
    phoneNumber.value = response?.phoneNumber || response?.data?.phoneNumber || ''
    if (!phoneNumber.value) throw new Error('微信未返回手机号，请重新授权')
    phoneAuthorized.value = true
    showToast(`手机号 ${phoneNumber.value} 已授权`, { type: 'success' })
  } catch (error) {
    showToast(error.message || '手机号授权失败，请重试')
  } finally {
    phoneLoading.value = false
  }
}

async function quickRegister () {
  if (!agreed.value) return showToast('请先阅读并勾选用户协议和隐私政策')
  const nextNickname = nickname.value.trim()
  if (!nextNickname) return showToast('请输入昵称')
  const nextPhoneNumber = String(phoneNumber.value || authStore.user?.phoneNumber || '').trim()
  if (!nextPhoneNumber) return showToast('请输入手机号或点击授权获取')
  if (!/^1\d{10}$/.test(nextPhoneNumber)) return showToast('请输入正确的11位手机号')
  if (process.env.UNI_PLATFORM !== 'mp-weixin') return showToast('请在微信小程序中完成注册')

  let registrationStarted = false
  loading.value = true
  try {
    if (avatarFilePath.value) {
      avatarUploading.value = true
      try {
        avatarUrl.value = await uploadAvatarToStorage(avatarFilePath.value)
        avatarFilePath.value = ''
      } finally {
        avatarUploading.value = false
      }
    }
    const registeringNewSession = !authStore.isLoggedIn
    if (registeringNewSession) {
      registrationStarted = true
      authStore.beginRegistration()
      const result = await new Promise((resolve, reject) => uni.login({ provider: 'weixin', success: resolve, fail: reject }))
      await authStore.signInWithWechat({ code: result.code, nickname: nextNickname, avatarUrl: avatarUrl.value })
    }
    // 确保用户在弹窗中选取的微信头像也写入当前账号；登录接口只负责登录资料，
    // 显式保存后再加载用户信息，页面立即拿到最终头像地址。
    if (avatarUrl.value) await updateAvatar(avatarUrl.value)
    await updateProfile({
      nickName: nextNickname,
      email: authStore.user?.email || '',
      phoneNumber: nextPhoneNumber,
      sex: authStore.user?.sex || ''
    })
    await authStore.loadUser()
    authStore.completeRegistration()
    toastSuccess('注册/登录成功')
    finishLogin()
  } catch (error) {
    // 未完成注册时不要留下半登录状态；用户可以修正后重新注册。
    if (registrationStarted) authStore.clearSession()
    showToast(error.message || '注册失败，请稍后重试')
  } finally {
    loading.value = false
    avatarUploading.value = false
  }
}

function finishLogin () {
  const target = sanitizeRedirect(loginPopup.redirect)
  closeLoginPopup()
  const current = `/${getCurrentPages().at(-1)?.route || ''}`
  if (target && current !== target.split('?')[0]) uni.reLaunch({ url: target })
}
</script>

<style lang="scss" scoped>
@import '@/styles/tokens.scss';
.login-popup-mask { position: fixed; z-index: 1000; inset: 0; display: flex; align-items: flex-end; background: rgba(30, 24, 20, 0.45); }
.login-popup { width: 100%; box-sizing: border-box; padding: $space-2 $page-gutter calc($space-4 + env(safe-area-inset-bottom)); border-radius: 28rpx 28rpx 0 0; background: $surface; }
.login-popup__handle { width: 72rpx; height: 8rpx; margin: 0 auto $space-3; border-radius: 8rpx; background: $line; }
.login-popup__identity { display: flex; flex-direction: column; align-items: flex-start; }
.login-popup__avatar { position: relative; display: flex; align-items: center; justify-content: center; width: 144rpx; height: 144rpx; margin: 0 0 $space-2; padding: 0; overflow: visible; border: 4rpx solid $surface; border-radius: 50%; background: $brand-50; box-shadow: $shadow-card; }
.login-popup__avatar::after { border: 0; }
.login-popup__avatar-image { width: 100%; height: 100%; border-radius: 50%; }
.login-popup__avatar-edit { position: absolute; right: -2rpx; bottom: -2rpx; display: flex; align-items: center; justify-content: center; width: 38rpx; height: 38rpx; border-radius: 50%; background: $brand-600; }
.login-popup__title { font-size: $font-title; font-weight: $weight-bold; color: $brand-700; }
.login-popup__desc { margin-top: 6rpx; font-size: $font-caption; color: $ink-500; }
.login-popup__field { display: flex; align-items: center; gap: $space-2; min-height: 92rpx; margin-top: $space-2; border-bottom: 1rpx solid $line-soft; }
.login-popup__field--phone { margin-top: 0; }
.login-popup__label { flex: 0 0 120rpx; font-size: $font-caption; font-weight: $weight-semibold; color: $ink-700; }
.required { color: $danger; }
.login-popup__input { flex: 1; min-width: 0; font-size: $font-caption; color: $ink-900; }
.login-popup__placeholder { color: $ink-400; }
.login-popup__authorize { flex: 0 0 auto; height: 54rpx; margin: 0; padding: 0 16rpx; border-radius: $radius-sm; background: $brand-100; color: $brand-700; font-size: $font-micro; line-height: 54rpx; }
.login-popup__authorize::after { border: 0; }
.login-popup__authorize[disabled] { opacity: 0.55; }
.login-popup__actions { display: flex; flex-direction: column; gap: $space-2; margin-top: $space-4; }
.login-popup__button { width: 100%; height: 84rpx; margin: 0; border-radius: 42rpx; font-size: $font-body; font-weight: $weight-semibold; line-height: 84rpx; }
.login-popup__button::after { border: 0; }
.login-popup__button--primary { background: $brand-500; color: #fff; }
.login-popup__button[disabled] { opacity: 0.5; }
.login-popup__button--cancel { border: 1rpx solid $brand-200; background: $brand-50; color: $brand-700; }
.login-popup__agreement { display: flex; align-items: center; justify-content: center; gap: 8rpx; margin-top: $space-3; font-size: $font-micro; color: $ink-500; }
.login-popup__check { display: flex; align-items: center; justify-content: center; width: 26rpx; height: 26rpx; border: 1rpx solid $line; border-radius: 50%; }
.login-popup__check--on { border-color: $brand-500; background: $brand-500; }
.login-popup__link { color: $brand-500; }
.login-popup__account { display: flex; align-items: center; justify-content: center; gap: 6rpx; margin-top: $space-3; padding-top: $space-3; border-top: 1rpx solid $line-soft; font-size: $font-caption; color: $ink-500; }
</style>
