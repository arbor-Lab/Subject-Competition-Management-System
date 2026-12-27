package com.example.subject_competition_management_system.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "ai.tag-classify")
public class TagAutoClassifyProperties {

    private String model = "deepseek-chat";
    private double temperature = 0.1;
    private double autoApplyThreshold = 0.75;
    private double confirmThreshold = 0.5;

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public double getAutoApplyThreshold() {
        return autoApplyThreshold;
    }

    public void setAutoApplyThreshold(double autoApplyThreshold) {
        this.autoApplyThreshold = autoApplyThreshold;
    }

    public double getConfirmThreshold() {
        return confirmThreshold;
    }

    public void setConfirmThreshold(double confirmThreshold) {
        this.confirmThreshold = confirmThreshold;
    }
}
