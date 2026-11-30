package com.zjude.settings.domain;

/** 可配置的阿里云短信模板及其业务触发规则。 */
public class SmsTemplateConfig
{
    private String id;
    private String name;
    private String templateCode;
    private String event;
    private String recipient;
    private String variableMapping;
    private boolean enabled = true;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTemplateCode() { return templateCode; }
    public void setTemplateCode(String templateCode) { this.templateCode = templateCode; }
    public String getEvent() { return event; }
    public void setEvent(String event) { this.event = event; }
    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }
    public String getVariableMapping() { return variableMapping; }
    public void setVariableMapping(String variableMapping) { this.variableMapping = variableMapping; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
