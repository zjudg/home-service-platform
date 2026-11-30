package com.zjude.integrated.sms;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;
import com.alibaba.fastjson2.JSON;
import com.zjude.system.domain.SysConfig;
import com.zjude.system.domain.ZjudgOrder;
import com.zjude.system.service.ISysConfigService;

class SmsTemplateDispatcherTest
{
    private final ISysConfigService configService = mock(ISysConfigService.class);
    private final AliyunSmsService aliyunSmsService = mock(AliyunSmsService.class);
    private final RedisTemplate<Object, Object> redisTemplate = mock(RedisTemplate.class);
    private final ValueOperations<Object, Object> valueOperations = mock(ValueOperations.class);
    private final SmsTemplateDispatcher dispatcher = new SmsTemplateDispatcher();

    @BeforeEach
    void setUp()
    {
        ReflectionTestUtils.setField(dispatcher, "configService", configService);
        ReflectionTestUtils.setField(dispatcher, "aliyunSmsService", aliyunSmsService);
        ReflectionTestUtils.setField(dispatcher, "redisTemplate", redisTemplate);
        when(configService.selectConfigByKey(SmsConfigKeys.ALIYUN_STATUS)).thenReturn("1");
        when(configService.selectConfigByKey(SmsConfigKeys.ALIYUN_ORDER_ADMIN_MOBILES)).thenReturn("13800000000");
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(any(), any(), any(Duration.class))).thenReturn(true);
    }

    @Test
    void sendsConfiguredTemplateOnOrderCreationWithMappedVariables()
    {
        SysConfig row = templateRow("ORDER_CREATED", "ADMIN", "SMS_12345678",
                "{\"productName\":\"service\",\"booking\":\"time\"}");
        when(configService.selectConfigList(any(SysConfig.class))).thenReturn(List.of(row));

        dispatcher.sendOrderCreated(order());

        verify(aliyunSmsService).sendWithTemplateCode(eq("13800000000"), eq("SMS_12345678"),
                eq(java.util.Map.of("productName", "深度保洁", "booking", "2026-12-01 09:00-11:00")));
    }

    @Test
    void sendsOnlyDynamicPaidTemplateWithoutLegacyFallback()
    {
        SysConfig row = templateRow("ORDER_PAID", "USER", "SMS_87654321", "{\"order\":\"orderNo\"}");
        when(configService.selectConfigList(any(SysConfig.class))).thenReturn(List.of(row));
        dispatcher.sendOrderPaid(order());

        verify(aliyunSmsService).sendWithTemplateCode(eq("13900000000"), eq("SMS_87654321"),
                eq(java.util.Map.of("order", "ZO_TEST")));
        org.mockito.Mockito.verifyNoMoreInteractions(aliyunSmsService);
    }

    @Test
    void sendsAtMostOneAppointmentSmsPerRecipientAcrossCreatedAndPaidEvents()
    {
        SysConfig created = templateRow("ORDER_CREATED", "USER", "SMS_CREATED", "{\"order\":\"orderNo\"}");
        SysConfig paid = templateRow("ORDER_PAID", "USER", "SMS_PAID", "{\"order\":\"orderNo\"}");
        when(configService.selectConfigList(any(SysConfig.class))).thenReturn(List.of(created, paid));
        when(valueOperations.setIfAbsent(any(), any(), any(Duration.class))).thenReturn(true, false);

        dispatcher.sendOrderCreated(order());
        dispatcher.sendOrderPaid(order());

        verify(aliyunSmsService).sendWithTemplateCode(eq("13900000000"), eq("SMS_CREATED"),
                eq(java.util.Map.of("order", "ZO_TEST")));
        org.mockito.Mockito.verifyNoMoreInteractions(aliyunSmsService);
    }

    @Test
    void dispatchesCustomEventToConfiguredAdditionalPhoneRecipients()
    {
        SysConfig row = templateRow("INVOICE_READY", "13800000001,13800000002", "SMS_12345678",
                "{\"order\":\"orderNo\"}");
        when(configService.selectConfigList(any(SysConfig.class))).thenReturn(List.of(row));

        dispatcher.sendEvent("INVOICE_READY", order().getPhone(), java.util.Map.of("orderNo", "ZO_TEST"));

        verify(aliyunSmsService).sendWithTemplateCode(eq("13800000001"), eq("SMS_12345678"),
                eq(java.util.Map.of("order", "ZO_TEST")));
        verify(aliyunSmsService).sendWithTemplateCode(eq("13800000002"), eq("SMS_12345678"),
                eq(java.util.Map.of("order", "ZO_TEST")));
    }

    @Test
    void sendsLoginCodeThroughManagedTemplate()
    {
        SysConfig row = templateRow("LOGIN_CODE", "USER", "SMS_00001111", "{\"code\":\"code\"}");
        when(configService.selectConfigList(any(SysConfig.class))).thenReturn(List.of(row));

        dispatcher.sendCode("LOGIN_CODE", "13900000000", "246810");

        verify(aliyunSmsService).sendWithTemplateCode(eq("13900000000"), eq("SMS_00001111"),
                eq(java.util.Map.of("code", "246810")));
    }

    private SysConfig templateRow(String event, String recipient, String code, String mapping)
    {
        SysConfig config = new SysConfig();
        String id = "1234567890abcdef1234567890abcdef";
        config.setConfigKey(SmsConfigKeys.DYNAMIC_TEMPLATE_PREFIX + id);
        config.setConfigValue("{\"id\":\"" + id + "\",\"name\":\"test\",\"templateCode\":\"" + code
                + "\",\"event\":\"" + event + "\",\"recipient\":\"" + recipient
                + "\",\"variableMapping\":" + JSON.toJSONString(mapping) + ",\"enabled\":true}");
        return config;
    }

    private ZjudgOrder order()
    {
        ZjudgOrder order = new ZjudgOrder();
        order.setOrderNo("ZO_TEST");
        order.setPhone("13900000000");
        order.setServiceName("深度保洁");
        order.setAppointmentDate(Date.valueOf("2026-12-01"));
        order.setSlotName("09:00-11:00");
        order.setAmount(new BigDecimal("120.00"));
        order.setUserInfo("李女士");
        order.setAddress("汉中市汉台区");
        return order;
    }
}
