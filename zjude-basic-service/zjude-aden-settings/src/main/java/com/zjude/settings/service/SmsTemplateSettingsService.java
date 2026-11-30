package com.zjude.settings.service;

import java.util.List;
import java.util.Map;
import com.zjude.settings.domain.SmsTemplateConfig;
import com.zjude.settings.domain.SmsTemplateOptionInput;

public interface SmsTemplateSettingsService
{
    List<SmsTemplateConfig> listTemplates();

    Map<String, List<Map<String, String>>> templateOptions();

    Map<String, String> createTemplateOption(SmsTemplateOptionInput option, String username);

    void deleteTemplateOption(String type, String id);

    void testTemplate(String id, String mobile);

    SmsTemplateConfig createTemplate(SmsTemplateConfig template, String username);

    SmsTemplateConfig updateTemplate(String id, SmsTemplateConfig template, String username);

    void deleteTemplate(String id);
}
