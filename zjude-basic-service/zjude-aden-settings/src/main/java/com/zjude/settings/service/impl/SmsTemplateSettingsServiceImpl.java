package com.zjude.settings.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.zjude.common.exception.ServiceException;
import com.zjude.integrated.sms.SmsConfigKeys;
import com.zjude.integrated.sms.SmsService;
import com.zjude.settings.domain.SmsTemplateConfig;
import com.zjude.settings.domain.SmsTemplateOptionInput;
import com.zjude.settings.service.SmsTemplateSettingsService;
import com.zjude.system.domain.SysConfig;
import com.zjude.system.service.ISysConfigService;

@Service
public class SmsTemplateSettingsServiceImpl implements SmsTemplateSettingsService
{
    public static final String CONFIG_PREFIX = SmsConfigKeys.DYNAMIC_TEMPLATE_PREFIX;
    public static final String OPTION_CONFIG_PREFIX = "sms.aliyun.templateOption.";
    private static final int MAX_CONFIG_VALUE_LENGTH = 500;
    private static final int MAX_TEMPLATES = 30;
    private static final Pattern EVENT_CODE = Pattern.compile("^[\\p{L}][\\p{L}\\p{N}_. -]{0,63}$");
    private static final Pattern CONTEXT_KEY = Pattern.compile("^[A-Za-z][A-Za-z0-9_.-]{0,63}$");
    private static final Pattern MOBILE_NUMBER = Pattern.compile("^\\+?[0-9]{6,20}$");
    private static final Pattern VARIABLE_NAME = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,34}$");

    @Resource
    private ISysConfigService configService;

    @Resource
    private SmsService smsService;

    @Override
    public List<SmsTemplateConfig> listTemplates()
    {
        return configRows().stream()
                .map(this::parse)
                .sorted((left, right) -> {
                    int eventOrder = left.getEvent().compareTo(right.getEvent());
                    return eventOrder == 0 ? left.getName().compareToIgnoreCase(right.getName()) : eventOrder;
                })
                .collect(Collectors.toList());
    }

    @Override
    public Map<String, List<Map<String, String>>> templateOptions()
    {
        List<Map<String, String>> events = readOptions("EVENT");
        List<Map<String, String>> recipients = readOptions("RECIPIENT");
        return Map.of("events", events, "recipients", recipients);
    }

    private List<Map<String, String>> readOptions(String type)
    {
        String prefix = OPTION_CONFIG_PREFIX + type + ".";
        return optionConfigRows(prefix).stream()
                .map(this::parseOption)
                .filter(option -> option != null && "true".equals(option.get("enabled")))
                .map(option -> Map.of(
                        "id", option.get("id"),
                        "type", option.get("type"),
                        "value", option.get("value"),
                        "label", option.get("label"),
                        "system", option.get("system")))
                .sorted((left, right) -> left.get("value").compareTo(right.get("value")))
                .collect(Collectors.toList());
    }

    private List<SysConfig> optionConfigRows(String prefix)
    {
        SysConfig query = new SysConfig();
        query.setConfigKey(prefix);
        return configService.selectConfigList(query).stream()
                .filter(item -> item.getConfigKey() != null && item.getConfigKey().startsWith(prefix))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private Map<String, String> parseOption(SysConfig row)
    {
        try
        {
            JSONObject config = JSON.parseObject(row.getConfigValue());
            if (config == null || config.getString("value") == null || config.getString("label") == null)
            {
                return null;
            }
            Map<String, String> option = new java.util.HashMap<>();
            option.put("id", config.getString("id") == null ? row.getConfigKey().substring(row.getConfigKey().lastIndexOf('.') + 1) : config.getString("id"));
            option.put("type", config.getString("type"));
            option.put("value", config.getString("value"));
            option.put("label", config.getString("label"));
            option.put("enabled", config.getBooleanValue("enabled") ? "true" : "false");
            option.put("system", config.getBooleanValue("system") ? "true" : "false");
            return option;
        }
        catch (Exception exception)
        {
            throw new ServiceException("短信模板下拉选项配置损坏，请检查配置记录 " + row.getConfigKey());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, String> createTemplateOption(SmsTemplateOptionInput input, String username)
    {
        if (input == null || (!"EVENT".equals(input.getType()) && !"RECIPIENT".equals(input.getType())))
        {
            throw new ServiceException("请选择要添加的选项类型");
        }
        String label = trim(input.getLabel());
        if (label.isEmpty() || label.length() > 60)
        {
            throw new ServiceException("选项名称不能为空且不能超过60个字符");
        }

        String value;
        if ("EVENT".equals(input.getType()))
        {
            value = label;
            if (!EVENT_CODE.matcher(value).matches())
            {
                throw new ServiceException("场景名称请使用中文、字母、数字、空格、点、短横线或下划线");
            }
        }
        else
        {
            value = normalizeRecipient(input.getRecipientMobiles());
            if ("USER".equals(value) || "ADMIN".equals(value))
            {
                throw new ServiceException("该接收对象已经是系统内置选项");
            }
        }

        String prefix = OPTION_CONFIG_PREFIX + input.getType() + ".";
        List<SysConfig> rows = optionConfigRows(prefix);
        if (rows.size() >= 50)
        {
            throw new ServiceException("下拉选项最多只能配置50项");
        }
        boolean duplicated = rows.stream().map(this::parseOption).anyMatch(item -> item != null
                && (label.equals(item.get("label")) || value.equals(item.get("value"))));
        if (duplicated)
        {
            throw new ServiceException("相同名称或接收内容的选项已存在");
        }

        String id = UUID.randomUUID().toString().replace("-", "");
        SysConfig row = new SysConfig();
        row.setConfigName("短信模板选项-" + label);
        row.setConfigKey(prefix + "CUSTOM." + id);
        row.setConfigValue(JSON.toJSONString(Map.of(
                "id", id,
                "type", input.getType(),
                "value", value,
                "label", label,
                "enabled", true,
                "system", false)));
        row.setConfigType("N");
        row.setCreateBy(username);
        row.setRemark("短信模板自定义下拉选项");
        configService.insertConfig(row);
        return Map.of("id", id, "type", input.getType(), "value", value, "label", label, "system", "false");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTemplateOption(String type, String id)
    {
        if ((!"EVENT".equals(type) && !"RECIPIENT".equals(type)) || id == null || !id.matches("^[a-fA-F0-9]{32}$"))
        {
            throw new ServiceException("短信模板选项编号不合法");
        }
        String prefix = OPTION_CONFIG_PREFIX + type + ".";
        SysConfig row = optionConfigRows(prefix).stream()
                .filter(item -> (prefix + "CUSTOM." + id).equals(item.getConfigKey()))
                .findFirst()
                .orElseThrow(() -> new ServiceException("该选项不存在或属于系统内置选项"));
        Map<String, String> option = parseOption(row);
        if ("true".equals(option.get("system")))
        {
            throw new ServiceException("系统内置选项不能删除");
        }
        boolean inUse = configRows().stream().map(this::parse).anyMatch(template ->
                ("EVENT".equals(type) && option.get("value").equals(template.getEvent()))
                        || ("RECIPIENT".equals(type) && option.get("value").equals(template.getRecipient())));
        if (inUse)
        {
            throw new ServiceException("该选项已被短信模板使用，请先修改或删除对应模板");
        }
        configService.deleteConfigByIds(new Long[] { row.getConfigId() });
    }

    @Override
    public void testTemplate(String id, String mobile)
    {
        if (mobile == null || !mobile.trim().matches("^1\\d{10}$"))
        {
            throw new ServiceException("测试手机号格式不正确");
        }
        SmsTemplateConfig template = parse(requireConfig(id));
        if (!template.isEnabled())
        {
            throw new ServiceException("请先启用要测试的短信模板");
        }

        Map<String, String> sampleContext = Map.of(
                "code", "123456",
                "service", "测试服务",
                "time", "2026-11-30 10:00",
                "orderNo", "SMS_TEST_001",
                "amount", "1.00",
                "buyer", "测试用户",
                "phone", mobile.trim(),
                "address", "测试地址");
        JSONObject mapping = JSON.parseObject(template.getVariableMapping());
        Map<String, String> parameters = new java.util.LinkedHashMap<>();
        if (mapping != null)
        {
            for (Map.Entry<String, Object> entry : mapping.entrySet())
            {
                Object source = entry.getValue();
                if (!(source instanceof String key) || !sampleContext.containsKey(key))
                {
                    throw new ServiceException("模板变量映射包含暂不支持测试的业务数据");
                }
                parameters.put(entry.getKey(), sampleContext.get(key));
            }
        }
        smsService.sendWithTemplateCode(mobile.trim(), template.getTemplateCode(), parameters);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SmsTemplateConfig createTemplate(SmsTemplateConfig template, String username)
    {
        List<SysConfig> rows = configRows();
        if (rows.size() >= MAX_TEMPLATES)
        {
            throw new ServiceException("最多只能配置" + MAX_TEMPLATES + "条短信模板");
        }
        SmsTemplateConfig clean = normalizeAndValidate(template);
        if (duplicateCode(rows, clean, null))
        {
            throw new ServiceException("相同业务场景和接收对象下不能重复添加相同模板编号");
        }
        clean.setId(UUID.randomUUID().toString().replace("-", ""));
        SysConfig config = new SysConfig();
        config.setConfigName(configName(clean));
        config.setConfigKey(CONFIG_PREFIX + clean.getId());
        config.setConfigValue(serialize(clean));
        config.setConfigType("N");
        config.setCreateBy(username);
        config.setRemark("阿里云短信模板配置");
        configService.insertConfig(config);
        return clean;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SmsTemplateConfig updateTemplate(String id, SmsTemplateConfig template, String username)
    {
        SysConfig row = requireConfig(id);
        SmsTemplateConfig clean = normalizeAndValidate(template);
        clean.setId(id);
        List<SysConfig> rows = configRows();
        if (duplicateCode(rows, clean, id))
        {
            throw new ServiceException("相同业务场景和接收对象下不能重复添加相同模板编号");
        }
        row.setConfigName(configName(clean));
        row.setConfigValue(serialize(clean));
        row.setUpdateBy(username);
        configService.updateConfig(row);
        return clean;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTemplate(String id)
    {
        SysConfig row = requireConfig(id);
        configService.deleteConfigByIds(new Long[] { row.getConfigId() });
    }

    private List<SysConfig> configRows()
    {
        SysConfig query = new SysConfig();
        query.setConfigKey(CONFIG_PREFIX);
        return configService.selectConfigList(query).stream()
                .filter(item -> item.getConfigKey() != null && item.getConfigKey().startsWith(CONFIG_PREFIX))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private SysConfig requireConfig(String id)
    {
        if (id == null || !id.matches("^[a-fA-F0-9]{32}$"))
        {
            throw new ServiceException("短信模板编号不合法");
        }
        return configRows().stream()
                .filter(item -> item.getConfigKey().equals(CONFIG_PREFIX + id))
                .findFirst()
                .orElseThrow(() -> new ServiceException("短信模板不存在或已删除"));
    }

    private SmsTemplateConfig normalizeAndValidate(SmsTemplateConfig source)
    {
        if (source == null)
        {
            throw new ServiceException("短信模板不能为空");
        }
        SmsTemplateConfig clean = new SmsTemplateConfig();
        clean.setName(trim(source.getName()));
        clean.setTemplateCode(trim(source.getTemplateCode()));
        clean.setEvent(trim(source.getEvent()));
        clean.setRecipient(normalizeRecipient(source.getRecipient()));
        clean.setEnabled(source.isEnabled());
        clean.setVariableMapping(trim(source.getVariableMapping()));
        if (clean.getVariableMapping().isEmpty())
        {
            clean.setVariableMapping("{}");
        }
        if (clean.getName().isEmpty() || clean.getName().length() > 60)
        {
            throw new ServiceException("模板名称不能为空且不能超过60个字符");
        }
        if (!clean.getTemplateCode().matches("^SMS_[A-Za-z0-9_]{3,60}$"))
        {
            throw new ServiceException("模板编号格式不正确，应为阿里云 SMS_ 开头的模板编号");
        }
        if (!EVENT_CODE.matcher(clean.getEvent()).matches())
        {
            throw new ServiceException("触发事件标识格式不正确，只能使用字母、数字、点、下划线和短横线");
        }
        validateVariableMapping(clean.getVariableMapping());
        serialize(clean);
        return clean;
    }

    private String normalizeRecipient(String value)
    {
        String recipient = trim(value);
        if ("USER".equalsIgnoreCase(recipient))
        {
            return "USER";
        }
        if ("ADMIN".equalsIgnoreCase(recipient))
        {
            return "ADMIN";
        }
        String[] mobiles = recipient.split("[,，;；\\s]+");
        List<String> normalized = new ArrayList<>();
        for (String mobile : mobiles)
        {
            String number = mobile.trim();
            if (!number.isEmpty() && !MOBILE_NUMBER.matcher(number).matches())
            {
                throw new ServiceException("接收对象请填写 USER、ADMIN 或有效手机号（多个手机号用逗号分隔）");
            }
            if (!number.isEmpty() && !normalized.contains(number))
            {
                normalized.add(number);
            }
        }
        if (normalized.isEmpty())
        {
            throw new ServiceException("请填写接收对象：USER、ADMIN 或手机号");
        }
        return String.join(",", normalized);
    }

    private void validateVariableMapping(String raw)
    {
        JSONObject mapping;
        try
        {
            mapping = JSON.parseObject(raw);
        }
        catch (Exception exception)
        {
            throw new ServiceException("变量映射必须是合法的 JSON 对象");
        }
        if (mapping == null)
        {
            throw new ServiceException("变量映射必须是 JSON 对象，例如 {\"service\":\"service\"}");
        }
        if (mapping.size() > 10)
        {
            throw new ServiceException("单个模板最多配置10个变量");
        }
        for (Map.Entry<String, Object> entry : mapping.entrySet())
        {
            Object value = entry.getValue();
            if (!VARIABLE_NAME.matcher(entry.getKey()).matches())
            {
                throw new ServiceException("阿里云模板变量名只能由英文字母、数字和下划线组成，且以字母开头");
            }
            if (!(value instanceof String source) || !CONTEXT_KEY.matcher(source).matches())
            {
                throw new ServiceException("变量映射右侧需填写有效的业务上下文字段标识");
            }
        }
    }

    private boolean duplicateCode(List<SysConfig> rows, SmsTemplateConfig candidate, String excludeId)
    {
        return rows.stream().filter(row -> excludeId == null || !row.getConfigKey().equals(CONFIG_PREFIX + excludeId))
                .map(this::parse)
                .anyMatch(item -> item.isEnabled() && candidate.isEnabled()
                        && item.getEvent().equals(candidate.getEvent())
                        && item.getRecipient().equals(candidate.getRecipient())
                        && item.getTemplateCode().equalsIgnoreCase(candidate.getTemplateCode()));
    }

    private SmsTemplateConfig parse(SysConfig row)
    {
        try
        {
            SmsTemplateConfig template = JSON.parseObject(row.getConfigValue(), SmsTemplateConfig.class);
            if (template == null || template.getId() == null
                    || !row.getConfigKey().equals(CONFIG_PREFIX + template.getId()))
            {
                throw new IllegalArgumentException("Invalid template configuration");
            }
            return template;
        }
        catch (Exception exception)
        {
            throw new ServiceException("短信模板配置损坏，请编辑或删除对应模板后重试");
        }
    }

    private String serialize(SmsTemplateConfig template)
    {
        String value = JSON.toJSONString(template);
        if (value.length() > MAX_CONFIG_VALUE_LENGTH)
        {
            throw new ServiceException("模板配置内容过长，请缩短变量映射");
        }
        return value;
    }

    private String configName(SmsTemplateConfig template)
    {
        return "短信模板-" + template.getName();
    }

    private String trim(String value)
    {
        return value == null ? "" : value.trim();
    }
}
