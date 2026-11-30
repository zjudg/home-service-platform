package com.zjude.settings.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import com.alibaba.fastjson2.JSON;
import com.zjude.common.exception.ServiceException;
import com.zjude.integrated.sms.SmsService;
import com.zjude.settings.domain.SmsTemplateConfig;
import com.zjude.settings.domain.SmsTemplateOptionInput;
import com.zjude.system.domain.SysConfig;
import com.zjude.system.service.ISysConfigService;

@ExtendWith(MockitoExtension.class)
class SmsTemplateSettingsServiceImplTest
{
    @Mock
    private ISysConfigService configService;

    @Mock
    private SmsService smsService;

    @InjectMocks
    private SmsTemplateSettingsServiceImpl service;

    @BeforeEach
    void setUp()
    {
        lenient().when(configService.selectConfigList(any(SysConfig.class))).thenReturn(List.of());
    }

    @Test
    void createTemplateStoresValidatedTemplateInExistingConfigStore()
    {
        SmsTemplateConfig template = template();

        SmsTemplateConfig created = service.createTemplate(template, "admin");

        assertThat(created.getId()).matches("[a-f0-9]{32}");
        assertThat(created.getVariableMapping()).isEqualTo("{\"productName\":\"service\"}");
        ArgumentCaptor<SysConfig> captor = ArgumentCaptor.forClass(SysConfig.class);
        verify(configService).insertConfig(captor.capture());
        assertThat(captor.getValue().getConfigKey()).isEqualTo(SmsTemplateSettingsServiceImpl.CONFIG_PREFIX + created.getId());
        assertThat(captor.getValue().getConfigValue()).contains("ORDER_CREATED", "SMS_12345678");
    }

    @Test
    void rejectsMalformedBusinessContextKeys()
    {
        SmsTemplateConfig template = template();
        template.setVariableMapping("{\"code\":\"login code\"}");

        assertThatThrownBy(() -> service.createTemplate(template, "admin"))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("字段标识");
        verify(configService, never()).insertConfig(any(SysConfig.class));
    }

    @Test
    void acceptsNewEventKeysAndAdditionalPhoneRecipients()
    {
        SmsTemplateConfig template = template();
        template.setEvent("INVOICE_READY");
        template.setRecipient("13800000001, 13800000002");

        SmsTemplateConfig created = service.createTemplate(template, "admin");

        assertThat(created.getEvent()).isEqualTo("INVOICE_READY");
        assertThat(created.getRecipient()).isEqualTo("13800000001,13800000002");
        verify(configService).insertConfig(any(SysConfig.class));
    }

    @Test
    void readsTemplateDropdownOptionsWithoutWritingDefaults()
    {
        var options = service.templateOptions();

        assertThat(options.get("events")).isEmpty();
        assertThat(options.get("recipients")).isEmpty();
        verify(configService, never()).insertConfig(any(SysConfig.class));
    }

    @Test
    void savesChineseSceneAndRecipientOptionsInConfigStore()
    {
        SmsTemplateOptionInput scene = new SmsTemplateOptionInput();
        scene.setType("EVENT");
        scene.setLabel("服务完成提醒");

        var savedScene = service.createTemplateOption(scene, "admin");

        assertThat(savedScene).containsEntry("label", "服务完成提醒")
                .containsEntry("value", "服务完成提醒")
                .containsEntry("system", "false");
        ArgumentCaptor<SysConfig> captor = ArgumentCaptor.forClass(SysConfig.class);
        verify(configService).insertConfig(captor.capture());
        assertThat(captor.getValue().getConfigValue()).contains("服务完成提醒");
        assertThat(captor.getValue().getConfigKey())
                .startsWith(SmsTemplateSettingsServiceImpl.OPTION_CONFIG_PREFIX + "EVENT.CUSTOM.");
    }

    @Test
    void savesRecipientPhoneGroupInConfigStore()
    {
        SmsTemplateOptionInput recipient = new SmsTemplateOptionInput();
        recipient.setType("RECIPIENT");
        recipient.setLabel("夜间值班人员");
        recipient.setRecipientMobiles("13800000001，13800000002");

        var savedRecipient = service.createTemplateOption(recipient, "admin");

        assertThat(savedRecipient).containsEntry("label", "夜间值班人员")
                .containsEntry("value", "13800000001,13800000002");
        ArgumentCaptor<SysConfig> captor = ArgumentCaptor.forClass(SysConfig.class);
        verify(configService).insertConfig(captor.capture());
        assertThat(captor.getValue().getConfigValue()).contains("13800000001,13800000002", "夜间值班人员");
    }

    @Test
    void sendsTestSmsUsingSelectedEnabledTemplateAndAliyunSmsService()
    {
        String id = "0123456789abcdef0123456789abcdef";
        SmsTemplateConfig configuredTemplate = template();
        configuredTemplate.setId(id);
        configuredTemplate.setVariableMapping("{\"productName\":\"service\",\"appointment\":\"time\"}");
        SysConfig row = new SysConfig();
        row.setConfigKey(SmsTemplateSettingsServiceImpl.CONFIG_PREFIX + id);
        row.setConfigValue(JSON.toJSONString(configuredTemplate));
        when(configService.selectConfigList(any(SysConfig.class))).thenReturn(List.of(row));

        service.testTemplate(id, "13800000000");

        verify(smsService).sendWithTemplateCode("13800000000", "SMS_12345678",
                Map.of("productName", "测试服务", "appointment", "2026-11-30 10:00"));
    }

    private SmsTemplateConfig template()
    {
        SmsTemplateConfig template = new SmsTemplateConfig();
        template.setName("预约提醒");
        template.setTemplateCode("SMS_12345678");
        template.setEvent("ORDER_CREATED");
        template.setRecipient("ADMIN");
        template.setVariableMapping("{\"productName\":\"service\"}");
        template.setEnabled(true);
        return template;
    }
}
