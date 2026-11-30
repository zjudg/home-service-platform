package com.zjude.integrated.sms;

import java.text.SimpleDateFormat;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.zjude.common.exception.ServiceException;
import com.zjude.common.utils.StringUtils;
import com.zjude.system.domain.SysConfig;
import com.zjude.system.domain.ZjudgOrder;
import com.zjude.system.service.ISysConfigService;

/** Sends SMS templates configured for supported order events. */
@Service
public class SmsTemplateDispatcher
{
    public static final String EVENT_ORDER_CREATED = "ORDER_CREATED";
    public static final String EVENT_ORDER_PAID = "ORDER_PAID";

    private static final Logger log = LoggerFactory.getLogger(SmsTemplateDispatcher.class);

    @Resource
    private ISysConfigService configService;

    @Resource
    private AliyunSmsService aliyunSmsService;

    @Resource
    private RedisTemplate<Object, Object> redisTemplate;

    public void sendOrderCreated(ZjudgOrder order)
    {
        sendOrderEvent(EVENT_ORDER_CREATED, order);
    }

    public void sendOrderPaid(ZjudgOrder order)
    {
        sendOrderEvent(EVENT_ORDER_PAID, order);
    }

    /** Dispatches templates for any business event key published by the caller. */
    public void sendEvent(String event, String userMobile, Map<String, String> context)
    {
        if (!"1".equals(config(SmsConfigKeys.ALIYUN_STATUS)))
        {
            return;
        }
        List<JSONObject> templates = activeTemplates(event);
        if (templates.isEmpty())
        {
            return;
        }
        dispatchTemplates(templates, userMobile, context);
    }

    /** Dispatches an authentication-code template to the supplied user. */
    public void sendCode(String event, String mobile, String code)
    {
        if (!"1".equals(config(SmsConfigKeys.ALIYUN_STATUS)))
        {
            throw new ServiceException("短信通道未启用");
        }
        List<JSONObject> templates = activeTemplates(event).stream()
                .filter(item -> "USER".equals(item.getString("recipient")))
                .toList();
        if (templates.isEmpty())
        {
            throw new ServiceException("未配置已启用的短信模板：" + event);
        }
        Map<String, String> context = Map.of("code", code);
        for (JSONObject template : templates)
        {
            aliyunSmsService.sendWithTemplateCode(mobile, template.getString("templateCode"),
                    templateParams(template.getString("variableMapping"), context));
        }
    }

    private void sendOrderEvent(String event, ZjudgOrder order)
    {
        if (order == null || !"1".equals(config(SmsConfigKeys.ALIYUN_STATUS)))
        {
            return;
        }

        String orderKey = StringUtils.isEmpty(order.getOrderNo()) ? order.getOrderId() : order.getOrderNo();
        dispatchOrderTemplates(activeTemplates(event), order.getPhone(), context(order), orderKey);
    }

    /**
     * Limit each recipient to one appointment SMS across the order-created and order-paid events.
     * This prevents a customer/admin from receiving duplicate notices when both templates target
     * the same phone number.
     */
    private void dispatchOrderTemplates(List<JSONObject> templates, String userMobile,
            Map<String, String> context, String orderKey)
    {
        if (StringUtils.isEmpty(orderKey))
        {
            dispatchTemplates(templates, userMobile, context);
            return;
        }
        for (JSONObject template : templates)
        {
            String recipient = template.getString("recipient");
            List<String> mobiles;
            if ("USER".equals(recipient))
            {
                mobiles = StringUtils.isEmpty(userMobile) ? List.of() : List.of(userMobile.trim());
            }
            else if ("ADMIN".equals(recipient))
            {
                mobiles = adminMobiles();
            }
            else
            {
                mobiles = recipientMobiles(recipient);
            }

            for (String mobile : mobiles)
            {
                if (claimOrderRecipient(orderKey, mobile))
                {
                    dispatchToMobile(List.of(template), mobile, context);
                }
            }
        }
    }

