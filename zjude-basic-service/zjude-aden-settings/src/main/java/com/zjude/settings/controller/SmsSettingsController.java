package com.zjude.settings.controller;

import java.util.List;
import java.util.Map;
import jakarta.annotation.Resource;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.zjude.common.annotation.Log;
import com.zjude.common.core.controller.BaseController;
import com.zjude.common.core.domain.AjaxResult;
import com.zjude.common.core.page.TableDataInfo;
import com.zjude.common.enums.BusinessType;
import com.zjude.settings.service.SmsSettingsService;
import com.zjude.settings.domain.SmsTemplateConfig;
import com.zjude.settings.domain.SmsTemplateOptionInput;
import com.zjude.settings.service.SmsTemplateSettingsService;
import com.zjude.system.domain.SysConfig;

@RestController
@RequestMapping("/manage/settings/sms")
public class SmsSettingsController extends BaseController
{
    @Resource
    private SmsSettingsService smsSettingsService;

    @Resource
    private SmsTemplateSettingsService smsTemplateSettingsService;

    @PreAuthorize("@ss.hasPerm('settings:sms:list')")
    @GetMapping("/config/list")
    public TableDataInfo list()
    {
        List<SysConfig> configs = smsSettingsService.list();
        return getDataTable(configs);
    }

    @PreAuthorize("@ss.hasPerm('settings:sms:edit')")
    @Log(title = "短信配置", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult save(@RequestBody Map<String, Object> settings)
    {
        smsSettingsService.save(settings, getUsername());
        return success();
    }

    @PreAuthorize("@ss.hasPerm('settings:sms:edit')")
    @PutMapping("/validate")
    public AjaxResult validate()
    {
        smsSettingsService.validate();
        return success();
    }

    @PreAuthorize("@ss.hasPerm('settings:sms:edit')")
    @PutMapping("/test")
    public AjaxResult test(@RequestBody Map<String, String> request)
    {
        smsTemplateSettingsService.testTemplate(request.get("templateId"), request.get("mobile"));
        return success();
    }

    @PreAuthorize("@ss.hasPerm('settings:sms:list')")
    @GetMapping("/templates")
    public AjaxResult listTemplates()
    {
        return success(smsTemplateSettingsService.listTemplates());
    }

    @PreAuthorize("@ss.hasPerm('settings:sms:list')")
    @GetMapping("/templates/options")
    public AjaxResult listTemplateOptions()
    {
        return success(smsTemplateSettingsService.templateOptions());
    }

    @PreAuthorize("@ss.hasPerm('settings:sms:edit')")
    @Log(title = "短信模板下拉选项", businessType = BusinessType.INSERT)
    @PostMapping("/templates/options")
    public AjaxResult createTemplateOption(@RequestBody SmsTemplateOptionInput option)
    {
        return success(smsTemplateSettingsService.createTemplateOption(option, getUsername()));
    }

    @PreAuthorize("@ss.hasPerm('settings:sms:edit')")
    @Log(title = "短信模板下拉选项", businessType = BusinessType.DELETE)
    @DeleteMapping("/templates/options/{type}/{id}")
    public AjaxResult deleteTemplateOption(@PathVariable String type, @PathVariable String id)
    {
        smsTemplateSettingsService.deleteTemplateOption(type, id);
        return success();
    }

    @PreAuthorize("@ss.hasPerm('settings:sms:edit')")
    @Log(title = "短信模板", businessType = BusinessType.INSERT)
    @PostMapping("/templates")
    public AjaxResult createTemplate(@RequestBody SmsTemplateConfig template)
    {
        return success(smsTemplateSettingsService.createTemplate(template, getUsername()));
    }

    @PreAuthorize("@ss.hasPerm('settings:sms:edit')")
    @Log(title = "短信模板", businessType = BusinessType.UPDATE)
    @PutMapping("/templates/{id}")
    public AjaxResult updateTemplate(@PathVariable String id, @RequestBody SmsTemplateConfig template)
    {
        return success(smsTemplateSettingsService.updateTemplate(id, template, getUsername()));
    }

    @PreAuthorize("@ss.hasPerm('settings:sms:edit')")
    @Log(title = "短信模板", businessType = BusinessType.DELETE)
    @DeleteMapping("/templates/{id}")
    public AjaxResult deleteTemplate(@PathVariable String id)
    {
        smsTemplateSettingsService.deleteTemplate(id);
        return success();
    }
}
