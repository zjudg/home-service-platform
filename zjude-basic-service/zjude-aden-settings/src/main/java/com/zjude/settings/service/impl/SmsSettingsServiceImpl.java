package com.zjude.settings.service.impl;

import java.util.List;
import java.util.Map;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.zjude.integrated.sms.SmsConfigKeys;
import com.zjude.settings.service.IPageSettingsService;
import com.zjude.settings.service.SmsSettingsService;
import com.zjude.settings.service.SmsTemplateSettingsService;
import com.zjude.settings.domain.SmsTemplateConfig;
import com.zjude.system.domain.SysConfig;
import com.zjude.system.service.ISysConfigService;
import com.zjude.common.exception.ServiceException;

@Service
public class SmsSettingsServiceImpl implements SmsSettingsService
{
    @Resource
    private IPageSettingsService pageSettingsService;

    @Resource
    private ISysConfigService configService;

    @Resource
    private SmsTemplateSettingsService smsTemplateSettingsService;

    @Override
    public List<SysConfig> list()
    {
        return pageSettingsService.list("sms");
    }

    @Override
    public void save(Map<String, Object> settings, String username)
    {
        pageSettingsService.saveForm("sms", settings, username);
    }

    @Override
    public void validate()
    {
        if (!"1".equals(value(SmsConfigKeys.ALIYUN_STATUS)))
        {
            throw new ServiceException("短信通道未启用");
        }
        required(SmsConfigKeys.ALIYUN_ACCESS_KEY_ID, "阿里云短信 AccessKey");
        required(SmsConfigKeys.ALIYUN_ACCESS_KEY_SECRET, "阿里云短信 AccessKeySecret");
        required(SmsConfigKeys.ALIYUN_SIGN_NAME, "阿里云短信签名名称");
        List<SmsTemplateConfig> templates = smsTemplateSettingsService.listTemplates().stream()
                .filter(SmsTemplateConfig::isEnabled)
                .toList();
        if (!hasCodeTemplate(templates, "LOGIN_CODE"))
        {
            throw new ServiceException("请在模板管理中配置启用的登录验证码用户模板，并映射验证码变量");
        }
        if (!hasCodeTemplate(templates, "REGISTER_CODE"))
        {
            throw new ServiceException("请在模板管理中配置启用的注册验证码用户模板，并映射验证码变量");
        }
        if (templates.stream().anyMatch(template -> "ADMIN".equals(template.getRecipient())))
        {
            required(SmsConfigKeys.ALIYUN_ORDER_ADMIN_MOBILES, "管理员接收手机号");
        }
    }

    private boolean hasCodeTemplate(List<SmsTemplateConfig> templates, String event)
    {
        return templates.stream()
                .filter(template -> event.equals(template.getEvent()))
                .filter(template -> "USER".equals(template.getRecipient()))
                .anyMatch(this::mapsCode);
    }

    private boolean mapsCode(SmsTemplateConfig template)
    {
        try
        {
            JSONObject mapping = JSON.parseObject(template.getVariableMapping());
            return mapping != null && mapping.containsValue("code");
        }
        catch (Exception exception)
        {
            return false;
        }
    }

    private String value(String key)
    {
        return configService.selectConfigByKey(key);
    }

    private void required(String key, String name)
    {
        if (value(key) == null || value(key).isBlank())
        {
            throw new ServiceException(name + "不能为空");
        }
    }
}
