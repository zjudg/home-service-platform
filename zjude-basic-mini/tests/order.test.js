import { describe, expect, it } from 'vitest'
import {
  canCancelOrder,
  canRefundOrder,
  isRefundCandidate,
  refundUnavailableReason
} from '../constants/order'

describe('order payment actions', () => {
  it('allows cancelling an unpaid active order', () => {
    expect(canCancelOrder({ orderStatus: '0', paymentStatus: '0' })).toBe(true)
  })

  it('does not allow cancelling a paid order', () => {
    expect(canCancelOrder({ orderStatus: '0', paymentStatus: '1' })).toBe(false)
  })

  it('allows refunds only for paid orders that have not started and are more than two hours away', () => {
    const now = new Date(2026, 10, 29, 9, 0).getTime()
    expect(canRefundOrder({
      orderStatus: '0',
      paymentStatus: '1',
      appointmentDate: '2026-11-29',
      slotName: '11:30-12:00'
    }, now)).toBe(true)
    expect(canRefundOrder({
      orderStatus: '4',
      paymentStatus: '1',
      appointmentDate: '2026-11-29',
      slotName: '11:30-12:00'
    }, now)).toBe(true)
  })

  it('rejects refunds at or inside the two-hour cutoff', () => {
    const exactlyTwoHoursBefore = new Date(2026, 10, 29, 9, 30).getTime()
    const lessThanTwoHoursBefore = new Date(2026, 10, 29, 9, 31).getTime()
    const order = {
      orderStatus: '0',
      paymentStatus: '1',
      appointmentDate: '2026-11-29',
      slotName: '11:30-12:00'
    }

    expect(canRefundOrder(order, exactlyTwoHoursBefore)).toBe(false)
    expect(canRefundOrder(order, lessThanTwoHoursBefore)).toBe(false)
    expect(isRefundCandidate(order)).toBe(true)
    expect(refundUnavailableReason(order, exactlyTwoHoursBefore)).toBe('距离预约开始不足2小时，不能申请退款')
  })

  it('rejects cancelled, started, finished, and unpaid orders', () => {
    const appointment = { appointmentDate: '2026-11-30', slotName: '11:30-12:00' }
    expect(canRefundOrder({ ...appointment, orderStatus: '3', paymentStatus: '1' })).toBe(false)
    expect(isRefundCandidate({ ...appointment, orderStatus: '3', paymentStatus: '1' })).toBe(false)
    expect(canRefundOrder({ ...appointment, orderStatus: '1', paymentStatus: '1' })).toBe(false)
    expect(canRefundOrder({ ...appointment, orderStatus: '2', paymentStatus: '1' })).toBe(false)
    expect(canRefundOrder({ orderStatus: '0', paymentStatus: '0' })).toBe(false)
  })

  it('does not offer another refund while one is processing or after it succeeds', () => {
    const order = {
      orderStatus: '0',
      paymentStatus: '1',
      appointmentDate: '2026-11-30',
      slotName: '11:30-12:00'
    }
    expect(canRefundOrder({ ...order, refundStatus: '0' })).toBe(false)
    expect(canRefundOrder({ ...order, refundStatus: '1' })).toBe(false)
    expect(canRefundOrder({ ...order, refundStatus: '2' })).toBe(false)
  })
})
