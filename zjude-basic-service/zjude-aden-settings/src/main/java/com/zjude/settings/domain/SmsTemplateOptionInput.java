package com.zjude.settings.domain;

/** 中文标签输入，用于扩展短信模板下拉选项。 */
public class SmsTemplateOptionInput
{
    private String type;
    private String label;
    private String recipientMobiles;

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getRecipientMobiles() { return recipientMobiles; }
    public void setRecipientMobiles(String recipientMobiles) { this.recipientMobiles = recipientMobiles; }
}
