<template>
  <view class="floating-actions">
    <button
      v-if="miniProgramContactEnabled"
      class="floating-action"
      aria-label="联系客服"
      open-type="contact"
      session-from="floating-customer-service"
    >
      <uni-icons
        type="headphones"
        size="22"
        color="#e06a3d"
      />
    </button>
    <button
      v-else
      class="floating-action"
      aria-label="联系客服"
      @click="contactVisible = true"
    >
      <uni-icons
        type="headphones"
        size="22"
        color="#e06a3d"
      />
    </button>
    <button
      v-if="shareEnabled"
      class="floating-action"
      open-type="share"
      aria-label="分享小程序"
    >
      <view
        class="share-icon"
        aria-hidden="true"
      >
        <view
          class="share-line share-line--top"
          :style="{ backgroundColor: shareColor }"
        />
        <view
          class="share-line share-line--bottom"
          :style="{ backgroundColor: shareColor }"
        />
        <view
          class="share-node share-node--left"
          :style="{ backgroundColor: shareColor }"
        />
        <view
          class="share-node share-node--top"
          :style="{ backgroundColor: shareColor }"
        />
        <view
          class="share-node share-node--bottom"
          :style="{ backgroundColor: shareColor }"
        />
      </view>
    </button>

    <ContactSheet
      v-if="!miniProgramContactEnabled"
      v-model:visible="contactVisible"
      :phone="supportPhone"
      :hours="supportHours"
      :qr-code="supportQrCode"
    />
  </view>
</template>

<script setup>
import { computed, ref } from 'vue'
import uniIcons from '@dcloudio/uni-ui/lib/uni-icons/uni-icons.vue'
import ContactSheet from '@/components/ContactSheet.vue'
import { useConfigStore } from '@/stores/config'
import { assetUrl } from '@/utils/assets'
import { isWeixin } from '@/utils/platform'

const configStore = useConfigStore()
const contactVisible = ref(false)
const miniProgramContactEnabled = computed(() => isWeixin())
const shareEnabled = miniProgramContactEnabled
const shareColor = '#e06a3d'
const supportPhone = computed(() => String(configStore.site?.servicePhone || '').trim())
const supportHours = computed(() => String(configStore.site?.serviceHours || '').trim())
const supportQrCode = computed(() => assetUrl(configStore.site?.serviceQrCode || ''))
</script>

<style lang="scss" scoped>
.floating-actions {
  position: fixed;
  right: 20rpx;
  bottom: calc(150rpx + env(safe-area-inset-bottom));
  z-index: 30;
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}

.floating-action {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 82rpx;
  height: 82rpx;
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.96);
  box-shadow: 0 6rpx 22rpx rgba(31, 28, 26, 0.16);
}

.floating-action::after { border: 0; }
.floating-action:active { transform: scale(0.94); }

.share-icon {
  position: relative;
  width: 40rpx;
  height: 40rpx;
}

.share-node {
  position: absolute;
  z-index: 1;
  width: 12rpx;
  height: 12rpx;
  border-radius: 50%;
}

.share-node--left { left: 2rpx; top: 14rpx; }
.share-node--top { left: 27rpx; top: 1rpx; }
.share-node--bottom { left: 27rpx; top: 27rpx; }

.share-line {
  position: absolute;
  left: 10rpx;
  width: 19rpx;
  height: 3rpx;
  border-radius: 3rpx;
  transform-origin: left center;
}

.share-line--top { top: 16rpx; transform: rotate(-29deg); }
.share-line--bottom { top: 22rpx; transform: rotate(29deg); }
</style>
