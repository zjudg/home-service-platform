import { reactive } from 'vue'

/** 全局登录弹层状态，避免未登录操作跳转到独立登录页。 */
export const loginPopup = reactive({
  visible: false,
  redirect: ''
})

export function openLoginPopup (redirect = '') {
  if (redirect) loginPopup.redirect = redirect
  loginPopup.visible = true
}

export function closeLoginPopup () {
  loginPopup.visible = false
  loginPopup.redirect = ''
}
