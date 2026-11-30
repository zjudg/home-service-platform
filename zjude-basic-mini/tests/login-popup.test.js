import { beforeEach, describe, expect, it } from 'vitest'
import { closeLoginPopup, loginPopup, openLoginPopup } from '../utils/login-popup'

describe('global login popup', () => {
  beforeEach(() => closeLoginPopup())

  it('opens without navigating and preserves a safe return target', () => {
    openLoginPopup('/pages/orders/index')

    expect(loginPopup.visible).toBe(true)
    expect(loginPopup.redirect).toBe('/pages/orders/index')
  })

  it('closes and clears its return target', () => {
    openLoginPopup('/pages/orders/index')
    closeLoginPopup()

    expect(loginPopup.visible).toBe(false)
    expect(loginPopup.redirect).toBe('')
  })
})
