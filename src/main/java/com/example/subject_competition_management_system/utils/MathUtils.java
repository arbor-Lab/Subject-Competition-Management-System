package com.example.subject_competition_management_system.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class MathUtils {

    /**
     * 将 double 类型数值保留一位小数
     * @param value 原始数值
     * @return 保留一位小数后的数值
     */
    public static double roundToOneDecimal(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return value;
        }
        return BigDecimal.valueOf(value)
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    /**
     * 将 Double 类型数值保留一位小数，处理 null 情况
     * @param value 原始数值
     * @return 保留一位小数后的数值，如果输入为 null 则返回 null
     */
    public static Double roundToOneDecimal(Double value) {
        if (value == null) {
            return null;
        }
        return roundToOneDecimal(value.doubleValue());
    }
}
