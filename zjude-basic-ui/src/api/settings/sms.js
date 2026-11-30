import { createPageSettingsApi } from './index'
import request from '@/utils/request'

export const { listConfig, saveConfig } = createPageSettingsApi('sms')

export function validateSms () {
  return request({
    url: '/manage/settings/sms/validate',
    method: 'put'
  })
}

export function testSms (data) {
  return request({
    url: '/manage/settings/sms/test',
    method: 'put',
    data
  })
}

export function listSmsTemplates () {
  return request({
    url: '/manage/settings/sms/templates',
    method: 'get'
  })
}

export function listSmsTemplateOptions () {
  return request({
    url: '/manage/settings/sms/templates/options',
    method: 'get'
  })
}

export function createSmsTemplateOption (data) {
  return request({
    url: '/manage/settings/sms/templates/options',
    method: 'post',
    data
  })
}

export function deleteSmsTemplateOption (type, id) {
  return request({
    url: `/manage/settings/sms/templates/options/${type}/${id}`,
    method: 'delete'
  })
}

export function createSmsTemplate (data) {
  return request({
    url: '/manage/settings/sms/templates',
    method: 'post',
    data
  })
}

export function updateSmsTemplate (id, data) {
  return request({
    url: `/manage/settings/sms/templates/${id}`,
    method: 'put',
    data
  })
}

export function deleteSmsTemplate (id) {
  return request({
    url: `/manage/settings/sms/templates/${id}`,
    method: 'delete'
  })
}
