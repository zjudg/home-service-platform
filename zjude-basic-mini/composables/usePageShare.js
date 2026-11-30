import { onShareAppMessage } from '@dcloudio/uni-app'
import { useConfigStore } from '@/stores/config'
import { assetUrl } from '@/utils/assets'

function shareCover (configStore) {
  const banner = (configStore.home?.banners || []).find(item => item?.image || item?.imageUrl || item?.url)
  const image = configStore.shareCover || banner?.image || banner?.imageUrl || banner?.url
  // 分享封面只使用后台配置的 OSS 资源，不回退到本地临时/静态图片。
  return assetUrl(image || configStore.site?.mobileLogo)
}

/**
 * 为带悬浮分享按钮的页面配置统一小程序转发内容。
 * 分享统一落到公开首页，避免将订单、账户等私有页面链接转发给他人。
 */
export function usePageShare () {
  const configStore = useConfigStore()

  onShareAppMessage(() => {
    const shopName = String(configStore.site?.shopName || '妙洁家政').trim()
    return {
      title: `${shopName}｜专业家政上门服务`,
      path: '/pages/home/index',
      imageUrl: shareCover(configStore)
    }
  })
}