    private boolean claimOrderRecipient(String orderKey, String mobile)
    {
        String normalizedMobile = mobile == null ? "" : mobile.trim();
        String mobileHash = DigestUtils.md5DigestAsHex(normalizedMobile.getBytes(StandardCharsets.UTF_8));
        String key = "sms:order:recipient:" + orderKey + ":" + mobileHash;
        try
        {
            // Keep a recipient/order claim long enough to span retries and normal order lifecycle.
            return Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, "1", Duration.ofDays(180)));
        }
        catch (Exception exception)
        {
            // Notification infrastructure must never block order creation/payment.
            log.warn("订单短信去重暂不可用 orderNo={}，继续尝试发送", orderKey, exception);
            return true;
        }
    }

    private void dispatchTemplates(List<JSONObject> templates, String userMobile, Map<String, String> context)
    {
        for (JSONObject template : templates)
        {
            String recipient = template.getString("recipient");
            if ("USER".equals(recipient))
            {
                dispatchToMobile(List.of(template), userMobile, context);
            }
            else if ("ADMIN".equals(recipient))
            {
                dispatchToMobile(List.of(template), adminMobiles(), context);
            }
            else
            {
                dispatchToMobile(List.of(template), recipientMobiles(recipient), context);
            }
        }
    }

    private void dispatchToMobile(List<JSONObject> templates, String mobile, Map<String, String> context)
    {
        if (StringUtils.isEmpty(mobile))
        {
            return;
        }
        dispatchToMobile(templates, List.of(mobile), context);
    }

    private void dispatchToMobile(List<JSONObject> templates, List<String> mobiles, Map<String, String> context)
    {
        for (JSONObject template : templates)
        {
            Map<String, String> params = templateParams(template.getString("variableMapping"), context);
            String code = template.getString("templateCode");
            String name = template.getString("name");
            for (String mobile : mobiles)
            {
                sendSafely(mobile, code, params, name);
            }
        }
    }

    private List<JSONObject> activeTemplates(String event)
    {
        SysConfig query = new SysConfig();
        query.setConfigKey(SmsConfigKeys.DYNAMIC_TEMPLATE_PREFIX);
        List<JSONObject> result = new ArrayList<>();
        for (SysConfig row : configService.selectConfigList(query))
        {
            if (row.getConfigKey() == null || !row.getConfigKey().startsWith(SmsConfigKeys.DYNAMIC_TEMPLATE_PREFIX))
            {
                continue;
            }
            try
            {
                JSONObject item = JSON.parseObject(row.getConfigValue());
                if (item == null || !item.getBooleanValue("enabled") || !event.equals(item.getString("event")))
                {
                    continue;
                }
                result.add(item);
            }
            catch (Exception exception)
            {
                log.warn("短信模板配置读取失败 configId={}", row.getConfigId(), exception);
            }
        }
        return result;
    }

    private Map<String, String> context(ZjudgOrder order)
    {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("service", truncate(order.getServiceName(), 20));
        values.put("time", truncate(formatAppointment(order), 30));
        values.put("orderNo", truncate(order.getOrderNo(), 30));
        values.put("amount", order.getAmount() == null ? "-" : order.getAmount().stripTrailingZeros().toPlainString());
        values.put("buyer", truncate(order.getUserInfo(), 20));
        values.put("phone", truncate(order.getPhone(), 11));
        values.put("address", truncate(order.getAddress(), 30));
        return values;
    }

    private Map<String, String> templateParams(String rawMapping, Map<String, String> context)
    {
        Map<String, String> params = new LinkedHashMap<>();
        if (StringUtils.isEmpty(rawMapping))
        {
            return params;
        }
        try
        {
            JSONObject mapping = JSON.parseObject(rawMapping);
            if (mapping == null)
            {
                return params;
            }
            for (Map.Entry<String, Object> entry : mapping.entrySet())
            {
                if (entry.getValue() instanceof String source && context.containsKey(source))
                {
                    params.put(entry.getKey(), context.get(source));
                }
            }
        }
        catch (Exception exception)
        {
            log.warn("短信模板变量映射无效，已跳过该短信");
        }
        return params;
    }

    private List<String> adminMobiles()
    {
        String configured = config(SmsConfigKeys.ALIYUN_ORDER_ADMIN_MOBILES);
        if (StringUtils.isEmpty(configured))
        {
            return List.of();
        }
        return java.util.Arrays.stream(configured.split("[,，;；\\s]+"))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .distinct()
                .toList();
    }

    private List<String> recipientMobiles(String recipients)
    {
        if (StringUtils.isEmpty(recipients))
        {
            return List.of();
        }
        return java.util.Arrays.stream(recipients.split("[,，;；\\s]+"))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .distinct()
                .toList();
    }

    private void sendSafely(String mobile, String templateCode, Map<String, String> params, String templateName)
    {
        if (StringUtils.isEmpty(mobile) || StringUtils.isEmpty(templateCode))
        {
            return;
        }
        try
        {
            aliyunSmsService.sendWithTemplateCode(mobile, templateCode, params);
        }
        catch (Exception exception)
        {
            log.warn("订单短信发送失败 eventTemplate={}", templateName, exception);
        }
    }

    private String config(String key)
    {
        String value = configService.selectConfigByKey(key);
        return value == null ? "" : value.trim();
    }

    private String formatAppointment(ZjudgOrder order)
    {
        String date = order.getAppointmentDate() == null
                ? "预约时间待确认" : new SimpleDateFormat("yyyy-MM-dd").format(order.getAppointmentDate());
        return StringUtils.isEmpty(order.getSlotName()) ? date : date + " " + order.getSlotName();
    }

    private String truncate(String value, int maxLength)
    {
        if (value == null || value.isBlank())
        {
            return "-";
        }
        String normalized = value.trim();
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
    }
}
